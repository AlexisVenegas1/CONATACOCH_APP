package com.example.conatacochapp.data.network

import com.example.conatacochapp.ruta.RutaLogica
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response
import java.io.IOException

/** Resultado de una llamada a la API, listo para usar desde la interfaz. */
sealed class ApiResult<out T> {
    data class Success<out T>(val data: T?) : ApiResult<T>()
    data class Failure(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}

/**
 * Ejecuta una llamada de Retrofit en un hilo de entrada/salida y la convierte en [ApiResult].
 * Nunca lanza excepciones de red: siempre devuelve un mensaje legible para el usuario.
 */
suspend fun <T> safeApiCall(block: suspend () -> Response<T>): ApiResult<T> =
    withContext(Dispatchers.IO) {
        try {
            val response = block()
            if (response.isSuccessful) {
                ApiResult.Success(response.body())
            } else {
                val cuerpo = try {
                    response.errorBody()?.string()
                } catch (e: IOException) {
                    null
                }
                val mensaje = mensajeDeError(response.code(), cuerpo)
                // 404 "Ruta no encontrada." = el backend instalado no tiene esta dirección (versión anterior).
                val texto = if (RutaLogica.esServidorDesactualizado(response.code(), mensaje)) {
                    RutaLogica.MENSAJE_SERVIDOR_DESACTUALIZADO
                } else {
                    mensaje
                }
                ApiResult.Failure(texto, response.code())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            ApiResult.Failure("No se pudo conectar con el servidor. Revisa tu conexión.")
        } catch (e: Exception) {
            ApiResult.Failure("Error inesperado: ${e.localizedMessage ?: "desconocido"}")
        }
    }

private fun mensajeDeError(codigo: Int, cuerpo: String?): String {
    // Si el servidor envía {"message": "..."} se muestra tal cual.
    if (!cuerpo.isNullOrBlank()) {
        try {
            val json = JSONObject(cuerpo)
            val mensaje = json.optString("message", json.optString("error", ""))
            if (mensaje.isNotBlank()) return mensaje
        } catch (e: Exception) {
            // El cuerpo no era JSON: se usa el mensaje por defecto según el código.
        }
    }
    return when (codigo) {
        400 -> "Los datos enviados no son válidos."
        401 -> "Tu sesión expiró o las credenciales no son válidas."
        403 -> "No tienes permisos para realizar esta acción."
        404 -> "No se encontró el recurso solicitado."
        409 -> "Ya existe un registro con esos datos."
        in 500..599 -> "El servidor tuvo un problema. Intenta nuevamente."
        else -> "Error del servidor ($codigo)."
    }
}
