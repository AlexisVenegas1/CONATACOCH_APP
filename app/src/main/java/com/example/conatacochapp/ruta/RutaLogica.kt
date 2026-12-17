package com.example.conatacochapp.ruta

import com.example.conatacochapp.data.network.ReservaDto
import com.example.conatacochapp.data.network.RutaBusquedaDto
import com.example.conatacochapp.data.network.ViajeActivoDto
import com.example.conatacochapp.ui.admin.AdminFormat
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Coordenada simple, sin depender de Google Maps (así esta lógica se puede probar sin un teléfono). */
data class Punto(val lat: Double, val lng: Double)

/**
 * Reglas del buscador de rutas, de la reserva y de los textos de la app.
 * No usa nada de Android, para poder probarla con pruebas unitarias.
 */
object RutaLogica {

    const val MIN_LETRAS_BUSQUEDA = 2

    /** Avisos rápidos del conductor a la central (los mismos tipos que acepta el servidor). */
    val AVISOS_CENTRAL: List<Pair<String, String>> = listOf(
        "trafico" to "Tráfico detenido",
        "desvio" to "Tomo un desvío",
        "lleno" to "Voy lleno, sin asientos",
        "terminal" to "Llegué al terminal",
        "mecanico" to "Problema mecánico",
        "accidente" to "Accidente en la ruta"
    )

    fun consultaValida(texto: String): Boolean = texto.trim().length >= MIN_LETRAS_BUSQUEDA

    // ---------- Textos del colectivo ----------

    /** "Colectivo N° 105", o el folio si el registro del Ministerio no trae número de línea. */
    fun etiquetaColectivo(nroLinea: String?, folio: String): String =
        if (!nroLinea.isNullOrBlank()) "COLECTIVO N° ${nroLinea.trim()}" else "SERVICIO FOLIO $folio"

    /** "N° 105" para la lista de resultados. */
    fun etiquetaCorta(nroLinea: String?, folio: String): String =
        if (!nroLinea.isNullOrBlank()) "N° ${nroLinea.trim()}" else "Folio $folio"

    fun nombreDeRuta(nombre: String?, folio: String): String =
        if (!nombre.isNullOrBlank()) nombre.trim() else "Ruta folio $folio"

    /**
     * Segunda línea de cada resultado. Si vino de la búsqueda por ubicación: por qué calle pasa y a cuántos metros;
     * si no, las comunas por las que pasa y la organización.
     */
    fun detalleDeResultado(ruta: RutaBusquedaDto): String {
        val distancia = ruta.distancia_m
        if (distancia != null) {
            val partes = mutableListOf<String>()
            val calle = ruta.calle_cercana?.takeIf { it.isNotBlank() }
            partes.add(if (calle != null) "Pasa a ${metros(distancia)} por $calle" else "Pasa a ${metros(distancia)}")
            ruta.distancia_destino_m?.let { partes.add("te deja a ${metros(it)} del destino") }
            return partes.joinToString(" · ")
        }
        val partes = mutableListOf<String>()
        if (ruta.comunas.isNotEmpty()) partes.add(ruta.comunas.joinToString(", "))
        if (!ruta.operador.isNullOrBlank()) partes.add(ruta.operador.trim())
        return partes.joinToString(" · ")
    }

    /** "Súbete en AV. PAJARITOS, a 150 m (2 min caminando)" si la ruta vino de una búsqueda por ubicación. */
    fun textoSubida(ruta: RutaBusquedaDto?): String? {
        val distancia = ruta?.distancia_m ?: return null
        val calle = ruta.calle_cercana?.takeIf { it.isNotBlank() } ?: return null
        return "Súbete en $calle, a ${metros(distancia)} (${minutosCaminando(distancia)})"
    }

