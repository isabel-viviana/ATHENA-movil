package com.example.athena.util

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Resultado del inicio de sesión nativo con Google + Firebase Authentication
 * para intercambiar el Firebase ID Token contra POST /api/auth/firebase-login en Laravel Core.
 */
sealed class FirebaseGoogleAuthResult {
    data class Success(
        val firebaseIdToken: String,
        val displayName: String?,
        val email: String?
    ) : FirebaseGoogleAuthResult()

    data class Cancelled(val message: String = "Inicio de sesión con Google cancelado.") : FirebaseGoogleAuthResult()
    data class Error(val message: String) : FirebaseGoogleAuthResult()
}

object FirebaseGoogleAuthHelper {

    const val EXPECTED_FIREBASE_PROJECT_ID = "athena-595d2"

    /**
     * Obtiene el Web Client ID generado automáticamente por el plugin google-services
     * a partir de app/google-services.json (OAuth Client tipo 3 del proyecto athena-595d2).
     */
    fun resolveDefaultWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId).trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Ejecuta el flujo completo en Android:
     * 1. Verifica que FirebaseApp esté inicializado con el proyecto athena-595d2 y exista default_web_client_id.
     * 2. Abre el selector de cuentas Google mediante Android Credential Manager.
     * 3. Autentica en FirebaseAuth con el Google ID Token (GoogleAuthProvider).
     * 4. Obtiene un Firebase ID Token fresco para enviarlo a Laravel Core (/api/auth/firebase-login).
     */
    suspend fun signInWithGoogleAndGetFirebaseToken(activity: Activity): FirebaseGoogleAuthResult {
        val appContext = activity.applicationContext

        val firebaseApp = FirebaseApp.getApps(appContext).firstOrNull()
            ?: runCatching { FirebaseApp.initializeApp(appContext) }.getOrNull()

        if (firebaseApp == null) {
            return FirebaseGoogleAuthResult.Error(
                "Firebase no está configurado en esta compilación. Coloca app/google-services.json del proyecto $EXPECTED_FIREBASE_PROJECT_ID y recompila."
            )
        }

        val configuredProjectId = firebaseApp.options.projectId?.trim()
        if (!configuredProjectId.isNullOrBlank() && configuredProjectId != EXPECTED_FIREBASE_PROJECT_ID) {
            return FirebaseGoogleAuthResult.Error(
                "El archivo google-services.json pertenece al proyecto '$configuredProjectId', pero ATHENA requiere '$EXPECTED_FIREBASE_PROJECT_ID'."
            )
        }

        val webClientId = resolveDefaultWebClientId(appContext)
        if (webClientId.isNullOrBlank()) {
            return FirebaseGoogleAuthResult.Error(
                "Falta default_web_client_id. Asegúrate de descargar app/google-services.json actualizado desde Firebase Console ($EXPECTED_FIREBASE_PROJECT_ID) con el SHA-1 registrado."
            )
        }

        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleSignInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleSignInOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )

            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return FirebaseGoogleAuthResult.Error(
                    "Google no devolvió una credencial ID Token válida."
                )
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val googleIdToken = googleIdTokenCredential.idToken
            if (googleIdToken.isBlank()) {
                return FirebaseGoogleAuthResult.Error(
                    "No se pudo obtener el token de identidad de Google."
                )
            }

            val firebaseAuth = FirebaseAuth.getInstance(firebaseApp)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
            val firebaseUser = authResult.user
                ?: return FirebaseGoogleAuthResult.Error("Firebase no devolvió un usuario autenticado.")

            val tokenResult = firebaseUser.getIdToken(true).await()
            val firebaseIdToken = tokenResult.token
            if (firebaseIdToken.isNullOrBlank()) {
                return FirebaseGoogleAuthResult.Error(
                    "No fue posible obtener el Firebase ID Token para autenticar en ATHENA."
                )
            }

            FirebaseGoogleAuthResult.Success(
                firebaseIdToken = firebaseIdToken,
                displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: googleIdTokenCredential.displayName?.takeIf { it.isNotBlank() },
                email = firebaseUser.email?.takeIf { it.isNotBlank() }
            )
        } catch (_: GetCredentialCancellationException) {
            FirebaseGoogleAuthResult.Cancelled()
        } catch (_: NoCredentialException) {
            FirebaseGoogleAuthResult.Error(
                "No se encontraron cuentas de Google disponibles en el dispositivo. Inicia sesión en una cuenta Google en Ajustes o usa tu correo y contraseña."
            )
        } catch (e: GoogleIdTokenParsingException) {
            FirebaseGoogleAuthResult.Error(
                "Error al interpretar la respuesta de Google Sign-In: ${e.localizedMessage ?: "formato inválido"}."
            )
        } catch (e: GetCredentialException) {
            FirebaseGoogleAuthResult.Error(
                "No fue posible iniciar sesión con Google (${e.errorMessage ?: e.localizedMessage ?: "verifica Google Play Services y el SHA-1 en Firebase"})."
            )
        } catch (e: FirebaseAuthException) {
            val friendly = when (e.errorCode) {
                "ERROR_USER_DISABLED" -> "Tu cuenta ha sido bloqueada o deshabilitada por un administrador."
                "ERROR_NETWORK_REQUEST_FAILED" -> "Error de conexión con Firebase. Verifica tu internet."
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> "Ya existe una cuenta con este correo usando otro método de acceso."
                else -> e.localizedMessage ?: "Error de autenticación con Firebase (${e.errorCode})."
            }
            FirebaseGoogleAuthResult.Error(friendly)
        } catch (e: Exception) {
            FirebaseGoogleAuthResult.Error(
                e.localizedMessage ?: "Error inesperado al autenticar con Google y Firebase."
            )
        }
    }

    /**
     * Cierra la sesión en FirebaseAuth y limpia el estado de Credential Manager
     * para que el siguiente acceso permita elegir cuenta sin quedar bloqueado.
     */
    suspend fun signOut(context: Context) {
        runCatching {
            val app = FirebaseApp.getApps(context.applicationContext).firstOrNull()
            if (app != null) {
                FirebaseAuth.getInstance(app).signOut()
            }
        }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
