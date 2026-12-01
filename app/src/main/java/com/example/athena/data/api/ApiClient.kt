package com.example.athena.data.api

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.athena.BuildConfig
import com.example.athena.LoginActivity
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Cliente de red dual para el ecosistema ATHENA:
 * - Laravel Core (:8000/api/): Autenticación Sanctum, Recuperación de clave y Tutor IA.
 * - Question Bank (:8001/api/v1/): Materias, Prácticas, Simulacros, Resultados, Progreso,
 *   Perfil, Logros, Ranking, Notificaciones y Streaming de Medios.
 *
 * Seguridad aplicada:
 * - No se registran cuerpos (BODY) ni cabeceras Authorization/Cookies en Logcat.
 * - Si un token existente es rechazado con 401 (expirado o revocado), limpia la sesión
 *   y redirige al usuario a LoginActivity de forma controlada.
 */
object ApiClient {

    const val EMULATOR_HOST = BuildConfig.EMULATOR_HOST
    const val LAN_HOST = BuildConfig.LAN_HOST

    /**
     * Detecta de forma fiable si la aplicación corre en un emulador Android (usa 10.0.2.2)
     * o en un dispositivo físico en red local (usa la IP LAN del servidor).
     */
    fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT ?: ""
        val model = Build.MODEL ?: ""
        val manufacturer = Build.MANUFACTURER ?: ""
        val brand = Build.BRAND ?: ""
        val device = Build.DEVICE ?: ""
        val product = Build.PRODUCT ?: ""
        val hardware = Build.HARDWARE ?: ""

