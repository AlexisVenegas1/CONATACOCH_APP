package com.example.conatacochapp.ui.admin

import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.conatacochapp.AdminActivity
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.BasesDatosDto
import com.example.conatacochapp.data.network.DocumentosAutoDto
import java.text.NumberFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

/** Utilidades de formato y validación compartidas por las pantallas del administrador. */
object AdminFormat {

    private val localeChile: Locale = Locale.Builder().setLanguage("es").setRegion("CL").build()

    private val formatoPesos: NumberFormat = NumberFormat.getCurrencyInstance(localeChile).apply {
        maximumFractionDigits = 0
    }

    /** 1234.0 -> "$1.234" */
    fun pesos(monto: Double): String = formatoPesos.format(monto)

    /** "2026-10-19T14:30:00.000Z" (hora UTC del servidor) -> "2026-10-19 11:30" en la hora del teléfono */
    fun fechaCorta(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        return try {
            val entrada = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSX", Locale.ROOT)
            val fecha = entrada.parse(iso)
            if (fecha != null) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(fecha) else sinConvertir(iso)
        } catch (e: ParseException) {
            sinConvertir(iso)
        }
    }

    private fun sinConvertir(iso: String): String = iso.replace('T', ' ').take(16)

    /** "Juan Pérez" -> "JP" */
    fun iniciales(nombre: String): String {
        val partes = nombre.trim().split(" ").filter { it.isNotBlank() }
        return when {
            partes.size >= 2 -> "${partes[0].first().uppercaseChar()}${partes[1].first().uppercaseChar()}"
            partes.size == 1 -> partes[0].take(2).uppercase(Locale.ROOT)
            else -> "?"
        }
    }

    /** "12.345.678-5" o "123456785" -> "12345678-5" */
    fun normalizarRut(crudo: String): String {
        val limpio = crudo.replace(".", "").replace("-", "").replace(" ", "").uppercase(Locale.ROOT)
        if (limpio.length < 2) return limpio
        return limpio.dropLast(1) + "-" + limpio.last()
    }

    /** Valida un RUT chileno con el dígito verificador (módulo 11). */
    fun rutValido(crudo: String): Boolean {
        val partes = normalizarRut(crudo).split("-")
        if (partes.size != 2) return false
        val cuerpo = partes[0]
        val dv = partes[1]
        if (cuerpo.length !in 7..8 || !cuerpo.all { it.isDigit() }) return false

        var suma = 0
        var multiplicador = 2
        for (c in cuerpo.reversed()) {
            suma += (c - '0') * multiplicador
            multiplicador = if (multiplicador == 7) 2 else multiplicador + 1
        }
        val resto = 11 - (suma % 11)
        val esperado = when (resto) {
            11 -> "0"
            10 -> "K"
            else -> resto.toString()
        }
        return dv == esperado
    }

    /**
     * Teléfono chileno de 9 dígitos, con o sin +56, admitiendo espacios, guiones y paréntesis.
     * Devuelve "+56XXXXXXXXX" o null. Con [movil], debe empezar con 9 (mismas reglas que el servidor).
     */
    fun normalizarTelefono(crudo: String, movil: Boolean = false): String? {
        var digitos = crudo.filterNot { it == ' ' || it == '-' || it == '(' || it == ')' || it == '.' }
        if (digitos.startsWith("+")) digitos = digitos.drop(1)
        if (digitos.isEmpty() || !digitos.all { it.isDigit() }) return null
        if (digitos.length == 11 && digitos.startsWith("56")) digitos = digitos.drop(2)
        if (digitos.length != 9) return null
        if (movil && !digitos.startsWith("9")) return null
        return "+56$digitos"
    }

    /** "+56912345678" -> "+56 9 1234 5678" para mostrar. */
    fun telefonoLegible(guardado: String?): String {
        if (guardado.isNullOrBlank()) return ""
        val d = guardado.removePrefix("+56")
        return if (d.length == 9 && d.all { it.isDigit() }) "+56 ${d[0]} ${d.substring(1, 5)} ${d.substring(5)}" else guardado
    }

    /** Patente chilena BBBB10 (desde 2007) o BB1000 (antigua). Devuelve la patente limpia o null. */
    fun normalizarPatente(crudo: String): String? {
        val p = crudo.uppercase(Locale.ROOT).filterNot { it == ' ' || it == '-' || it == '.' || it == '·' }
        val nueva = p.length == 6 && p.take(4).all { it in 'A'..'Z' } && p.takeLast(2).all { it.isDigit() }
        val antigua = p.length == 6 && p.take(2).all { it in 'A'..'Z' } && p.takeLast(4).all { it.isDigit() }
        return if (nueva || antigua) p else null
    }

    /** "BXPS99" -> "BXPS·99", "AB1234" -> "AB·1234" (como se lee en la placa). */
    fun patenteLegible(patente: String?): String {
        if (patente.isNullOrBlank()) return ""
        return when {
            patente.length == 6 && patente.take(4).all { it.isLetter() } -> "${patente.take(4)}·${patente.takeLast(2)}"
            patente.length == 6 && patente.take(2).all { it.isLetter() } -> "${patente.take(2)}·${patente.takeLast(4)}"
            else -> patente
        }
    }

