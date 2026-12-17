package com.example.conatacochapp.data.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import okhttp3.ResponseBody

// Los nombres de campo siguen el mismo estilo (snake_case) que usa el backend
// (id_conductor, clase_licencia_a2_a3, etc.).

/** Conductor tal como lo entrega el servidor, con la ficha completa del protocolo. */
data class DriverDto(
    val id_conductor: Int? = null,
    val nombre: String = "",
    val rut: String = "",
    val correo: String = "",
    val clase_licencia_a2_a3: String? = null,
    val patente: String? = null,
    val linea: String? = null,
    val estado: String? = null,      // "activo" | "inactivo" | "suspendido"
    val en_turno: Boolean? = null,
    val direccion: String? = null,
    val comuna: String? = null,
    val fono_celular: String? = null,
    val fono_domicilio: String? = null,
    val fono_emergencia: String? = null,
    val fecha_incorporacion: String? = null,
    val municipio_licencia: String? = null,
    val fecha_obtencion_lic: String? = null,
    val duracion_lic_anios: Int? = null,
    val fecha_vencimiento_lic: String? = null,
    val dias_para_vencer_licencia: Int? = null,
    val id_registro: Int? = null,
    val nombre_registro: String? = null
)

/** Datos para crear o editar un conductor. La contraseña es opcional al editar. */
data class DriverRequest(
    val nombre: String,
    val rut: String,
    val correo: String,
    val password: String? = null,
    val clase_licencia_a2_a3: String? = null,
    val patente: String? = null,
    val linea: String? = null,
    val estado: String = "activo",
    val direccion: String? = null,
    val comuna: String? = null,
    val fono_celular: String? = null,
    val fono_domicilio: String? = null,
    val fono_emergencia: String? = null,
    val fecha_incorporacion: String? = null,
    val municipio_licencia: String? = null,
    val fecha_obtencion_lic: String? = null,
    val duracion_lic_anios: Int? = null,
    val fecha_vencimiento_lic: String? = null,
    val id_registro: Int? = null
)

/** Conductor del padrón del registro del Ministerio de Transportes (hojas Conductor_*). */
data class RegistroConductorDto(
    val id_registro: Int = 0,
    val region: Int? = null,
    val folio: String = "",
    val nombre: String = "",
    val patente: String? = null,
    val nro_linea: String? = null,
    val ruta: String? = null,
    val vinculado_a: Int? = null
)

data class DocumentoFechaDto(
    val documento: String = "",
    val vencimiento: String = ""
)

/** Estado de los documentos de un auto: vencidos, por vencer (30 días) y los que faltan registrar. */
data class DocumentosAutoDto(
    val vencidos: List<DocumentoFechaDto> = emptyList(),
    val por_vencer: List<DocumentoFechaDto> = emptyList(),
    val faltantes: List<String> = emptyList()
)

/** Automóvil (CRUD de autos): datos del registro o de la central, con sus documentos. */
data class VehiculoDto(
    val id_vehiculo: Int = 0,
    val patente: String = "",
    val marca: String? = null,
    val modelo: String? = null,
    val anio: Int? = null,
    val combustible: String? = null,
    val capacidad: Int? = null,
    val folio: String? = null,
    val nro_linea: String? = null,
    val ruta: String? = null,
    val origen: String? = null,       // "rnt" (registro del Ministerio) | "manual"
    val activo: Boolean = true,
    val fecha_ingreso_rnt: String? = null,
    val permiso_comuna: String? = null,
    val permiso_fecha: String? = null,
    val permiso_vencimiento: String? = null,
    val revision_planta: String? = null,
    val revision_comuna: String? = null,
    val revision_vencimiento: String? = null,
    val soap_compania: String? = null,
    val soap_prima: Int? = null,
    val soap_vencimiento: String? = null,
    val conductor_habitual: String? = null,
    val conductor_en_turno: String? = null,
    val documentos: DocumentosAutoDto = DocumentosAutoDto()
)

data class VehiculoRequest(
    val patente: String,
    val marca: String,
    val modelo: String,
    val anio: Int,
    val combustible: String,
    val capacidad: Int = 4,
    val folio: String? = null,
    val permiso_comuna: String? = null,
    val permiso_fecha: String? = null,
    val permiso_vencimiento: String? = null,
    val revision_planta: String? = null,
    val revision_comuna: String? = null,
    val revision_vencimiento: String? = null,
    val soap_compania: String? = null,
    val soap_prima: Int? = null,
    val soap_vencimiento: String? = null,
    val activo: Boolean = true
)

data class BorrarAutoResponse(
    val message: String? = null,
    val dado_de_baja: Boolean = false
)

/** Licencia o documento de auto vencido o que vence en 30 días. */
data class DocumentoPorVencerDto(
    val tipo: String = "",          // "licencia" | "auto"
    val id: Int = 0,
    val titulo: String = "",
    val documento: String = "",
    val vencimiento: String = "",
    val dias: Int = 0
)

