package com.moviclub.app.core.di

import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.AuthRepositoryImpl
import com.moviclub.app.core.sync.ConnectivityNetworkMonitor
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DefaultDispatcherProvider
import com.moviclub.app.core.util.DispatcherProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(
        impl: ConnectivityNetworkMonitor
    ): NetworkMonitor

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(
        impl: DefaultDispatcherProvider
    ): DispatcherProvider
}
