package com.example.athena.data.api

import android.content.Context
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    const val DEFAULT_BASE_URL = "http://10.0.2.2:8000/api/"

    private var retrofit: Retrofit? = null
    private var apiService: AthenaApiService? = null

    fun getApiService(context: Context): AthenaApiService {
        if (apiService == null) {
            synchronized(this) {
                if (apiService == null) {
                    val sessionManager = SessionManager.getInstance(context)
                    val baseUrl = sessionManager.getBaseUrl() ?: DEFAULT_BASE_URL

                    val loggingInterceptor = HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                    }

                    val authInterceptor = Interceptor { chain ->
                        val original = chain.request()
                        val requestBuilder = original.newBuilder()
                            .header("Accept", "application/json")
                            .header("Content-Type", "application/json")

                        val token = sessionManager.getToken()
                        if (!token.isNullOrBlank()) {
                            requestBuilder.header("Authorization", "Bearer $token")
                        }

                        chain.proceed(requestBuilder.build())
                    }

                    val okHttpClient = OkHttpClient.Builder()
                        .addInterceptor(authInterceptor)
                        .addInterceptor(loggingInterceptor)
                        .connectTimeout(30, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        .writeTimeout(30, TimeUnit.SECONDS)
                        .build()

                    retrofit = Retrofit.Builder()
                        .baseUrl(baseUrl)
                        .client(okHttpClient)
                        .addConverterFactory(GsonConverterFactory.create())
                        .build()

                    apiService = retrofit!!.create(AthenaApiService::class.java)
                }
            }
        }
        return apiService!!
    }

    /**
     * Permite reiniciar el cliente si se cambia la URL base o la sesión.
     */
    fun reset() {
        synchronized(this) {
            retrofit = null
            apiService = null
        }
    }
}
