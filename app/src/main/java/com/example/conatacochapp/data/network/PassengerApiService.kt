package com.example.conatacochapp.data.network

import retrofit2.Response
import com.example.conatacochapp.data.local.entities.AuthResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/** Endpoints del pasajero. Exigen el token del pasajero anónimo (se agrega en RetrofitClient.passengerApi). */
/** Cuenta opcional del pasajero: sin cuenta navega de incógnito (sin nombre ni correo en el servidor). */
data class CuentaPasajeroDto(
    val registrado: Boolean = false,
    val nombre: String? = null,
    val correo: String? = null,
    val registrado_en: String? = null,
    val viajes: Int = 0
)

data class CrearCuentaRequest(val nombre: String, val correo: String, val password: String)

data class MensajeSimpleDto(val message: String? = null)

interface PassengerApiService {

    @GET("api/passenger/cuenta")
    suspend fun cuenta(): Response<CuentaPasajeroDto>

    /** Convierte al pasajero de incógnito de este teléfono en una cuenta (sus viajes quedan en ella). */
    @POST("api/passenger/cuenta")
    suspend fun crearCuenta(@Body cuerpo: CrearCuentaRequest): Response<AuthResponse>

    /** Elimina la cuenta y los datos personales; los viajes quedan sin nombre. */
    @DELETE("api/passenger/cuenta")
    suspend fun eliminarCuenta(): Response<MensajeSimpleDto>

    @POST("api/passenger/reservations")
    suspend fun reservar(@Body body: ReservaRequest): Response<ReservaDto>

    @GET("api/passenger/reservations/{id}")
    suspend fun getReserva(@Path("id") id: Int): Response<ReservaDto>

    @POST("api/passenger/reservations/{id}/cancel")
    suspend fun cancelarReserva(@Path("id") id: Int): Response<ReservaDto>

    @POST("api/passenger/reservations/{id}/finish")
    suspend fun terminarReserva(@Path("id") id: Int): Response<ReservaDto>

    /** Respuesta a "Tu colectivo llegó": voy, 2min o no_voy. */
    @POST("api/passenger/reservations/{id}/respuesta")
    suspend fun responderLlegada(@Path("id") id: Int, @Body body: RespuestaLlegadaRequest): Response<ReservaDto>

    /** Mis viajes: las últimas reservas de este pasajero. */
    @GET("api/passenger/reservations")
    suspend fun misViajes(): Response<List<ReservaDto>>

    /** Avisos de la campana: de la central y de mis reservas. */
    @GET("api/passenger/notifications")
    suspend fun avisos(): Response<List<AvisoPasajeroDto>>

    /** Ayuda y soporte: el mensaje llega al panel del administrador. */
    @POST("api/passenger/support")
    suspend fun enviarSoporte(@Body body: SoporteRequest): Response<SimpleResponse>
}
