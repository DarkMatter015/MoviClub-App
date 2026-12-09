package com.moviclub.app.core.di

import com.moviclub.app.core.hardware.sensor.AccelerometerTracker
import com.moviclub.app.core.hardware.sensor.AndroidAccelerometerTracker
import com.moviclub.app.core.hardware.sensor.AndroidLocationTracker
import com.moviclub.app.core.hardware.sensor.AndroidStepCounterTracker
import com.moviclub.app.core.hardware.sensor.LocationTracker
import com.moviclub.app.core.hardware.sensor.StepCounterTracker
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Módulo Hilt que vincula as abstrações de sensores e GPS às implementações Android.
 *
 * Mantém os rastreadores como `@Singleton` para evitar múltiplos registros simultâneos de
 * listeners no `SensorManager` e no `FusedLocationProviderClient` durante a gravação em foreground.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class HardwareModule {

    @Binds
    @Singleton
    abstract fun bindAccelerometerTracker(
        impl: AndroidAccelerometerTracker
    ): AccelerometerTracker

    @Binds
    @Singleton
    abstract fun bindStepCounterTracker(
        impl: AndroidStepCounterTracker
    ): StepCounterTracker

    @Binds
    @Singleton
    abstract fun bindLocationTracker(
        impl: AndroidLocationTracker
    ): LocationTracker
}