    /** "2026-03-15" -> "15-03-2026"; vacío si no hay fecha. */
    fun fechaChilena(iso: String?): String {
        if (iso.isNullOrBlank() || iso.length < 10) return ""
        val (a, m, d) = iso.take(10).split("-").let { if (it.size == 3) Triple(it[0], it[1], it[2]) else return iso }
        return "$d-$m-$a"
    }

    /** Suma años a "AAAA-MM-DD" (un 29 de febrero pasa al 28 si el año de destino no es bisiesto). */
    fun sumarAnios(iso: String, anios: Int): String? {
        val partes = iso.split("-").mapNotNull { it.toIntOrNull() }
        if (partes.size != 3) return null
        val (a, m, d) = partes
        val destino = a + anios
        val bisiesto = (destino % 4 == 0 && destino % 100 != 0) || destino % 400 == 0
        val dia = if (m == 2 && d == 29 && !bisiesto) 28 else d
        return "%04d-%02d-%02d".format(Locale.ROOT, destino, m, dia)
    }

    /**
     * Estado de los documentos de un auto para la etiqueta de la lista:
     * "Vencido" si algún documento venció, "Sin documentos" si falta alguno, "Por vencer" si alguno vence
     * en 30 días y "Al día" si están todos vigentes.
     */
    fun estadoDocumentos(d: DocumentosAutoDto): String = when {
        d.vencidos.isNotEmpty() -> "Vencido"
        d.faltantes.isNotEmpty() -> "Sin documentos"
        d.por_vencer.isNotEmpty() -> "Por vencer"
        else -> "Al día"
    }

    /** Detalle legible: "SOAP venció el 31-03-2026 · falta revisión técnica". */
    fun detalleDocumentos(d: DocumentosAutoDto): String {
        val partes = mutableListOf<String>()
        d.vencidos.forEach { partes.add("${primeraMayuscula(it.documento)} venció el ${fechaChilena(it.vencimiento)}") }
        d.por_vencer.forEach { partes.add("${primeraMayuscula(it.documento)} vence el ${fechaChilena(it.vencimiento)}") }
        if (d.faltantes.isNotEmpty()) partes.add("Falta: " + d.faltantes.joinToString(", "))
        return partes.joinToString(" · ")
    }

    private fun primeraMayuscula(t: String): String = t.replaceFirstChar { it.uppercase(Locale.ROOT) }

    /** Estado de las dos bases para el resumen: PostgreSQL (relacional) y MongoDB (no relacional). */
    fun textoBasesDeDatos(bd: BasesDatosDto): String {
        val t = bd.postgresql.tablas
        val pg = "PostgreSQL (relacional): conectada · ${t["rutas"] ?: 0} rutas, ${t["conductores"] ?: 0} conductores, " +
            "${t["vehiculos"] ?: 0} autos, ${t["reservas"] ?: 0} reservas"
        val m = bd.mongodb
        val c = m.colecciones
        val mongo = when {
            !m.configurado -> "MongoDB (no relacional): sin configurar en el servidor (falta MONGODB_URI)"
            !m.conectado -> "MongoDB (no relacional): sin conexión; el servidor sigue con PostgreSQL"
            c == null -> "MongoDB (no relacional): conectada"
            else -> "MongoDB (no relacional): conectada · ${c["flota_tiempo_real"] ?: 0} colectivos en vivo, " +
                "${c["historial_gps"] ?: 0} posiciones en el historial, ${c["rutas_geo"] ?: 0} rutas en GeoJSON"
        }
        return "$pg\n$mongo"
    }

    /** "rutpay" -> "RutPay", "efectivo" -> "Efectivo" (los pagos antiguos sin método son RutPay). */
    fun nombreMetodoPago(codigo: String?): String = when (codigo) {
        "efectivo" -> "Efectivo"
        else -> "RutPay"
    }

    /** Escapa un campo para CSV (comillas dobles y separadores). */
    fun campoCsv(valor: String?): String {
        val texto = valor ?: ""
        return if (texto.contains(';') || texto.contains('"') || texto.contains('\n')) {
            "\"" + texto.replace("\"", "\"\"") + "\""
        } else {
            texto
        }
    }
}

fun Fragment.toast(mensaje: String) {
    context?.let { Toast.makeText(it, mensaje, Toast.LENGTH_SHORT).show() }
}

/** Para mensajes largos que se alcanzan a leer completos. */
fun Fragment.toastLargo(mensaje: String) {
    context?.let { Toast.makeText(it, mensaje, Toast.LENGTH_LONG).show() }
}

/** Muestra el error de una llamada; si el token venció (401) cierra la sesión del administrador. */
fun Fragment.manejarError(error: ApiResult.Failure) {
    if (error.code == 401) {
        (activity as? AdminActivity)?.cerrarSesion("Tu sesión expiró. Inicia sesión nuevamente.")
    } else {
        toast(error.message)
    }
}
