package com.example.conatacochapp.ui.comun

import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** Formatos de pesos, fechas y distancias que usan las pantallas de pasajero y conductor. */
object Formato {

    private val chile: Locale = Locale.Builder().setLanguage("es").setRegion("CL").build()

    /** 1200 -> "$1.200" */
    fun pesos(monto: Int?): String {
        val f = NumberFormat.getIntegerInstance(chile)
        return "$" + f.format(monto ?: 0)
    }

    /** Fecha ISO del servidor (UTC) -> Date, o null si no se puede leer. */
    fun leerFecha(iso: String?): Date? {
        if (iso.isNullOrBlank()) return null
        for (patron in listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd")) {
            try {
                val formato = SimpleDateFormat(patron, Locale.ROOT)
                if (patron == "yyyy-MM-dd") formato.timeZone = TimeZone.getDefault()
                return formato.parse(iso)
            } catch (e: ParseException) {
                // se prueba el siguiente formato
            }
        }
        return null
    }

    /** "hoy 14:05", "ayer 09:30" o "18 oct 21:10", en la hora del teléfono. */
    fun fechaHora(iso: String?): String {
        val fecha = leerFecha(iso) ?: return iso?.replace('T', ' ')?.take(16) ?: "-"
        val hora = SimpleDateFormat("HH:mm", chile).format(fecha)
        val cal = Calendar.getInstance().apply { time = fecha }
        val hoy = Calendar.getInstance()
        val ayer = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        fun mismoDia(a: Calendar, b: Calendar) =
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        return when {
            mismoDia(cal, hoy) -> "hoy $hora"
            mismoDia(cal, ayer) -> "ayer $hora"
            else -> SimpleDateFormat("d MMM", chile).format(fecha).replace(".", "") + " $hora"
        }
    }

    /** "2028-12-31" -> "31-12-2028" */
    fun fechaCorta(texto: String?): String {
        val fecha = leerFecha(texto) ?: return texto ?: "-"
        return SimpleDateFormat("dd-MM-yyyy", chile).format(fecha)
    }

    /** 350 -> "350 m"; 1250 -> "1,3 km" */
    fun distancia(metros: Int?): String {
        if (metros == null || metros < 0) return ""
        if (metros < 1000) return "$metros m"
        val km = (metros / 100.0).roundToInt() / 10.0
        return "${km.toString().replace('.', ',')} km"
    }

    /** Minutos de caminata aproximados (80 m por minuto). */
    fun minutosCaminando(metros: Int?): String {
        if (metros == null || metros < 0) return ""
        val minutos = maxOf(1, (metros / 80.0).roundToInt())
        return "$minutos min caminando"
    }
}