    /** "Bájate en CHACABUCO, a 80 m de tu destino" si la ruta vino de "¿cómo llego a...?". */
    fun textoBajada(ruta: RutaBusquedaDto?): String? {
        val distancia = ruta?.distancia_destino_m ?: return null
        val calle = ruta.calle_destino?.takeIf { it.isNotBlank() } ?: return null
        return "Bájate en $calle, a ${metros(distancia)} de tu destino"
    }

    /** Estado del recorrido real en el mapa, para el pasajero y el conductor. */
    fun textoTrazado(estado: String?, fuente: String?): String = when (estado) {
        "listo" -> if (fuente == "admin") "Recorrido dibujado por la central" else "Recorrido real sobre las calles del registro"
        "parcial" -> "Recorrido real. Algunas calles del registro no aparecen en el mapa con ese nombre."
        "generando" -> "Calculando el recorrido real sobre las calles..."
        "sin_datos" -> "Esta ruta todavía no tiene su recorrido en el mapa."
        else -> "El recorrido en el mapa aún no está disponible. Puedes reservar igual."
    }

    fun trazadoEnProceso(estado: String?): Boolean = estado == "generando"

    /** Etiqueta corta del estado de un viaje para las listas. */
    fun nombreEstadoViaje(estado: String): String = when (estado) {
        "pendiente" -> "Pendiente"
        "aceptada" -> "En curso"
        "finalizada" -> "Terminado"
        "cancelada" -> "Cancelado"
        "no_presento" -> "No se presentó"
        "vencida" -> "Sin respuesta"
        else -> estado
    }

    /**
     * El servidor responde 404 "Ruta no encontrada." cuando no conoce la dirección pedida: significa que el
     * backend instalado en AWS es una versión anterior a esta app.
     */
    fun esServidorDesactualizado(codigo: Int?, mensaje: String?): Boolean =
        codigo == 404 && mensaje?.trim() == "Ruta no encontrada."

    const val MENSAJE_SERVIDOR_DESACTUALIZADO =
        "El servidor tiene una versión anterior del backend y no tiene esta función. " +
            "Sube el backend nuevo a AWS y reinícialo (ver la guía, sección Mantención)."

    private fun metros(m: Int): String = if (m < 1000) "$m m" else "${((m / 100.0).roundToInt() / 10.0).toString().replace('.', ',')} km"

    private fun minutosCaminando(m: Int): String = "${maxOf(1, (m / 80.0).roundToInt())} min caminando"

    fun textoColectivosEnServicio(cantidad: Int): String = when (cantidad) {
        0 -> "Ningún colectivo en servicio en este momento"
        1 -> "1 colectivo en servicio ahora"
        else -> "$cantidad colectivos en servicio ahora"
    }

    // ---------- Reserva ----------

    fun nombreMetodoPago(codigo: String): String = when (codigo) {
        "rutpay" -> "RutPay"
        "efectivo" -> "Efectivo"
        else -> codigo
    }

    fun reservaAbierta(estado: String): Boolean = estado == "pendiente" || estado == "aceptada"

    fun tituloReserva(estado: String): String = when (estado) {
        "pendiente" -> "Reserva enviada"
        "aceptada" -> "¡Un conductor aceptó tu reserva!"
        "no_presento" -> "Reserva cerrada"
        "vencida" -> "Nadie aceptó la reserva"
        "cancelada" -> "Reserva cancelada"
        "finalizada" -> "Viaje terminado"
        else -> "Reserva"
    }

