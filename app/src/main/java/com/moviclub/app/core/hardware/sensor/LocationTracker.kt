package com.moviclub.app.core.hardware.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.moviclub.app.core.domain.GameRules
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Estado atual da aquisição de sinal GPS durante o rastreamento de rota. */
enum class GpsSignalStatus {
    PERMISSION_DENIED,
    PROVIDER_DISABLED,
    SEARCHING,
    LOCKED_PRECISE,
    LOW_ACCURACY
}

/** Leitura normalizada de posição e qualidade do sinal vinda do Fused Location Provider. */
data class LocationReading(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMetersPerSecond: Float? = null,
    val timestampMillis: Long = 0L,
    val status: GpsSignalStatus = GpsSignalStatus.SEARCHING
)

/** Abstração reativa para verificação de provedor e fluxo contínuo de localização. */
interface LocationTracker {
    fun isLocationProviderEnabled(): Boolean
    fun observeLocation(hasLocationPermission: Boolean): Flow<LocationReading>
}

/**
 * Implementação baseada no Google Fused Location Provider com alta precisão.
 *
 * Emite estados explícitos de erro ([GpsSignalStatus.PERMISSION_DENIED], [GpsSignalStatus.PROVIDER_DISABLED])
 * e classifica cada coordenada recebida em precisa ou baixa acurácia conforme [GameRules.GPS_MAX_ACCURACY_METERS].
 */
@Singleton
class AndroidLocationTracker @Inject constructor(
    @param:ApplicationContext private val context: Context
) : LocationTracker {

    private val locationManager: LocationManager?
        get() = context.getSystemService(LocationManager::class.java)

    override fun isLocationProviderEnabled(): Boolean {
        val manager = locationManager ?: return false
        return runCatching {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override fun observeLocation(hasLocationPermission: Boolean): Flow<LocationReading> =
        callbackFlow {
            if (!hasLocationPermission) {
                trySend(LocationReading(status = GpsSignalStatus.PERMISSION_DENIED))
                close()
                return@callbackFlow
            }

            if (!isLocationProviderEnabled()) {
                trySend(LocationReading(status = GpsSignalStatus.PROVIDER_DISABLED))
                close()
                return@callbackFlow
            }

            trySend(LocationReading(status = GpsSignalStatus.SEARCHING))

            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                GameRules.GPS_UPDATE_INTERVAL_MS
            )
                .setMinUpdateDistanceMeters(GameRules.GPS_MIN_DISPLACEMENT_METERS)
                .build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val location = result.lastLocation ?: return
                    val accuracy = location.accuracy
                    val status = if (accuracy <= GameRules.GPS_MAX_ACCURACY_METERS) {
                        GpsSignalStatus.LOCKED_PRECISE
                    } else {
                        GpsSignalStatus.LOW_ACCURACY
                    }
                    trySend(
                        LocationReading(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracyMeters = accuracy,
                            speedMetersPerSecond = if (location.hasSpeed()) location.speed else null,
                            timestampMillis = location.time,
                            status = status
                        )
                    )
                }
            }

            try {
                client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } catch (_: SecurityException) {
                trySend(LocationReading(status = GpsSignalStatus.PERMISSION_DENIED))
                close()
                return@callbackFlow
            }

            awaitClose {
                client.removeLocationUpdates(callback)
            }
        }
}
