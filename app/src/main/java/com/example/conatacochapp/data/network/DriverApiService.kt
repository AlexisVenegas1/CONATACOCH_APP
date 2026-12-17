package com.example.conatacochapp.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/** Posición y asientos libres que el conductor envía al servidor. */
data class LocationUpdate(
    val latitude: Double,
    val longitude: Double,
    /** Solo cuando el conductor los cambió a mano; si es null el servidor conserva los del turno. */
    val asientos_disponibles: Int?,
    val trip_id: String
)

/** El servidor descuenta los asientos con cada reserva aceptada: la app los toma de aquí. */
data class UbicacionResponse(
    val message: String? = null,
    val asientos_disponibles: Int? = null
)

/**
 * Inicia (en_turno = true) o termina el turno. Para iniciar se indica el auto elegido (id_vehiculo) o
 * sin_auto = true si el auto aún no está en el registro; sin ninguno, el servidor usa el auto habitual.
 */
data class TurnoRequest(
    val en_turno: Boolean,
    val id_vehiculo: Int? = null,
    val sin_auto: Boolean? = null,
    val asientos_disponibles: Int? = null
)

/** Turno abierto: el auto con que sale hoy, sus asientos y el código de seguridad que ve el pasajero. */
data class TurnoDto(
    val id_turno: Int = 0,
    val id_vehiculo: Int? = null,
    val inicio: String? = null,
    val capacidad: Int? = null,
    val asientos_disponibles: Int? = null,
    val sentido: String? = null,
    val codigo_seguridad: String? = null,
    val patente: String? = null,
    val marca: String? = null,
    val modelo: String? = null,
    val anio: Int? = null
)

data class TurnoActualDto(val turno: TurnoDto? = null)

data class TurnoResponse(
    val message: String? = null,
    val turno: TurnoDto? = null,
    /** Al terminar el turno: viajes y lo cobrado. */
    val resumen: ResumenTurnoDto? = null
)

/** Cierre de turno: viajes terminados, pasajeros, "no se presentó" y lo cobrado (efectivo confirmado y RutPay). */
data class ResumenTurnoDto(
    val id_turno: Int = 0,
    val id_conductor: Int? = null,
    val conductor: String? = null,
    val linea: String? = null,
    val patente: String? = null,
    val inicio: String? = null,
    val fin: String? = null,
    val viajes: Int = 0,
    val pasajeros: Int = 0,
    val no_presentados: Int = 0,
    val efectivo_sin_confirmar: Int = 0,
    val efectivo: Int = 0,
    val rutpay: Int = 0,
    val total: Int = 0
)

/** Auto de la línea que el conductor puede elegir al iniciar el turno. */
data class AutoConductorDto(
    val id_vehiculo: Int = 0,
    val patente: String = "",
    val marca: String? = null,
    val modelo: String? = null,
    val anio: Int? = null,
    val combustible: String? = null,
    val capacidad: Int? = null,
    val habitual: Boolean = false,
    val ultimo_uso: String? = null,
    /** Nombre de otro conductor que lo tiene en turno ahora (o null). */
    val en_uso_por: String? = null,
    val documentos_vencidos: List<String> = emptyList(),
    val disponible: Boolean = true
)

data class AutosConductorDto(
    val folio: String? = null,
    val autos: List<AutoConductorDto> = emptyList()
)

/** Alerta del administrador dirigida a este conductor (RF003). */
data class DriverAlertDto(
    val id_notificacion: Int = 0,
    val titulo: String = "",
    val mensaje: String = "",
    val destino: String? = null,
    val creada_en: String? = null
)

/** Endpoints del conductor. Exigen el token del conductor (se agrega en RetrofitClient.driverApi). */
interface DriverApiService {

    /** Valida el token guardado (acceso con huella) y devuelve la ficha del conductor. */
    @GET("api/driver/me")
    suspend fun me(): Response<ConductorFichaDto>

    /** Ruta asignada (según su línea) con el trazado real de ida y regreso. */
    @GET("api/driver/route")
    suspend fun miRuta(): Response<RutaDetalleDto>

