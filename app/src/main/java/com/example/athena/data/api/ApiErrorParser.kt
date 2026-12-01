package com.example.athena.data.api

import org.json.JSONObject
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Utilidad centralizada para extraer mensajes claros y comprensibles para el estudiante
 * a partir de respuestas HTTP de Laravel (401, 403, 404, 422, 500) y excepciones de red.
 */
object ApiErrorParser {

    fun parseHttpError(response: Response<*>, fallbackMessage: String): String {
        val code = response.code()
        val rawBody = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }

        if (!rawBody.isNullOrBlank()) {
            try {
                val obj = JSONObject(rawBody)
                val errors = obj.optJSONObject("errors")
                if (errors != null && errors.length() > 0) {
                    val keys = errors.keys()
                    if (keys.hasNext()) {
                        val firstKey = keys.next()
                        val arr = errors.optJSONArray(firstKey)
                        if (arr != null && arr.length() > 0) {
                            val firstValidationMsg = arr.optString(0)
                            if (firstValidationMsg.isNotBlank()) {
                                return firstValidationMsg
                            }
                        }
                    }
                }

                val msg = obj.optString("message", "").trim()
                if (msg.isNotBlank()) {
                    return msg
                }
            } catch (_: Exception) {
                // Continuar con mensajes por código HTTP si el cuerpo no es JSON
            }
        }

        return when (code) {
            401 -> "Tu sesión no es válida o ha expirado. Inicia sesión nuevamente."
            403 -> "No tienes autorización para realizar esta acción o tu cuenta está restringida."
            404 -> "El recurso solicitado no se encuentra disponible."
            422 -> "Revisa los datos ingresados e inténtalo nuevamente."
            429 -> "Demasiadas solicitudes seguidas. Espera unos segundos e inténtalo de nuevo."
            in 500..599 -> "El servidor académico presentó un inconveniente temporal. Intenta más tarde."
            else -> fallbackMessage
        }
    }

    fun parseThrowable(throwable: Throwable, serviceName: String = "el servidor ATHENA"): String {
        return when (throwable) {
            is SocketTimeoutException ->
                "Tiempo de espera agotado al conectar con $serviceName. Verifica tu conexión."
            is ConnectException, is UnknownHostException ->
                "No se pudo conectar con $serviceName. Asegúrate de que el servicio esté activo y tengas conexión."
            is IOException ->
                "Problema de red al comunicarse con $serviceName. Verifica tu conexión a internet."
            else ->
                "Ocurrió un inconveniente inesperado al procesar la solicitud."
        }
    }
}
