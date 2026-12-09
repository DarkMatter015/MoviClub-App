package com.moviclub.app.core.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Módulo Hilt responsável por expor os singletons oficiais do Firebase para toda a aplicação.
 *
 * Ambos os provedores delegam para `getInstance()`, utilizando a configuração padrão do
 * `FirebaseApp` inicializada a partir do `google-services.json`. As instâncias são compartilhadas
 * entre repositórios, monitores em tempo real ([SocialNotificationMonitor]) e workers do
 * WorkManager ([SyncWorkoutWorker], [SocialNotificationsWorker]).
 */
@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    /** Fornece a instância singleton do [FirebaseAuth] para gerenciamento de sessão Google. */
    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    /** Fornece a instância singleton do [FirebaseFirestore] com cache/persistência padrão do SDK. */
    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
}
