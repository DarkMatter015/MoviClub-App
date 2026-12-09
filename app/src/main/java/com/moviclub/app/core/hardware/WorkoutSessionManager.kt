package com.moviclub.app.core.hardware

import android.location.Location
import androidx.compose.runtime.Immutable
import com.google.firebase.auth.FirebaseAuth
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.RecordingIntensitySampleEntity
import com.moviclub.app.core.data.local.entity.RecordingRoutePointEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.toEntity
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.calculator.CaloriesCalculator
import com.moviclub.app.core.domain.calculator.PointsCalculator
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.domain.model.WorkoutStatus
import com.moviclub.app.core.hardware.sensor.AccelerometerTracker
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.hardware.sensor.LocationTracker
import com.moviclub.app.core.hardware.sensor.StepCounterTracker
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import com.moviclub.app.core.util.LatLngPoint
import com.moviclub.app.core.util.PolylineCodec
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Snapshot imutável da sessão de treino em andamento exposto reativamente para UI,
 * banner global e notificação em primeiro plano.
 */
@Immutable
data class ActiveWorkoutSession(
    val workoutId: String,
    val modality: Modality,
    val routineId: String? = null,
    val routineName: String? = null,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val isPaused: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val currentSpeedMps: Float = 0f,
    val averagePaceSecPerKm: Int? = null,
    val currentIntensity: Float = 0f,
    val averageIntensity: Double = 0.0,
    val recentIntensitySamples: List<Float> = emptyList(),
    val gpsStatus: GpsSignalStatus = GpsSignalStatus.SEARCHING,
    val routePoints: List<LatLngPoint> = emptyList(),
    val gymExercises: List<CompletedGymExercise> = emptyList(),
    val completedSetsCount: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val estimatedCaloriesKcal: Int = 0,
    val estimatedPoints: Int = 0
)

/**
 * Orquestrador central da máquina de estados de um treino ativo (início, pausa, coleta de
 * sensores, checkpoints no Room, finalização e descarte).
 *
 * Sincronia:
 * - [sessionMutex] serializa transições de ciclo de vida ([startSession], [finishSession], [discardSession]).
 * - [sampleLock] protege buffers mutáveis de alta frequência acessados pelo ticker de 1s e pelos
 *   coletores de acelerômetro/GPS sem bloquear chamadas suspensas.
 */