    @GET("api/driver/history")
    suspend fun historial(): Response<List<ViajeConductorDto>>

    @GET("api/driver/earnings")
    suspend fun ganancias(): Response<GananciasDto>

    /** Pasajeros esperando en su línea (zona de demanda). */
    @GET("api/driver/zone")
    suspend fun zona(): Response<ZonaDto>

    @GET("api/driver/panic/history")
    suspend fun historialPanico(): Response<List<AlertaPropiaDto>>

    /** Aviso rápido a la central (sin escribir mientras maneja). */
    @POST("api/driver/messages")
    suspend fun avisarCentral(@Body body: AvisoCentralRequest): Response<SimpleResponse>

    @POST("api/driver/password")
    suspend fun cambiarClave(@Body body: CambioClaveRequest): Response<SimpleResponse>

    /** Autos de su línea (y su auto habitual) para elegir con cuál sale hoy. */
    @GET("api/driver/vehicles")
    suspend fun misAutos(): Response<AutosConductorDto>

    /** Turno abierto (auto, asientos y código de seguridad) o turno = null. */
    @GET("api/driver/turno")
    suspend fun turnoActual(): Response<TurnoActualDto>

    @POST("api/driver/turno")
    suspend fun setTurno(@Body body: TurnoRequest): Response<TurnoResponse>

    /** Igual que [setTurno] pero con el token explícito, para usarlo justo antes de borrar la sesión. */
    @POST("api/driver/turno")
    suspend fun setTurnoConToken(
        @Header("Authorization") autorizacion: String,
        @Body body: TurnoRequest
    ): Response<SimpleResponse>

    @POST("api/driver/location")
    suspend fun sendLocation(@Body body: LocationUpdate): Response<UbicacionResponse>

    @GET("api/driver/notifications")
    suspend fun getNotifications(): Response<List<DriverAlertDto>>

    @POST("api/driver/notifications/{id}/read")
    suspend fun markRead(@Path("id") id: Int): Response<SimpleResponse>

    /** Reservas pendientes de pasajeros para la línea de este conductor. */
    @GET("api/driver/reservations")
    suspend fun getReservations(): Response<List<ReservaConductorDto>>

    @POST("api/driver/reservations/{id}/accept")
    suspend fun acceptReservation(@Path("id") id: Int): Response<AceptarReservaResponse>

    /** Rechazar, o motivo "sin_respuesta" si pasaron los 30 segundos. No se le vuelve a ofrecer. */
    @POST("api/driver/reservations/{id}/reject")
    suspend fun rejectReservation(@Path("id") id: Int, @Body body: RechazoRequest): Response<SimpleResponse>

    /** Viajes en curso ("Tu pasajero"). */
    @GET("api/driver/trips")
    suspend fun viajes(): Response<List<ViajeActivoDto>>

    @POST("api/driver/trips/{id}/arrived")
    suspend fun llegue(@Path("id") id: Int): Response<ViajeAccionResponse>

    @POST("api/driver/trips/{id}/boarded")
    suspend fun subio(@Path("id") id: Int): Response<ViajeAccionResponse>

    @POST("api/driver/trips/{id}/no-show")
    suspend fun noSePresento(@Path("id") id: Int): Response<ViajeAccionResponse>

    @POST("api/driver/trips/{id}/finish")
    suspend fun terminarViaje(@Path("id") id: Int, @Body body: FinViajeRequest): Response<ViajeAccionResponse>

    /** Botón de pánico: avisa a la central con la posición del conductor. */
    @POST("api/driver/panic")
    suspend fun sendPanic(@Body body: PanicRequest): Response<PanicResponse>

    @GET("api/driver/panic")
    suspend fun getPanicStatus(): Response<PanicStatusDto>

    /** Falsa alarma: retira la alerta activa. */
    @POST("api/driver/panic/cancel")
    suspend fun cancelPanic(): Response<SimpleResponse>
}
