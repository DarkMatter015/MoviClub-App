package com.moviclub.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.domain.model.ThemeMode
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.sync.SocialNotificationNavTarget
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.navigation.MoviClubApp
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Ponto de entrada Hilt da Activity principal para ler preferências de tema antes
 * da composição completa do grafo de navegação.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MainActivityEntryPoint {
    fun userPreferencesDataStore(): UserPreferencesDataStore
}

/**
 * Activity única do aplicativo, responsável por:
 * - Instalar a SplashScreen nativa e configurar o modo edge-to-edge reativo ao tema do usuário.
 * - Capturar e repassar alvos de deep-link vindos de notificações locais (cold start e `onNewIntent`).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Estado observado pelo Compose para disparar navegação após o usuário sair das telas de auth.
    private var pendingNotificationTarget by mutableStateOf<SocialNotificationNavTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingNotificationTarget = SocialNotificationNavTarget.fromIntent(intent)

        setContent {
            val preferencesDataStore = remember {
                EntryPointAccessors.fromApplication(
                    applicationContext,
                    MainActivityEntryPoint::class.java
                ).userPreferencesDataStore()
            }
            val preferences by preferencesDataStore.userPreferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (preferences.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }

            // Reaplica o estilo dos ícones das barras do sistema sempre que o tema efetivo muda,
            // mantendo transparência total para o layout edge-to-edge.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            MoviClubTheme(darkTheme = darkTheme) {
                MoviClubApp(
                    pendingNotificationTarget = pendingNotificationTarget,
                    onConsumeNotificationTarget = { pendingNotificationTarget = null }
                )
            }
        }
    }

    // Com launchMode singleTop/clearTop, novos cliques em notificações chegam aqui sem recriar a Activity.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationTarget = SocialNotificationNavTarget.fromIntent(intent)
    }
}