@Singleton
class WorkoutSessionManager @Inject constructor(
    private val accelerometerTracker: AccelerometerTracker,
    private val stepCounterTracker: StepCounterTracker,
    private val locationTracker: LocationTracker,
    private val workoutRepository: WorkoutRepository,
    private val workoutDao: WorkoutDao,
    private val firebaseAuth: FirebaseAuth,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val dispatchers: DispatcherProvider
) {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)
    private val sessionMutex = Mutex()
    private val sampleLock = Any()

    private val _session = MutableStateFlow<ActiveWorkoutSession?>(null)
    val session: StateFlow<ActiveWorkoutSession?> = _session.asStateFlow()

    private var tickerJob: Job? = null
    private var accelerometerJob: Job? = null
    private var stepCounterJob: Job? = null
    private var locationJob: Job? = null

    private var activeUid: String = ""
    private var currentWindowSamples = mutableListOf<Float>()
    private var allIntensitySamples = mutableListOf<Float>()
    private var activeWindowSeconds: Long = 0L
    private var maxIntensityObserved: Float = 0f
    private var lastAcceptedPoint: LatLngPoint? = null
    private var lastAcceptedLocationTimeMs: Long = 0L

    private var lastHasLocationPermission: Boolean = false
    private var lastHasActivityPermission: Boolean = false

    /**
     * Inicia uma nova sessão caso não haja outra ativa.
     *
     * Para [Modality.GYM] com [routineId], pré-carrega a ficha e preenche carga/reps anteriores
     * (estilo Hevy). Persiste um checkpoint inicial antes de ligar os coletores de sensores.
     */
    suspend fun startSession(
        modality: Modality,
        routineId: String? = null,
        hasLocationPermission: Boolean = true,
        hasActivityPermission: Boolean = true
    ) {
        sessionMutex.withLock {
            // Garante sessão única ativa por vez no processo.
            if (_session.value != null) {
                return
            }

            val resolvedUid = withContext(dispatchers.io) {
                firebaseAuth.currentUser?.uid ?: preferencesDataStore.getActiveUid().orEmpty()
            }
            activeUid = resolvedUid

            var resolvedRoutineName: String? = null
            var initialGymExercises: List<CompletedGymExercise> = emptyList()

            if (modality == Modality.GYM && !routineId.isNullOrBlank()) {
                val routine = workoutRepository.getGymRoutineById(routineId)
                if (routine != null) {
                    resolvedRoutineName = routine.name
                    val previousSetsByExercise = workoutRepository.getPreviousSetsByExerciseId()
                    initialGymExercises = routine.exercises.map { template ->
                        val previousSets = previousSetsByExercise[template.exerciseId].orEmpty()
                        val setCount = template.plannedSets.coerceAtLeast(1)
                        val sets = (1..setCount).map { setNumber ->
                            val prevSet = previousSets.getOrNull(setNumber - 1)
                            GymSetEntry(
                                setNumber = setNumber,
                                weightKg = prevSet?.weightKg ?: template.targetWeightKg,
                                reps = prevSet?.reps ?: template.targetReps,
                                isCompleted = false,
                                previousWeightKg = prevSet?.weightKg,
                                previousReps = prevSet?.reps
                            )
                        }
                        CompletedGymExercise(
                            exerciseId = template.exerciseId,
                            name = template.name,
                            primaryMuscle = template.primaryMuscle,
                            equipment = template.equipment,
                            imageUrl = template.imageUrl,
                            sets = sets
                        )
                    }
                }
            }

            resetInternalBuffers()

            val workoutId = UUID.randomUUID().toString()
            val startedAtMillis = System.currentTimeMillis()
            val initialGpsStatus = when {
                !modality.usesLocation -> GpsSignalStatus.SEARCHING
                !hasLocationPermission -> GpsSignalStatus.PERMISSION_DENIED
                !locationTracker.isLocationProviderEnabled() -> GpsSignalStatus.PROVIDER_DISABLED
                else -> GpsSignalStatus.SEARCHING
            }

            val initialSession = ActiveWorkoutSession(
                workoutId = workoutId,
                modality = modality,
                routineId = routineId,
                routineName = resolvedRoutineName,
                startedAtMillis = startedAtMillis,
                gpsStatus = initialGpsStatus,
                gymExercises = initialGymExercises
            )

            persistCheckpoint(initialSession)
            _session.value = initialSession

            lastHasLocationPermission = hasLocationPermission
            lastHasActivityPermission = hasActivityPermission

            startTrackingJobs(
                workoutId = workoutId,
                modality = modality,
                hasLocationPermission = hasLocationPermission,
                hasActivityPermission = hasActivityPermission
            )
        }
    }

    /**
     * Reavalia permissões e disponibilidade de provedores durante uma sessão em andamento,
     * reiniciando os jobs de passos/GPS se o usuário concedeu ou ativou o recurso no meio do treino.
     */
    fun refreshTrackingPermissions(
        hasLocationPermission: Boolean,
        hasActivityPermission: Boolean
    ) {
        val current = _session.value ?: return
        if (current.modality == Modality.GYM) return

        val activityChanged = hasActivityPermission != lastHasActivityPermission ||
            stepCounterJob?.isActive != true
        if (activityChanged) {
            lastHasActivityPermission = hasActivityPermission
            startStepCounterJob(
                workoutId = current.workoutId,
                hasActivityPermission = hasActivityPermission
            )
        }

        if (current.modality.usesLocation) {
            val resolvedStatus = when {
                !hasLocationPermission -> GpsSignalStatus.PERMISSION_DENIED
                !locationTracker.isLocationProviderEnabled() -> GpsSignalStatus.PROVIDER_DISABLED
                current.gpsStatus == GpsSignalStatus.PERMISSION_DENIED -> GpsSignalStatus.SEARCHING
                else -> current.gpsStatus
            }
            if (resolvedStatus != current.gpsStatus) {
                _session.update { state ->
                    if (state == null || state.workoutId != current.workoutId) state
                    else state.copy(gpsStatus = resolvedStatus)
                }
            }

            val locationChanged = hasLocationPermission != lastHasLocationPermission ||
                locationJob?.isActive != true
            if (locationChanged) {
                lastHasLocationPermission = hasLocationPermission
                startLocationJob(
                    workoutId = current.workoutId,
                    hasLocationPermission = hasLocationPermission
                )
            }
        }
    }

    /** Alterna entre gravação ativa e pausa, descartando amostras parciais da janela de 5s atual. */
    fun togglePause() {
        var updatedSession: ActiveWorkoutSession? = null
        _session.update { current ->
            if (current == null) return@update null
            val nextPaused = !current.isPaused
            if (nextPaused) {
                synchronized(sampleLock) {
                    currentWindowSamples.clear()
                    activeWindowSeconds = 0L
                }
            }
            val next = current.copy(
                isPaused = nextPaused,
                currentSpeedMps = if (nextPaused) 0f else current.currentSpeedMps,
                currentIntensity = if (nextPaused) 0f else current.currentIntensity
            )
            updatedSession = next
            next
        }

        updatedSession?.let { snapshot ->
            scope.launch(dispatchers.io) {
                persistCheckpoint(snapshot)
            }
        }
    }

    /** Atualiza exercícios e séries de academia em tempo real, recalculando calorias e pontos estimados. */
    fun updateGymExercises(exercises: List<CompletedGymExercise>) {
        _session.update { current ->
            if (current == null) return@update null
            val completedSets = exercises.sumOf { it.completedSetsCount }
            val totalVolumeKg = exercises.sumOf { it.totalVolumeKg }
            val calories = if (current.isPaused) {
                current.estimatedCaloriesKcal
            } else {
                CaloriesCalculator.estimate(
                    modality = current.modality,
                    activeDurationSec = current.activeDurationSec,
                    distanceMeters = current.distanceMeters,
                    completedGymSets = completedSets,
                    totalGymVolumeKg = totalVolumeKg
                )
            }
            val points = if (current.isPaused) {
                current.estimatedPoints
            } else {
                PointsCalculator.calculate(
                    modality = current.modality,
                    activeMinutes = current.activeDurationSec / 60.0,
                    distanceKilometers = current.distanceMeters / 1000.0,
                    averageIntensity = current.averageIntensity,
                    completedGymSets = completedSets,
                    totalGymVolumeKg = totalVolumeKg
                )
            }
            current.copy(
                gymExercises = exercises,
                completedSetsCount = completedSets,
                totalVolumeKg = totalVolumeKg,
                estimatedCaloriesKcal = calories,
                estimatedPoints = points
            )
        }
    }

    /**
     * Encerra a sessão ativa, consolida amostras restantes e polyline da rota e delega ao
     * repositório a validação mínima, cálculo definitivo de pontuação/ofensiva e persistência final.
     */
    suspend fun finishSession(): Result<String> = sessionMutex.withLock {
        val snapshot = _session.value
            ?: return@withLock Result.failure(
                IllegalStateException("Nenhum treino ativo para finalizar.")
            )

        cancelTrackingJobs()

        val (finalSamples, finalAvgIntensity, finalMaxIntensity) = synchronized(sampleLock) {
            // Se o treino durou menos de uma janela completa (5s), aproveita o resíduo acumulado.
            if (allIntensitySamples.isEmpty() && currentWindowSamples.isNotEmpty()) {
                val tailAvg = currentWindowSamples.average().toFloat()
                allIntensitySamples.add(tailAvg)
            }
            val samplesCopy = allIntensitySamples.toList()
            val avg = if (samplesCopy.isNotEmpty()) {
                samplesCopy.average()
            } else {
                snapshot.averageIntensity
            }
            val maxObserved = max(
                maxIntensityObserved,
                samplesCopy.maxOrNull() ?: 0f
            )
            Triple(samplesCopy, avg, maxObserved)
        }

        val endedAt = System.currentTimeMillis()
        val routePolyline = if (snapshot.modality.usesLocation && snapshot.routePoints.isNotEmpty()) {
            PolylineCodec.encode(snapshot.routePoints)
        } else {
            null
        }

        val result = workoutRepository.finalizeCompletedWorkout(
            workoutId = snapshot.workoutId,
            modality = snapshot.modality,
            startedAt = snapshot.startedAtMillis,
            endedAt = endedAt,
            durationSeconds = snapshot.elapsedSeconds,
            activeDurationSec = snapshot.activeDurationSec,
            distanceMeters = snapshot.distanceMeters,
            steps = snapshot.steps,
            averageIntensity = finalAvgIntensity,
            maxIntensity = finalMaxIntensity,
            intensitySamples = finalSamples,
            routePolyline = routePolyline,
            gymExercises = snapshot.gymExercises,
            routineId = snapshot.routineId
        )

        if (result.isSuccess) {
            _session.value = null
            resetInternalBuffers()
            Result.success(snapshot.workoutId)
        } else {
            // Mantém o snapshot ativo em caso de falha para não perder dados do usuário.
            Result.failure(
                result.exceptionOrNull()
                    ?: IllegalStateException("Não foi possível salvar o treino.")
            )
        }
    }

    /** Cancela a sessão atual e remove os checkpoints/amostras temporárias do Room se ainda não sincronizado. */
    suspend fun discardSession() {
        sessionMutex.withLock {
            val snapshot = _session.value
            cancelTrackingJobs()
            _session.value = null
            resetInternalBuffers()

            if (snapshot != null) {
                withContext(dispatchers.io) {
                    runCatching {
                        workoutDao.clearRoutePoints(snapshot.workoutId)
                        workoutDao.clearIntensitySamples(snapshot.workoutId)
                        workoutDao.deleteIfUnsynced(snapshot.workoutId)
                    }
                }
            }
        }
    }

    private fun startTrackingJobs(
        workoutId: String,
        modality: Modality,
        hasLocationPermission: Boolean,
        hasActivityPermission: Boolean
    ) {
        cancelTrackingJobs()

        // Ticker principal de 1 segundo: atualiza cronômetro, fecha janelas de intensidade a cada 5s,
        // recalcula métricas estimadas e grava checkpoint completo no Room a cada 20s.
        tickerJob = scope.launch {
            while (isActive) {
                delay(TICK_INTERVAL_MS)
                val currentSnapshot = _session.value ?: break

                var newWindowSample: Pair<Int, Float>? = null
                var updatedAvgIntensity = currentSnapshot.averageIntensity
                var updatedRecentSamples = currentSnapshot.recentIntensitySamples

                if (!currentSnapshot.isPaused && currentSnapshot.modality != Modality.GYM) {
                    synchronized(sampleLock) {
                        activeWindowSeconds += 1L
                        if (activeWindowSeconds >= GameRules.INTENSITY_WINDOW_SECONDS) {
                            val windowAvg = if (currentWindowSamples.isNotEmpty()) {
                                currentWindowSamples.average().toFloat()
                            } else {
                                0f
                            }
                            currentWindowSamples.clear()
                            activeWindowSeconds = 0L
                            allIntensitySamples.add(windowAvg)
                            val index = allIntensitySamples.lastIndex
                            updatedAvgIntensity = allIntensitySamples.average()
                            updatedRecentSamples = allIntensitySamples.takeLast(MAX_RECENT_WINDOWS)
                            newWindowSample = index to windowAvg
                        }
                    }
                }

                newWindowSample?.let { (windowIndex, avgMagnitude) ->
                    val sampleTime = System.currentTimeMillis()
                    launch(dispatchers.io) {
                        runCatching {
                            workoutDao.insertIntensitySample(
                                RecordingIntensitySampleEntity(
                                    workoutId = workoutId,
                                    windowIndex = windowIndex,
                                    avgMagnitude = avgMagnitude,
                                    timestamp = sampleTime
                                )
                            )
                        }
                    }
                }

                var updatedForCheckpoint: ActiveWorkoutSession? = null
                _session.update { state ->
                    if (state == null || state.workoutId != workoutId) return@update state
                    val nextElapsed = state.elapsedSeconds + 1L
                    val nextState = if (state.isPaused) {
                        state.copy(elapsedSeconds = nextElapsed)
                    } else {
                        val nextActive = state.activeDurationSec + 1L
                        val nextPace = computeAveragePaceSecPerKm(
                            modality = state.modality,
                            activeDurationSec = nextActive,
                            distanceMeters = state.distanceMeters
                        )
                        val nextCalories = CaloriesCalculator.estimate(
                            modality = state.modality,
                            activeDurationSec = nextActive,
                            distanceMeters = state.distanceMeters,
                            completedGymSets = state.completedSetsCount,
                            totalGymVolumeKg = state.totalVolumeKg
                        )
                        val nextPoints = PointsCalculator.calculate(
                            modality = state.modality,
                            activeMinutes = nextActive / 60.0,
                            distanceKilometers = state.distanceMeters / 1000.0,
                            averageIntensity = updatedAvgIntensity,
                            completedGymSets = state.completedSetsCount,
                            totalGymVolumeKg = state.totalVolumeKg
                        )
                        state.copy(
                            elapsedSeconds = nextElapsed,
                            activeDurationSec = nextActive,
                            averagePaceSecPerKm = nextPace,
                            averageIntensity = updatedAvgIntensity,
                            recentIntensitySamples = updatedRecentSamples,
                            estimatedCaloriesKcal = nextCalories,
                            estimatedPoints = nextPoints
                        )
                    }
                    if (nextElapsed % GameRules.RECORDING_CHECKPOINT_SECONDS == 0L) {
                        updatedForCheckpoint = nextState
                    }
                    nextState
                }

                updatedForCheckpoint?.let { checkpointSession ->
                    launch(dispatchers.io) {
                        persistCheckpoint(checkpointSession)
                    }
                }
            }
        }

        if (modality != Modality.GYM) {
            accelerometerJob = scope.launch {
                accelerometerTracker.observeReadings().collect { reading ->
                    val current = _session.value ?: return@collect
                    if (current.workoutId != workoutId) return@collect
                    if (current.isPaused) {
                        if (current.currentIntensity != 0f) {
                            _session.update { it?.copy(currentIntensity = 0f) }
                        }
                        return@collect
                    }
                    synchronized(sampleLock) {
                        currentWindowSamples.add(reading.magnitude)
                        if (reading.magnitude > maxIntensityObserved) {
                            maxIntensityObserved = reading.magnitude
                        }
                    }
                    _session.update { state ->
                        if (state == null || state.workoutId != workoutId || state.isPaused) state
                        else state.copy(currentIntensity = reading.magnitude)
                    }
                }
            }

            startStepCounterJob(
                workoutId = workoutId,
                hasActivityPermission = hasActivityPermission
            )
        }

        if (modality.usesLocation) {
            startLocationJob(
                workoutId = workoutId,
                hasLocationPermission = hasLocationPermission
            )
        }
    }

    private fun startStepCounterJob(
        workoutId: String,
        hasActivityPermission: Boolean
    ) {
        stepCounterJob?.cancel()
        stepCounterJob = scope.launch {
            val sensitivityFlow = preferencesDataStore.userPreferences
                .map { it.sensorSensitivity }
                .distinctUntilChanged()

            stepCounterTracker.observeSteps(
                sensitivity = sensitivityFlow,
                hasActivityRecognitionPermission = hasActivityPermission
            ).collect {
                _session.update { state ->
                    if (state == null || state.workoutId != workoutId || state.isPaused) {
                        state
                    } else {
                        state.copy(steps = state.steps + 1)
                    }
                }
            }
        }
    }

    private fun startLocationJob(
        workoutId: String,
        hasLocationPermission: Boolean
    ) {
        locationJob?.cancel()
        // Coleta contínua de localização com filtros anti-ruído:
        // 1) Descarta leituras com precisão pior que GPS_MAX_ACCURACY_METERS.
        // 2) Descarta saltos irreais acima de GPS_MAX_SPEED_METERS_PER_SECOND (anti-teleporte).
        // 3) Só acumula segmento e grava no Room quando o deslocamento >= MIN_RECORDED_SEGMENT_METERS.
        locationJob = scope.launch {
            locationTracker.observeLocation(hasLocationPermission).collect { reading ->
                val current = _session.value ?: return@collect
                if (current.workoutId != workoutId) return@collect

                _session.update { state ->
                    if (state == null || state.workoutId != workoutId) state
                    else state.copy(
                        gpsStatus = reading.status,
                        currentSpeedMps = if (state.isPaused) 0f else state.currentSpeedMps
                    )
                }

                if (current.isPaused) return@collect

                val lat = reading.latitude ?: return@collect
                val lng = reading.longitude ?: return@collect
                val accuracy = reading.accuracyMeters ?: return@collect
                if (accuracy > GameRules.GPS_MAX_ACCURACY_METERS) return@collect

                val timestamp = reading.timestampMillis.takeIf { it > 0L }
                    ?: System.currentTimeMillis()
                val candidatePoint = LatLngPoint(latitude = lat, longitude = lng)

                val acceptedDeltaMeters: Double?
                val acceptedSpeedMps: Float

                synchronized(sampleLock) {
                    val previousPoint = lastAcceptedPoint
                    if (previousPoint == null) {
                        lastAcceptedPoint = candidatePoint
                        lastAcceptedLocationTimeMs = timestamp
                        acceptedDeltaMeters = 0.0
                        acceptedSpeedMps = reading.speedMetersPerSecond?.coerceAtLeast(0f) ?: 0f
                    } else {
                        val distanceResults = FloatArray(1)
                        Location.distanceBetween(
                            previousPoint.latitude,
                            previousPoint.longitude,
                            lat,
                            lng,
                            distanceResults
                        )
                        val deltaMeters = distanceResults[0].toDouble().coerceAtLeast(0.0)
                        val timeDeltaSeconds = ((timestamp - lastAcceptedLocationTimeMs)
                            .coerceAtLeast(1_000L)) / 1000.0
                        val instantSpeedMps = deltaMeters / timeDeltaSeconds
                        val reportedSpeed = reading.speedMetersPerSecond

                        val withinSpeedLimit =
                            instantSpeedMps <= GameRules.GPS_MAX_SPEED_METERS_PER_SECOND &&
                                (reportedSpeed == null ||
                                    reportedSpeed <= GameRules.GPS_MAX_SPEED_METERS_PER_SECOND)

                        if (!withinSpeedLimit) {
                            acceptedDeltaMeters = null
                            acceptedSpeedMps = 0f
                        } else if (deltaMeters >= MIN_RECORDED_SEGMENT_METERS) {
                            lastAcceptedPoint = candidatePoint
                            lastAcceptedLocationTimeMs = timestamp
                            acceptedDeltaMeters = deltaMeters
                            acceptedSpeedMps = (reportedSpeed ?: instantSpeedMps.toFloat())
                                .coerceAtLeast(0f)
                        } else {
                            acceptedDeltaMeters = null
                            acceptedSpeedMps = (reportedSpeed ?: 0f).coerceAtLeast(0f)
                        }
                    }
                }

                if (acceptedDeltaMeters != null) {
                    _session.update { state ->
                        if (state == null || state.workoutId != workoutId || state.isPaused) {
                            state
                        } else {
                            val nextDistance = state.distanceMeters + acceptedDeltaMeters
                            val nextPointsList = state.routePoints + candidatePoint
                            val nextPace = computeAveragePaceSecPerKm(
                                modality = state.modality,
                                activeDurationSec = state.activeDurationSec,
                                distanceMeters = nextDistance
                            )
                            state.copy(
                                distanceMeters = nextDistance,
                                routePoints = nextPointsList,
                                currentSpeedMps = acceptedSpeedMps,
                                averagePaceSecPerKm = nextPace
                            )
                        }
                    }

                    launch(dispatchers.io) {
                        runCatching {
                            workoutDao.insertRoutePoint(
                                RecordingRoutePointEntity(
                                    workoutId = workoutId,
                                    latitude = lat,
                                    longitude = lng,
                                    accuracyMeters = accuracy,
                                    timestamp = timestamp
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Persiste o estado parcial no Room (RECORDING/PAUSED) para permitir recuperação caso o app seja encerrado.
    private suspend fun persistCheckpoint(session: ActiveWorkoutSession) {
        if (activeUid.isBlank()) return
        val samplesSnapshot: List<Float>
        val maxIntensitySnapshot: Float
        synchronized(sampleLock) {
            samplesSnapshot = allIntensitySamples.toList()
            maxIntensitySnapshot = maxIntensityObserved
        }
        val routePolyline = if (session.modality.usesLocation && session.routePoints.isNotEmpty()) {
            PolylineCodec.encode(session.routePoints)
        } else {
            null
        }
        val status = if (session.isPaused) WorkoutStatus.PAUSED else WorkoutStatus.RECORDING
        val checkpointWorkout = Workout(
            id = session.workoutId,
            modality = session.modality,
            durationSeconds = session.elapsedSeconds,
            distanceMeters = session.distanceMeters,
            averageIntensity = session.averageIntensity,
            startedAt = session.startedAtMillis,
            points = session.estimatedPoints,
            syncStatus = SyncStatus.PENDING,
            uid = activeUid,
            endedAt = null,
            activeDurationSec = session.activeDurationSec,
            steps = session.steps,
            maxIntensity = maxIntensitySnapshot,
            intensitySamples = samplesSnapshot,
            routePolyline = routePolyline,
            modalityWeight = session.modality.multiplier,
            monthKey = DateTimeKeys.monthKeyFromEpochMillis(session.startedAtMillis),
            weekKey = DateTimeKeys.weekKeyFromEpochMillis(session.startedAtMillis),
            status = status,
            caloriesKcal = session.estimatedCaloriesKcal,
            gymExercises = session.gymExercises
        )
        runCatching {
            workoutDao.upsertWorkout(checkpointWorkout.toEntity())
        }
    }

    private fun cancelTrackingJobs() {
        tickerJob?.cancel()
        accelerometerJob?.cancel()
        stepCounterJob?.cancel()
        locationJob?.cancel()
        tickerJob = null
        accelerometerJob = null
        stepCounterJob = null
        locationJob = null
    }

    private fun resetInternalBuffers() {
        synchronized(sampleLock) {
            currentWindowSamples.clear()
            allIntensitySamples.clear()
            activeWindowSeconds = 0L
            maxIntensityObserved = 0f
            lastAcceptedPoint = null
            lastAcceptedLocationTimeMs = 0L
        }
    }

    private fun computeAveragePaceSecPerKm(
        modality: Modality,
        activeDurationSec: Long,
        distanceMeters: Double
    ): Int? {
        if (!modality.usesLocation || distanceMeters < MIN_DISTANCE_FOR_PACE_METERS || activeDurationSec <= 0L) {
            return null
        }
        return (activeDurationSec / (distanceMeters / 1000.0)).roundToInt()
    }

    private companion object {
        const val TICK_INTERVAL_MS = 1_000L
        const val MAX_RECENT_WINDOWS = 12
        const val MIN_RECORDED_SEGMENT_METERS = 1.0
        const val MIN_DISTANCE_FOR_PACE_METERS = 10.0
    }
}