    fun textoEstadoReserva(reserva: ReservaDto): String = when (reserva.estado) {
        "pendiente" -> if (reserva.sin_conductores) {
            "Ahora no hay conductores disponibles en tu línea. Tu reserva sigue activa por si alguno inicia su turno; " +
                "también puedes cancelarla e intentar más tarde."
        } else {
            "Esperando que un conductor la acepte..."
        }
        "aceptada" -> when {
            reserva.subio_en != null -> "Vas a bordo. ¡Buen viaje!"
            reserva.llegada_en != null && reserva.respuesta != null ->
                "Tu colectivo llegó. Le avisaste al conductor: ${textoRespuestaPasajero(reserva.respuesta)}." +
                    (reserva.codigo_seguridad?.let { "\nCódigo de seguridad: $it." } ?: "")
            reserva.llegada_en != null ->
                "¡Tu colectivo llegó${reserva.calle?.let { " a $it" } ?: ""}! Avísale al conductor si vas." +
                    (reserva.codigo_seguridad?.let { "\nCódigo de seguridad: $it." } ?: "")
            else -> textoEnCamino(reserva)
        }
        "no_presento" -> "El conductor llegó y marcó que no te presentaste. Puedes hacer una reserva nueva."
        "vencida" -> "Pasó mucho tiempo sin respuesta. Puedes intentar de nuevo."
        "cancelada" -> "Cancelaste esta reserva."
        "finalizada" -> "Gracias por viajar con CONATACOCH."
        else -> ""
    }

    private fun textoEnCamino(reserva: ReservaDto): String {
        val auto = listOfNotNull(reserva.marca, reserva.modelo).joinToString(" ").takeIf { it.isNotBlank() }
        val quien = listOfNotNull(
            reserva.conductor?.takeIf { it.isNotBlank() },
            auto,
            reserva.patente?.takeIf { it.isNotBlank() }?.let { "patente ${AdminFormat.patenteLegible(it)}" }
        ).joinToString(" · ")
        val inicio = if (quien.isEmpty()) "Tu colectivo va en camino." else "Va en camino: $quien"
        // El código lo dice el conductor al llegar: así el pasajero confirma que es su colectivo.
        val codigo = reserva.codigo_seguridad?.takeIf { it.isNotBlank() }
        return if (codigo == null) inicio else "$inicio\nCódigo de seguridad: $codigo. Pídele al conductor que te lo diga antes de subir."
    }

    /** Lo que el pasajero le dijo al conductor, como lo ve él mismo. */
    fun textoRespuestaPasajero(respuesta: String?): String = when (respuesta) {
        "voy" -> "Ya voy"
        "2min" -> "Necesito 2 minutos"
        "no_voy" -> "Ya no voy"
        else -> ""
    }

    /** Lo que contestó el pasajero, en grande en la pantalla del conductor. */
    fun textoRespuestaConductor(respuesta: String?): String = when (respuesta) {
        "voy" -> "YA VA"
        "2min" -> "NECESITA 2 MINUTOS"
        "no_voy" -> "YA NO VA"
        else -> ""
    }

    fun textoPersonas(n: Int): String = if (n == 1) "1 persona" else "$n personas"

    /** Color de los asientos libres: 4 y 3 verde, 2 y 1 amarillo, 0 rojo (lleno). Sin dato, gris. */
    fun colorAsientos(asientos: Int?): String = when {
        asientos == null -> "#64748B"
        asientos <= 0 -> "#DC2626"
        asientos <= 2 -> "#F59E0B"
        else -> "#10B981"
    }

    fun textoAsientos(asientos: Int): String = if (asientos <= 0) "LLENO" else asientos.toString()

    /** Paso del viaje del conductor: qué falta hacer con su pasajero. */
    fun pasoDelViaje(v: ViajeActivoDto): String = when {
        v.subio_en != null -> "A bordo. Termina el viaje al dejarlo."
        v.llegada_en != null && v.respuesta == null -> "Le avisamos que llegaste. Esperando su respuesta..."
        v.llegada_en != null -> "Respondió: ${textoRespuestaPasajero(v.respuesta)}"
        else -> "Ve a buscarlo y toca Llegué cuando estés ahí."
    }

    /** "a 350 m de ti" / "a 1,2 km de ti"; vacío si no se conoce la distancia. */
    fun textoDistancia(metros: Int?): String {
        if (metros == null || metros < 0) return ""
        if (metros < 1000) return "a $metros m de ti"
        val km = (metros / 100.0).roundToInt() / 10.0
        return "a ${km.toString().replace('.', ',')} km de ti"
    }

