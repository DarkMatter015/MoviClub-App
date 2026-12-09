package com.moviclub.app.core.data.remote

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.moviclub.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Resultado tipado da solicitação de ID Token Google via Android Credential Manager. */
sealed interface GoogleCredentialResult {
    data class Success(val idToken: String) : GoogleCredentialResult
    data object Cancelled : GoogleCredentialResult
    data class Error(val message: String) : GoogleCredentialResult
}

/**
 * Cliente responsável por obter o ID Token Google via Jetpack [CredentialManager] para
 * autenticação federada no FirebaseAuth (`GoogleAuthProvider.getCredential`).
 *
 * Exige o `Context` de uma `Activity` em [requestGoogleIdToken] para renderizar o bottom-sheet
 * do sistema, enquanto [clearCredentialState] usa o `ApplicationContext` no logout/rollback.
 */
@Singleton
class GoogleAuthClient @Inject constructor(
    @ApplicationContext private val appContext: Context
) {

    /**
     * Solicita um Google ID Token ao usuário em dois estágios:
     * 1. Tenta [GetGoogleIdOption] (fluxo One Tap / contas já autorizadas ou disponíveis).
     * 2. Se lançar [NoCredentialException] (ex.: primeira vez no aparelho ou Play Services sem
     *    credencial silenciosa), faz fallback para [GetSignInWithGoogleOption] (botão/seletor explícito).
     */
    suspend fun requestGoogleIdToken(activityContext: Context): GoogleCredentialResult {
        val webClientId = resolveWebClientId(activityContext)
        if (webClientId.isNullOrBlank()) {
            return GoogleCredentialResult.Error(
                "Login com Google pendente de configuração no Firebase Console " +
                    "(ative o provedor Google, cadastre o SHA-1 e atualize o google-services.json)."
            )
        }

        val credentialManager = CredentialManager.create(activityContext)

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                // Permite listar qualquer conta Google do aparelho, não apenas as já vinculadas ao app.
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()

            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = try {
                credentialManager.getCredential(
                    context = activityContext,
                    request = primaryRequest
                )
            } catch (_: NoCredentialException) {
                // Fallback para o seletor explícito "Sign in with Google" quando o fluxo primário não encontra credenciais.
                val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(signInOption)
                    .build()
                credentialManager.getCredential(
                    context = activityContext,
                    request = fallbackRequest
                )
            }

            extractIdToken(response.credential)
        } catch (e: CancellationException) {
            // Preserva cancelamento estruturado de coroutines sem convertê-lo em erro de autenticação.
            throw e
        } catch (_: GetCredentialCancellationException) {
            GoogleCredentialResult.Cancelled
        } catch (_: NoCredentialException) {
            GoogleCredentialResult.Error(
                "Nenhuma conta Google encontrada neste aparelho. " +
                    "Adicione uma conta Google nas configurações do Android."
            )
        } catch (e: GetCredentialException) {
            GoogleCredentialResult.Error(
                e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: "Não foi possível autenticar com o Google."
            )
        }
    }

    /** Limpa o estado em cache do Credential Manager no logout ou em rollback de login parcial. */
    suspend fun clearCredentialState() {
        try {
            CredentialManager.create(appContext)
                .clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (_: ClearCredentialException) {
            // Seguro ignorar no logout caso o provedor não mantenha estado em cache.
        }
    }

    private fun extractIdToken(credential: Credential): GoogleCredentialResult {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val tokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleCredentialResult.Success(tokenCredential.idToken)
            } catch (_: GoogleIdTokenParsingException) {
                GoogleCredentialResult.Error("Token Google inválido retornado pelo sistema.")
            }
        }
        return GoogleCredentialResult.Error("Tipo de credencial não suportado para login Google.")
    }

    /**
     * Resolve o OAuth 2.0 Web Client ID (client_type 3 do `google-services.json`).
     *
     * Tenta primeiro o recurso gerado automaticamente pelo plugin Google Services
     * (`default_web_client_id`), depois lookup dinâmico e fallback manual (`google_web_client_id`).
     */
    private fun resolveWebClientId(context: Context): String? {
        runCatching {
            context.getString(R.string.default_web_client_id).trim()
        }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }

        val resources = context.resources
        val pkg = context.packageName

        val generatedId = resources.getIdentifier("default_web_client_id", "string", pkg)
        if (generatedId != 0) {
            val value = resources.getString(generatedId).trim()
            if (value.isNotEmpty()) return value
        }

        val fallbackId = resources.getIdentifier("google_web_client_id", "string", pkg)
        if (fallbackId != 0) {
            val value = resources.getString(fallbackId).trim()
            if (value.isNotEmpty()) return value
        }

        return null
    }
}
