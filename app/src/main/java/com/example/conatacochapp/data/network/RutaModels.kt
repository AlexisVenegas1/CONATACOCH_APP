package com.example.conatacochapp.data.network

/**
 * Ruta que devuelve el buscador (GET /api/routes/search) y la búsqueda por ubicación
 * (GET /api/routes/nearby y /api/routes/plan). Los campos de distancia solo vienen en estas dos últimas.
 */
data class RutaBusquedaDto(
    val folio: String = "",
    val region: Int? = null,
    val nro_linea: String? = null,
    val nombre: String? = null,
    val operador: String? = null,
    val tipo_servicio: String? = null,
    val comunas: List<String> = emptyList(),
    val tiene_trazado: Boolean = false,
    /** Metros desde el punto de búsqueda (o desde el origen) hasta el recorrido. */
    val distancia_m: Int? = null,
    /** Calle del recorrido más cercana al punto de búsqueda: ahí se sube el pasajero. */
    val calle_cercana: String? = null,
    /** Solo en /plan: metros entre el recorrido y el destino, y la calle donde bajarse. */
    val distancia_destino_m: Int? = null,
    val calle_destino: String? = null,
    val sentido: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val bajada_latitude: Double? = null,
    val bajada_longitude: Double? = null
)

/** Calle del recorrido con su coordenada real (punto donde el recorrido entra a esa calle). */
data class CalleDto(
    val orden: Int = 0,
    val calle: String? = null,
    val comuna: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/** Un recorrido del registro del Ministerio: itinerario, sentido (IDA o REGRESO) y sus calles en orden. */
data class RecorridoDto(
    val itinerario: String = "",
    val tipo_trazado: String = "",
    val sentido: String = "",
    val calles: List<CalleDto> = emptyList()
)

/** Detalle de una ruta (GET /api/routes/{folio}). */
data class RutaDetalleDto(
    val folio: String = "",
    val region: Int? = null,
    val nro_linea: String? = null,
    val nombre: String? = null,
    val operador: String? = null,
    val tipo_servicio: String? = null,
    val calles_total: Int = 0,
    val recorridos_total: Int = 0,
    val recorrido: RecorridoDto? = null,
    val recorrido_regreso: RecorridoDto? = null,
    /** Línea real del recorrido de ida (calculada con OpenStreetMap o dibujada por el administrador). */
    val puntos: List<RoutePoint>? = null,
    val puntos_regreso: List<RoutePoint>? = null,
    /** listo | parcial | generando | pendiente | sin_datos | error */
    val trazado_estado: String? = null,
    /** osm (calculado por el servidor) | admin (dibujado a mano) */
    val trazado_fuente: String? = null,
    val trazado_detalle: String? = null,
    val tarifa: Int? = null,
    val colectivos_en_servicio: Int = 0
)

/** Colectivo en servicio ahora mismo en una ruta. */
data class ColectivoVivoDto(
    val patente: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val asientos_disponibles: Int? = null
)

data class ReservaRequest(
    val folio: String,
    val metodo_pago: String,   // "rutpay" | "efectivo"
    val latitude: Double? = null,
    val longitude: Double? = null,
    val personas: Int = 1
)

/** Respuesta del pasajero cuando el conductor avisa que llegó: "voy", "2min" o "no_voy". */
data class RespuestaLlegadaRequest(val respuesta: String)

/** Reserva del pasajero. estado: pendiente | aceptada | cancelada | finalizada | vencida */
data class ReservaDto(
    val id_reserva: Int = 0,
    val folio: String = "",
    val nro_linea: String? = null,
    val ruta: String? = null,
    val metodo_pago: String = "",
    val estado: String = "",
    val creada_en: String? = null,
    val aceptada_en: String? = null,
    val finalizada_en: String? = null,
    val tarifa: Int? = null,
    val conductor: String? = null,
    val patente: String? = null,
    val marca: String? = null,
    val modelo: String? = null,
    /** Código de 4 dígitos del turno del conductor; llega solo con la reserva aceptada. */
    val codigo_seguridad: String? = null,
    val personas: Int = 1,
    /** Tarifa por persona multiplicada por las personas. */
    val total: Int? = null,
    /** Calle del recorrido donde espera el pasajero. */
    val calle: String? = null,
    /** El conductor tocó "Llegué". */
    val llegada_en: String? = null,
    /** Lo que contestó el pasajero: "voy", "2min" o "no_voy". */
    val respuesta: String? = null,
    val subio_en: String? = null,
    /** Pendiente, pero ningún conductor de la línea puede tomarla ahora. */
    val sin_conductores: Boolean = false,
    /** Comprobante: código del pago (APP-… RutPay, EFE-… efectivo confirmado), monto y fecha. */
    val codigo_autorizacion: String? = null,
    val monto_pagado: Int? = null,
    val pagado_en: String? = null,
    /** Al terminar un viaje pagado con RutPay: true si quedó registrado el pago. */
    val pago_registrado: Boolean? = null
)

/** Reserva pendiente tal como la ve el conductor. */
data class ReservaConductorDto(
    val id_reserva: Int = 0,
    val folio: String = "",
    val nro_linea: String? = null,
    val ruta: String? = null,
    val metodo_pago: String = "",
    val creada_en: String? = null,
    val distancia_m: Int? = null,
    val personas: Int = 1,
    val tarifa: Int? = null,
    val total: Int? = null,
    val calle: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/** Viaje en curso del conductor ("Tu pasajero"): reserva aceptada que aún no termina. */
data class ViajeActivoDto(
    val id_reserva: Int = 0,
    val folio: String = "",
    val nro_linea: String? = null,
    val ruta: String? = null,
    val metodo_pago: String = "",
    val personas: Int = 1,
    val tarifa: Int? = null,
    val total: Int? = null,
    val calle: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distancia_m: Int? = null,
    val aceptada_en: String? = null,
    val llegada_en: String? = null,
    val respuesta: String? = null,
    val respuesta_en: String? = null,
    val subio_en: String? = null,
    val codigo_seguridad: String? = null,
    val puede_no_presento: Boolean = false
)

data class AceptarReservaResponse(
    val message: String? = null,
    val asientos_disponibles: Int? = null,
    val viaje: ViajeActivoDto? = null
)

/** Respuesta de Llegué, Subió, No se presentó y Terminar. */
data class ViajeAccionResponse(
    val message: String? = null,
    val viaje: ViajeActivoDto? = null,
    val asientos_disponibles: Int? = null,
    val total: Int? = null,
    val metodo_pago: String? = null,
    val pago_registrado: Boolean? = null
)

data class RechazoRequest(val motivo: String? = null)

data class FinViajeRequest(val efectivo_recibido: Boolean? = null)

data class PanicRequest(
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class PanicResponse(
    val id_alerta: Int = 0,
    val estado: String = "",
    val message: String? = null
)

data class PanicStatusDto(
    val activa: Boolean = false,
    val id_alerta: Int? = null
)

/** Alerta de pánico tal como la ve el administrador. */
data class PanicAlertDto(
    val id_alerta: Int = 0,
    val id_conductor: Int = 0,
    val nombre: String = "",
    val fono_celular: String? = null,
    val fono_emergencia: String? = null,
    val patente: String? = null,
    val linea: String? = null,
    val estado: String = "",
    val creada_en: String? = null,
    val actualizada_en: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)