    /**
     * Quita puntos de una línea que casi no cambian su forma (Douglas-Peucker, tolerancia en metros).
     * El administrador corrige a mano una versión simplificada del recorrido real (cientos de puntos -> decenas).
     */
    fun simplificar(puntos: List<Punto>, toleranciaM: Double): List<Punto> {
        if (puntos.size <= 2) return puntos
        val lat0 = Math.toRadians(puntos.first().lat)
        val xy = puntos.map { Pair(it.lat * 111_320.0, it.lng * 111_320.0 * cos(lat0)) }
        val conservar = BooleanArray(puntos.size)
        conservar[0] = true
        conservar[puntos.lastIndex] = true
        val pila = ArrayDeque<Pair<Int, Int>>()
        pila.addLast(0 to puntos.lastIndex)
        while (pila.isNotEmpty()) {
            val (a, b) = pila.removeLast()
            val (ax, ay) = xy[a]
            val (bx, by) = xy[b]
            val dx = bx - ax
            val dy = by - ay
            val largo2 = dx * dx + dy * dy
            var maxD = -1.0
            var maxI = -1
            for (i in a + 1 until b) {
                val (px, py) = xy[i]
                val d = if (largo2 == 0.0) {
                    sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay))
                } else {
                    val t = (((px - ax) * dx + (py - ay) * dy) / largo2).coerceIn(0.0, 1.0)
                    val qx = ax + t * dx
                    val qy = ay + t * dy
                    sqrt((px - qx) * (px - qx) + (py - qy) * (py - qy))
                }
                if (d > maxD) {
                    maxD = d
                    maxI = i
                }
            }
            if (maxD > toleranciaM) {
                conservar[maxI] = true
                pila.addLast(a to maxI)
                pila.addLast(maxI to b)
            }
        }
        return puntos.filterIndexed { i, _ -> conservar[i] }
    }

    /** Simplifica subiendo la tolerancia hasta quedar con `maximo` puntos o menos. */
    fun simplificarHasta(puntos: List<Punto>, maximo: Int): List<Punto> {
        var tolerancia = 5.0
        var resultado = simplificar(puntos, tolerancia)
        while (resultado.size > maximo && tolerancia < 2_000.0) {
            tolerancia *= 1.5
            resultado = simplificar(puntos, tolerancia)
        }
        return resultado
    }

    /** Distancia en metros entre dos puntos (fórmula del semiverseno). */
    fun distanciaMetros(a: Punto, b: Punto): Double {
        val radio = 6_371_000.0
        val f1 = Math.toRadians(a.lat)
        val f2 = Math.toRadians(b.lat)
        val df = Math.toRadians(b.lat - a.lat)
        val dl = Math.toRadians(b.lng - a.lng)
        val h = sin(df / 2) * sin(df / 2) + cos(f1) * cos(f2) * sin(dl / 2) * sin(dl / 2)
        return 2 * radio * asin(sqrt(h))
    }

    /**
     * Revisa los datos para crear la cuenta del pasajero con las mismas reglas del servidor. Devuelve el problema
     * a mostrar o null si está todo bien.
     */
    fun problemaCuenta(nombre: String, correo: String, clave: String): String? {
        val n = nombre.trim()
        val c = correo.trim()
        return when {
            n.length < 2 || n.length > 100 -> "Escribe tu nombre."
            c.length > 100 || !Regex("^[^\\s@]{1,64}@[^\\s@]+\\.[^\\s@]{2,}$").matches(c) -> "El correo no es válido."
            clave.length < 8 || clave.length > 72 || clave.none { it.isLetter() } || clave.none { it.isDigit() } ->
                "La contraseña debe tener al menos 8 caracteres, con letras y números."
            else -> null
        }
    }
}
