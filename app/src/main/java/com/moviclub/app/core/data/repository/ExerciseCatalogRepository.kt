package com.moviclub.app.core.data.repository

import android.content.Context
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.formatExerciseTag
import com.moviclub.app.core.util.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Contrato de leitura e busca do catálogo offline de exercícios de academia.
 */
interface ExerciseCatalogRepository {
    suspend fun getAllExercises(): List<CatalogExercise>
    suspend fun searchExercises(
        query: String,
        muscleFilter: String? = null,
        equipmentFilter: String? = null
    ): List<CatalogExercise>
    suspend fun getMuscleFilters(): List<String>
    suspend fun getEquipmentFilters(): List<String>
    suspend fun getExerciseById(id: String): CatalogExercise?
}

/**
 * Implementação de [ExerciseCatalogRepository] apoiada no asset local `exercises_ptbr.json`.
 *
 * Usa carregamento preguiçoso com double-checked locking (`@Volatile` + `Mutex`) para decodificar
 * o JSON apenas uma vez em memória e executa filtros/normalização de acentos em `Dispatchers.Default`.
 */
@Singleton
class AssetExerciseCatalogRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider
) : ExerciseCatalogRepository {

    private val loadMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedExercises: List<CatalogExercise>? = null

    override suspend fun getAllExercises(): List<CatalogExercise> {
        cachedExercises?.let { return it }
        return loadMutex.withLock {
            cachedExercises?.let { return@withLock it }
            val loaded = withContext(dispatchers.io) {
                val rawJson = context.assets.open(EXERCISES_ASSET_FILE)
                    .bufferedReader()
                    .use { it.readText() }
                val dtos = json.decodeFromString<List<ExerciseAssetDto>>(rawJson)
                dtos.map { it.toDomain() }
            }
            cachedExercises = loaded
            loaded
        }
    }

    override suspend fun searchExercises(
        query: String,
        muscleFilter: String?,
        equipmentFilter: String?
    ): List<CatalogExercise> {
        val exercises = getAllExercises()
        val normalizedQuery = normalizeText(query)
        val normalizedMuscle = muscleFilter?.takeIf { it.isNotBlank() }?.let(::normalizeText)
        val normalizedEquipment = equipmentFilter?.takeIf { it.isNotBlank() }?.let(::normalizeText)

        return withContext(dispatchers.default) {
            exercises.filter { exercise ->
                val matchesMuscle = normalizedMuscle == null ||
                    exercise.primaryMuscles.any { muscle ->
                        normalizeText(muscle) == normalizedMuscle ||
                            normalizeText(formatExerciseTag(muscle)) == normalizedMuscle
                    }

                val matchesEquipment = normalizedEquipment == null ||
                    exercise.equipment?.let { equip ->
                        normalizeText(equip) == normalizedEquipment ||
                            normalizeText(formatExerciseTag(equip)) == normalizedEquipment
                    } == true

                val matchesQuery = normalizedQuery.isEmpty() ||
                    normalizeText(exercise.name).contains(normalizedQuery) ||
                    exercise.primaryMuscles.any { normalizeText(it).contains(normalizedQuery) } ||
                    exercise.secondaryMuscles.any { normalizeText(it).contains(normalizedQuery) } ||
                    exercise.equipment?.let { normalizeText(it).contains(normalizedQuery) } == true ||
                    exercise.category?.let { normalizeText(it).contains(normalizedQuery) } == true

                matchesMuscle && matchesEquipment && matchesQuery
            }
        }
    }

    override suspend fun getMuscleFilters(): List<String> =
        getAllExercises()
            .flatMap { it.primaryMuscles }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { formatExerciseTag(it) }

    override suspend fun getEquipmentFilters(): List<String> =
        getAllExercises()
            .mapNotNull { it.equipment?.takeIf { eq -> eq.isNotBlank() } }
            .distinct()
            .sortedBy { formatExerciseTag(it) }

    override suspend fun getExerciseById(id: String): CatalogExercise? {
        if (id.isBlank()) return null
        return getAllExercises().firstOrNull { it.id == id }
    }

    private fun ExerciseAssetDto.toDomain(): CatalogExercise = CatalogExercise(
        id = id,
        name = name,
        primaryMuscles = primaryMuscles,
        secondaryMuscles = secondaryMuscles,
        equipment = equipment,
        level = level,
        category = category,
        instructions = instructions,
        imageUrls = images.mapNotNull { rawPath ->
            val trimmed = rawPath.trim()
            when {
                trimmed.isEmpty() -> null
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                else -> IMAGE_BASE_URL + trimmed.trimStart('/')
            }
        }
    )

    /** Normaliza texto removendo diacríticos (NFD) para busca insensível a acentuação e caixa. */
    private fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(decomposed, "")
    }

    @Serializable
    private data class ExerciseAssetDto(
        val id: String,
        val name: String,
        val force: String? = null,
        val level: String? = null,
        val mechanic: String? = null,
        val equipment: String? = null,
        val primaryMuscles: List<String> = emptyList(),
        val secondaryMuscles: List<String> = emptyList(),
        val instructions: List<String> = emptyList(),
        val category: String? = null,
        val images: List<String> = emptyList()
    )

    private companion object {
        const val EXERCISES_ASSET_FILE = "exercises_ptbr.json"
        const val IMAGE_BASE_URL =
            "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/"
        val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    }
}