        return fingerprint.startsWith("generic") ||
            fingerprint.startsWith("unknown") ||
            model.contains("google_sdk") ||
            model.contains("Emulator") ||
            model.contains("Android SDK built for x86") ||
            model.contains("sdk_gphone") ||
            manufacturer.contains("Genymotion") ||
            (brand.startsWith("generic") && device.startsWith("generic")) ||
            product == "google_sdk" ||
            product.contains("sdk_gphone") ||
            hardware.contains("goldfish") ||
            hardware.contains("ranchu")
    }

    fun resolveHost(runningOnEmulator: Boolean = isEmulator(), lanHost: String = LAN_HOST): String {
        return if (runningOnEmulator) EMULATOR_HOST else lanHost.trim().ifEmpty { EMULATOR_HOST }
    }

    fun resolveCoreBaseUrl(runningOnEmulator: Boolean = isEmulator(), lanHost: String = LAN_HOST): String {
        return "http://${resolveHost(runningOnEmulator, lanHost)}:8000/api/"
    }

    fun resolveQuestionBankBaseUrl(runningOnEmulator: Boolean = isEmulator(), lanHost: String = LAN_HOST): String {
        return "http://${resolveHost(runningOnEmulator, lanHost)}:8001/api/v1/"
    }

    val CORE_BASE_URL: String
        get() = resolveCoreBaseUrl()

    val QUESTION_BANK_BASE_URL: String
        get() = resolveQuestionBankBaseUrl()

    val DEFAULT_BASE_URL: String
        get() = CORE_BASE_URL

    private var coreRetrofit: Retrofit? = null
    private var coreApiService: AthenaApiService? = null

    private var questionBankRetrofit: Retrofit? = null
    private var questionBankApiService: QuestionBankApiService? = null

    private var sharedHttpClient: OkHttpClient? = null
    private val isHandlingUnauthorized = AtomicBoolean(false)

    fun getHttpClient(context: Context): OkHttpClient {
        val appContext = context.applicationContext
        if (sharedHttpClient == null) {
            synchronized(this) {
                if (sharedHttpClient == null) {
                    val sessionManager = SessionManager.getInstance(appContext)
                    sharedHttpClient = buildOkHttpClient(appContext, sessionManager)
                }
            }
        }
        return sharedHttpClient!!
    }

    private fun buildOkHttpClient(appContext: Context, sessionManager: SessionManager): OkHttpClient {
        // Nivel BASIC sin exponer contraseñas, cuerpos JSON sensibles ni tokens Sanctum
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
            redactHeader("Authorization")
            redactHeader("X-Athena-Token")
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
        }

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val path = original.url.encodedPath
            val isMediaStream = path.endsWith("/media")

            val requestBuilder = original.newBuilder()
            if (!isMediaStream) {
                requestBuilder.header("Accept", "application/json")
                if (original.body != null && original.header("Content-Type") == null) {
                    requestBuilder.header("Content-Type", "application/json")
                }
            }

            val token = sessionManager.getToken()
            val hasToken = !token.isNullOrBlank() && token != "demo_token_athena"
            if (hasToken) {
                requestBuilder.header("Authorization", "Bearer $token")
            }

            val response = chain.proceed(requestBuilder.build())

            // Gestionar rechazo o revocación de sesión activa (401) en rutas protegidas
            val isPublicAuthRoute = path.endsWith("/auth/login") ||
                path.endsWith("/auth/firebase-login") ||
                path.endsWith("/auth/register") ||
                path.endsWith("/auth/forgot-password") ||
                path.endsWith("/auth/reset-password")

            if (hasToken && !isPublicAuthRoute && response.code == 401) {
                handleUnauthorizedSession(appContext, sessionManager)
            }

            response
        }

        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun handleUnauthorizedSession(appContext: Context, sessionManager: SessionManager) {
        if (!isHandlingUnauthorized.compareAndSet(false, true)) return
        sessionManager.clearSession()
        Handler(Looper.getMainLooper()).post {
            try {
                val intent = Intent(appContext, LoginActivity::class.java).apply {
                    putExtra("SESSION_EXPIRED", true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                appContext.startActivity(intent)
            } finally {
                isHandlingUnauthorized.set(false)
            }
        }
    }

    fun getCoreService(context: Context): AthenaApiService {
        if (coreApiService == null) {
            synchronized(this) {
                if (coreApiService == null) {
                    val appContext = context.applicationContext
                    val sessionManager = SessionManager.getInstance(appContext)
                    val baseUrl = ensureTrailingSlash(sessionManager.getBaseUrl() ?: CORE_BASE_URL)
                    val okHttpClient = getHttpClient(appContext)

                    coreRetrofit = Retrofit.Builder()
                        .baseUrl(baseUrl)
                        .client(okHttpClient)
                        .addConverterFactory(GsonConverterFactory.create())
                        .build()

                    coreApiService = coreRetrofit!!.create(AthenaApiService::class.java)
                }
            }
        }
        return coreApiService!!
    }

    fun getApiService(context: Context): AthenaApiService = getCoreService(context)

    fun getQuestionBankService(context: Context): QuestionBankApiService {
        if (questionBankApiService == null) {
            synchronized(this) {
                if (questionBankApiService == null) {
                    val appContext = context.applicationContext
                    val sessionManager = SessionManager.getInstance(appContext)
                    val qbBaseUrl = ensureTrailingSlash(
                        sessionManager.getQuestionBankBaseUrl() ?: QUESTION_BANK_BASE_URL
                    )
                    val okHttpClient = getHttpClient(appContext)

                    questionBankRetrofit = Retrofit.Builder()
                        .baseUrl(qbBaseUrl)
                        .client(okHttpClient)
                        .addConverterFactory(GsonConverterFactory.create())
                        .build()

                    questionBankApiService =
                        questionBankRetrofit!!.create(QuestionBankApiService::class.java)
                }
            }
        }
        return questionBankApiService!!
    }

    /**
     * Construye la URL real hacia el proxy de medios de Question Bank:
     * GET http://10.0.2.2:8001/api/v1/media?path={encodedPath}
     */
    fun buildMediaUrl(context: Context, rawPath: String?): String? {
        val cleaned = rawPath?.trim()
        if (cleaned.isNullOrEmpty()) return null
        if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
            return cleaned
        }
        val sessionManager = SessionManager.getInstance(context.applicationContext)
        val qbBaseUrl = ensureTrailingSlash(
            sessionManager.getQuestionBankBaseUrl() ?: QUESTION_BANK_BASE_URL
        )
        // Si ya viene como ruta de endpoint media?path=..., respetarla sin duplicar
        if (cleaned.contains("media?path=")) {
            val idx = cleaned.indexOf("media?path=")
            return qbBaseUrl + cleaned.substring(idx)
        }
        val normalizedPath = cleaned.trimStart('/')
        val encodedPath = try {
            URLEncoder.encode(normalizedPath, "UTF-8")
        } catch (_: Exception) {
            normalizedPath
        }
        return "${qbBaseUrl}media?path=$encodedPath"
    }

    private fun ensureTrailingSlash(url: String): String {
        return if (url.endsWith("/")) url else "$url/"
    }

    fun reset() {
        synchronized(this) {
            coreRetrofit = null
            coreApiService = null
            questionBankRetrofit = null
            questionBankApiService = null
            sharedHttpClient = null
            isHandlingUnauthorized.set(false)
        }
    }
}