/** Vehículo en ruta con su última posición conocida (RF002, HU-10). */
data class FleetVehicleDto(
    val id_conductor: Int = 0,
    val nombre: String = "",
    val patente: String? = null,
    val linea: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val asientos_disponibles: Int? = null,
    val ultima_actualizacion: String? = null
)

/** Un punto del recorrido GPS guardado en MongoDB (historial_gps). */
data class PuntoRecorridoDto(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val asientos: Int? = null,
    val ts: String? = null
)

/** GET /api/admin/fleet/{id}/recorrido: recorrido de un colectivo en las últimas horas. */
data class RecorridoGpsDto(
    val id_conductor: Int = 0,
    val nombre: String? = null,
    val horas: Int = 0,
    val fuente: String? = null,
    val puntos: List<PuntoRecorridoDto> = emptyList()
)

data class PostgresEstadoDto(
    val conectado: Boolean = false,
    val tablas: Map<String, Int> = emptyMap()
)

data class MongoEstadoDto(
    val configurado: Boolean = false,
    val conectado: Boolean = false,
    val base: String? = null,
    val historial_serie_tiempo: Boolean = false,
    val historial_cada_seg: Int? = null,
    val historial_dias: Int? = null,
    val rutas_copiadas: Boolean = false,
    val ultimo_error: String? = null,
    val ultima_escritura: String? = null,
    /** flota_tiempo_real, historial_gps y rutas_geo con su cantidad de documentos. */
    val colecciones: Map<String, Int>? = null
)

/** GET /api/admin/databases: estado de la base relacional (PostgreSQL) y la no relacional (MongoDB). */
data class BasesDatosDto(
    val postgresql: PostgresEstadoDto = PostgresEstadoDto(),
    val mongodb: MongoEstadoDto = MongoEstadoDto()
)

/** Alerta enviada a los conductores (RF003, HU-13). */
data class NotificationRequest(
    val titulo: String,
    val mensaje: String,
    val destino: String,             // "todos" (conductores) | "conductor" | "pasajeros"
    val id_conductor: Int? = null
)

/** Transacción de pago electrónico (RF004, HU-12). */
data class TransactionDto(
    val id_transaccion: Int? = null,
    val fecha: String = "",
    val id_conductor: Int? = null,
    val conductor: String? = null,
    val linea: String? = null,
    val monto: Double = 0.0,
    val estado: String? = null,
    val metodo_pago: String? = null,
    val id_reserva: Int? = null,
    val codigo_autorizacion: String? = null
)

data class ReportResponse(
    val total_recaudado: Double = 0.0,
    val total_efectivo: Double = 0.0,
    val total_rutpay: Double = 0.0,
    val total_transacciones: Int = 0,
    val transacciones: List<TransactionDto> = emptyList()
)

data class TotalesCierreDto(
    val turnos: Int = 0,
    val viajes: Int = 0,
    val efectivo: Int = 0,
    val rutpay: Int = 0,
    val total: Int = 0
)

/** GET /api/admin/reports/turnos: cierres de turno de un día. */
data class CierresTurnoDto(
    val fecha: String = "",
    val turnos: List<ResumenTurnoDto> = emptyList(),
    val totales: TotalesCierreDto = TotalesCierreDto()
)

/** Indicadores de la pantalla de resumen. */
data class SummaryDto(
    val total_conductores: Int = 0,
    val conductores_activos: Int = 0,
    val vehiculos_en_ruta: Int = 0,
    val recaudacion_hoy: Double = 0.0,
    val alertas_hoy: Int = 0,
    val alertas_panico_activas: Int = 0,
    val mensajes_sin_leer: Int = 0,
    val rutas_total: Int = 0,
    val rutas_con_trazado: Int = 0,
    val reservas_hoy: Int = 0,
    val autos_registrados: Int = 0,
    val autos_en_turno: Int = 0,
    val autos_documentos_vencidos: Int = 0,
    val licencias_por_vencer: Int = 0,
    val licencias_vencidas: Int = 0
)

data class SimpleResponse(
    val message: String? = null
)

/**
 * Endpoints del panel de administrador. Todos exigen el token JWT del administrador
 * (se agrega solo en RetrofitClient.adminApi). Ver API.md del backend para el contrato completo.
 */
interface AdminApiService {

    @GET("api/admin/summary")
    suspend fun getSummary(): Response<SummaryDto>

    // RF001: CRUD de conductores
    @GET("api/admin/drivers")
    suspend fun getDrivers(@Query("search") search: String?): Response<List<DriverDto>>

    @POST("api/admin/drivers")
    suspend fun createDriver(@Body body: DriverRequest): Response<DriverDto>

    @PUT("api/admin/drivers/{id}")
    suspend fun updateDriver(@Path("id") id: Int, @Body body: DriverRequest): Response<DriverDto>

    @DELETE("api/admin/drivers/{id}")
    suspend fun deleteDriver(@Path("id") id: Int): Response<SimpleResponse>

    /** Padrón de conductores de taxi colectivo del registro del Ministerio. */
    @GET("api/admin/registry/drivers")
    suspend fun getRegistry(@Query("search") search: String?, @Query("folio") folio: String?): Response<List<RegistroConductorDto>>

