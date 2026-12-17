package com.example.conatacochapp.data.network

// Datos de las funciones de pasajero, conductor y administrador agregadas en la cuarta entrega.
// Los nombres de campo siguen el estilo del backend (snake_case).

/** GET /api/status: versión del servidor (sirve para avisar si el backend de AWS está desactualizado). */
data class EstadoServidorDto(
    val status: String? = null,
    val version: String? = null,
    val funciones: List<String>? = null
)

// ---------- Pasajero ----------

/** Aviso de la campana del pasajero: de la central o de una de sus reservas. */
data class AvisoPasajeroDto(
    val id: String = "",
    val tipo: String = "",
    val titulo: String = "",
    val mensaje: String = "",
    val fecha: String? = null
)

data class SoporteRequest(
    val mensaje: String,
    val contacto: String? = null
)

// ---------- Conductor ----------

data class RutaAsignadaDto(
    val folio: String = "",
    val nro_linea: String? = null,
    val nombre: String? = null
)

/** Ficha del conductor (GET /api/driver/me): licencia, vehículo y ruta asignada. */
data class ConductorFichaDto(
    val id_conductor: Int? = null,
    val nombre: String = "",
    val rut: String? = null,
    val correo: String? = null,
    val clase_licencia_a2_a3: String? = null,
    val linea: String? = null,
    val estado: String? = null,
    val direccion_comuna: String? = null,
    val fono_celular: String? = null,
    val fono_emergencia: String? = null,
    val fecha_vencimiento_lic: String? = null,
    val dias_para_vencer_licencia: Int? = null,
    val patente: String? = null,
    val capacidad_maxima: Int? = null,
    val asientos_disponibles: Int? = null,
    val estado_operativo: String? = null,
    val ruta: RutaAsignadaDto? = null
)

/** Un viaje del conductor (reserva que aceptó). */
data class ViajeConductorDto(
    val id_reserva: Int = 0,
    val folio: String = "",
    val nro_linea: String? = null,
    val ruta: String? = null,
    val metodo_pago: String = "",
    val estado: String = "",
    val aceptada_en: String? = null,
    val finalizada_en: String? = null,
    val tarifa: Int? = null
)

data class PeriodoGananciasDto(
    val viajes: Int = 0,
    val viajes_efectivo: Int = 0,
    val viajes_rutpay: Int = 0,
    val efectivo_estimado: Int = 0,
    /** Efectivo que el conductor confirmó al terminar los viajes (servidor 3.4 en adelante). */
    val efectivo: Int? = null,
    val rutpay: Int = 0,
    val total: Int = 0
)

/** GET /api/driver/earnings: hoy, últimos 7 días y últimos 30 días. */
data class GananciasDto(
    val tarifa: Int = 0,
    val hoy: PeriodoGananciasDto = PeriodoGananciasDto(),
    val semana: PeriodoGananciasDto = PeriodoGananciasDto(),
    val mes: PeriodoGananciasDto = PeriodoGananciasDto()
)

data class PasajeroEsperandoDto(
    val id_reserva: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val metodo_pago: String = "",
    val creada_en: String? = null,
    val calle: String? = null,
    val distancia_m: Int? = null
)

data class DemandaCalleDto(
    val calle: String = "",
    val pasajeros: Int = 0
)

/** GET /api/driver/zone: pasajeros esperando en la línea del conductor. */
data class ZonaDto(
    val folio: String? = null,
    val nro_linea: String? = null,
    /** "Tu pasajero": viajes que este conductor aceptó y siguen en curso. */
    val mis_pasajeros: List<ViajeActivoDto> = emptyList(),
    val pendientes: List<PasajeroEsperandoDto> = emptyList(),
    val resumen: List<DemandaCalleDto> = emptyList(),
    val colectivos_en_servicio: Int = 0
)

data class AlertaPropiaDto(
    val id_alerta: Int = 0,
    val estado: String = "",
    val creada_en: String? = null,
    val atendida_en: String? = null
)

data class AvisoCentralRequest(
    val tipo: String
)

data class CambioClaveRequest(
    val actual: String,
    val nueva: String
)

// ---------- Administrador ----------

/** Mensaje recibido en la central: soporte de un pasajero o aviso rápido de un conductor. */
data class MensajeCentralDto(
    val id_mensaje: Int = 0,
    val origen: String = "",
    val tipo: String = "",
    val mensaje: String = "",
    val contacto: String? = null,
    val creado_en: String? = null,
    val leido_en: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val id_conductor: Int? = null,
    val conductor: String? = null,
    val patente: String? = null,
    val linea: String? = null
)

data class EstadoTrazadosDto(
    val en_cola: Int = 0,
    val por_estado: List<ConteoEstadoDto> = emptyList(),
    val problemas: List<ProblemaTrazadoDto> = emptyList()
)

data class ConteoEstadoDto(
    val estado: String = "",
    val rutas: Int = 0
)

data class ProblemaTrazadoDto(
    val folio: String = "",
    val nro_linea: String? = null,
    val nombre: String? = null,
    val estado: String? = null,
    val detalle: String? = null
)

data class TarifaRequest(
    val tarifa: Int?
)

data class TarifaDto(
    val folio: String = "",
    val tarifa: Int = 0
)
