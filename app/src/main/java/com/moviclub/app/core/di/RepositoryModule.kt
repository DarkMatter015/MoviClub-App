package com.moviclub.app.core.di

import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.AuthRepositoryImpl
import com.moviclub.app.core.data.repository.AssetExerciseCatalogRepository
import com.moviclub.app.core.data.repository.ChatRepository
import com.moviclub.app.core.data.repository.ChatRepositoryImpl
import com.moviclub.app.core.data.repository.ExerciseCatalogRepository
import com.moviclub.app.core.data.repository.FeedRepository
import com.moviclub.app.core.data.repository.FeedRepositoryImpl
import com.moviclub.app.core.data.repository.SocialRepository
import com.moviclub.app.core.data.repository.SocialRepositoryImpl
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.data.repository.UserRepositoryImpl
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.data.repository.WorkoutRepositoryImpl
import com.moviclub.app.core.sync.ConnectivityNetworkMonitor
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.NotificationScheduler
import com.moviclub.app.core.sync.SyncScheduler
import com.moviclub.app.core.sync.WorkManagerNotificationScheduler
import com.moviclub.app.core.sync.WorkManagerSyncScheduler
import com.moviclub.app.core.util.DefaultDispatcherProvider
import com.moviclub.app.core.util.DispatcherProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Registro central de bindings (`@Binds`) para repositórios de dados, conectividade,
 * agendadores do WorkManager e provedor de dispatchers no escopo [SingletonComponent].
 */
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
    abstract fun bindUserRepository(
        impl: UserRepositoryImpl
    ): UserRepository

    @Binds
    @Singleton
    abstract fun bindFeedRepository(
        impl: FeedRepositoryImpl
    ): FeedRepository

    @Binds
    @Singleton
    abstract fun bindSocialRepository(
        impl: SocialRepositoryImpl
    ): SocialRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(
        impl: ChatRepositoryImpl
    ): ChatRepository

    @Binds
    @Singleton
    abstract fun bindExerciseCatalogRepository(
        impl: AssetExerciseCatalogRepository
    ): ExerciseCatalogRepository

    @Binds
    @Singleton
    abstract fun bindWorkoutRepository(
        impl: WorkoutRepositoryImpl
    ): WorkoutRepository

    @Binds
    @Singleton
    abstract fun bindNetworkMonitor(
        impl: ConnectivityNetworkMonitor
    ): NetworkMonitor

    @Binds
    @Singleton
    abstract fun bindSyncScheduler(
        impl: WorkManagerSyncScheduler
    ): SyncScheduler

    @Binds
    @Singleton
    abstract fun bindNotificationScheduler(
        impl: WorkManagerNotificationScheduler
    ): NotificationScheduler

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(
        impl: DefaultDispatcherProvider
    ): DispatcherProvider
}