    // CRUD de automóviles
    @GET("api/admin/vehicles")
    suspend fun getVehicles(
        @Query("search") search: String?,
        @Query("folio") folio: String?,
        @Query("documentos") documentos: String?
    ): Response<List<VehiculoDto>>

    @POST("api/admin/vehicles")
    suspend fun createVehicle(@Body body: VehiculoRequest): Response<VehiculoDto>

    @PUT("api/admin/vehicles/{id}")
    suspend fun updateVehicle(@Path("id") id: Int, @Body body: VehiculoRequest): Response<VehiculoDto>

    @DELETE("api/admin/vehicles/{id}")
    suspend fun deleteVehicle(@Path("id") id: Int): Response<BorrarAutoResponse>

    /** Licencias y documentos de autos vencidos o que vencen en 30 días. */
    @GET("api/admin/documents/expiring")
    suspend fun getExpiringDocuments(): Response<List<DocumentoPorVencerDto>>

    // RF002 / HU-10: flota en tiempo real
    @GET("api/admin/fleet")
    suspend fun getFleet(): Response<List<FleetVehicleDto>>

    /** Recorrido GPS de un colectivo (MongoDB). 503 si el servidor no tiene MongoDB. */
    @GET("api/admin/fleet/{id}/recorrido")
    suspend fun getRecorrido(@Path("id") id: Int, @Query("horas") horas: Int = 8): Response<RecorridoGpsDto>

    /** Estado de PostgreSQL y MongoDB. */
    @GET("api/admin/databases")
    suspend fun getDatabases(): Response<BasesDatosDto>

    // RF002: edición del trazado de la ruta
    @PUT("api/admin/route")
    suspend fun saveRoute(@Body body: RouteDto): Response<RouteDto>

    // RF003 / HU-13: notificaciones masivas o individuales
    @POST("api/admin/notifications")
    suspend fun sendNotification(@Body body: NotificationRequest): Response<SimpleResponse>

    // Botón de pánico de los conductores: alertas activas y marcarlas como atendidas
    @GET("api/admin/panic")
    suspend fun getPanicAlerts(): Response<List<PanicAlertDto>>

    @POST("api/admin/panic/{id}/attend")
    suspend fun attendPanic(@Path("id") id: Int): Response<SimpleResponse>

    // Mensajes a la central: soporte de pasajeros y avisos rápidos de conductores
    @GET("api/admin/messages")
    suspend fun getMessages(@Query("estado") estado: String?): Response<List<MensajeCentralDto>>

    @POST("api/admin/messages/{id}/read")
    suspend fun markMessageRead(@Path("id") id: Int): Response<SimpleResponse>

    // Trazados reales de las rutas: estado, dibujo a mano, recálculo y tarifa
    @GET("api/admin/routes/estado")
    suspend fun getRoutesStatus(): Response<EstadoTrazadosDto>

    @PUT("api/admin/routes/{folio}/trazado")
    suspend fun saveRouteTrazado(@Path("folio") folio: String, @Body body: RouteDto): Response<RouteDto>

    @DELETE("api/admin/routes/{folio}/trazado")
    suspend fun deleteRouteTrazado(@Path("folio") folio: String): Response<SimpleResponse>

    @POST("api/admin/routes/{folio}/regenerar")
    suspend fun regenerateRoute(@Path("folio") folio: String): Response<SimpleResponse>

    @PUT("api/admin/routes/{folio}/tarifa")
    suspend fun setRouteFare(@Path("folio") folio: String, @Body body: TarifaRequest): Response<TarifaDto>

    // RF004 / HU-12: reporte de recaudación filtrable
    @GET("api/admin/reports/transactions")
    suspend fun getTransactions(
        @Query("desde") desde: String?,
        @Query("hasta") hasta: String?,
        @Query("id_conductor") idConductor: Int?,
        @Query("linea") linea: String?
    ): Response<ReportResponse>

    /** Cierres de turno de un día (AAAA-MM-DD; hoy si es null). */
    @GET("api/admin/reports/turnos")
    suspend fun getCierresTurno(@Query("fecha") fecha: String?, @Query("id_conductor") idConductor: Int?): Response<CierresTurnoDto>

    /** PDF con el logo: conductores con licencia vencida o que vence en los próximos 30 días. */
    @Streaming
    @GET("api/admin/reports/licencias-por-vencer.pdf")
    suspend fun getPdfLicencias(): Response<ResponseBody>

    /** PDF con el logo: autos con permiso de circulación, revisión técnica o SOAP vencidos (y los que vencen en 30 días). */
    @Streaming
    @GET("api/admin/reports/documentos-vencidos.pdf")
    suspend fun getPdfDocumentosVencidos(): Response<ResponseBody>

    /** Los mismos reportes en Excel (.xlsx), con una hoja por sección y filtros. */
    @Streaming
    @GET("api/admin/reports/licencias-por-vencer.xlsx")
    suspend fun getExcelLicencias(): Response<ResponseBody>

    @Streaming
    @GET("api/admin/reports/documentos-vencidos.xlsx")
    suspend fun getExcelDocumentosVencidos(): Response<ResponseBody>
}
