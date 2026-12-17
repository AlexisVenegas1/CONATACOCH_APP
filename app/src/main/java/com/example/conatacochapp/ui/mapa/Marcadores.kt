package com.example.conatacochapp.ui.mapa

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.ContextCompat
import com.example.conatacochapp.R
import com.example.conatacochapp.ruta.RutaLogica
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory

/**
 * Marcadores con la paleta de CONATACOCH (verde, blanco y negro) en lugar de los pines de colores de Google.
 * Todos se centran sobre su posición: usar anchor(0.5f, 0.5f) en el MarkerOptions.
 */
object Marcadores {

    private val cache = HashMap<String, BitmapDescriptor>()

    /**
     * Colectivo: círculo negro con los asientos libres en blanco y un aro del color de los asientos
     * (4 y 3 verde, 2 y 1 amarillo). Lleno: círculo rojo con un 0.
     */
    fun colectivo(contexto: Context, asientosLibres: Int?): BitmapDescriptor =
        cache.getOrPut("colectivo-$asientosLibres") {
            val color = Color.parseColor(RutaLogica.colorAsientos(asientosLibres))
            val lleno = asientosLibres != null && asientosLibres <= 0
            circulo(
                contexto, diametroDp = 40,
                relleno = if (lleno) color else ContextCompat.getColor(contexto, R.color.conatacoch_negro),
                aro = if (asientosLibres == null) ContextCompat.getColor(contexto, R.color.conatacoch_verde) else color,
                texto = asientosLibres?.coerceAtLeast(0)?.toString() ?: "C"
            )
        }

    /** Tu pasajero (reserva que aceptaste): más grande, verde oscuro, distinto de la P de los que esperan. */
    fun tuPasajero(contexto: Context): BitmapDescriptor =
        cache.getOrPut("tu-pasajero") {
            circulo(
                contexto, diametroDp = 42,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_verde_oscuro),
                aro = ContextCompat.getColor(contexto, R.color.conatacoch_verde),
                texto = "P"
            )
        }

    /** Inicio de la ruta: círculo verde con una A. */
    fun salida(contexto: Context): BitmapDescriptor =
        cache.getOrPut("salida") {
            circulo(
                contexto, diametroDp = 30,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_verde),
                aro = Color.WHITE, texto = "A", colorTexto = ContextCompat.getColor(contexto, R.color.conatacoch_negro)
            )
        }

    /** Fin de la ruta: círculo negro con una B. */
    fun llegada(contexto: Context): BitmapDescriptor =
        cache.getOrPut("llegada") {
            circulo(
                contexto, diametroDp = 30,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_negro),
                aro = Color.WHITE, texto = "B"
            )
        }

    /** Dónde subirse (búsqueda por ubicación): círculo blanco con aro verde y una S. */
    fun subida(contexto: Context): BitmapDescriptor =
        cache.getOrPut("subida") {
            circulo(
                contexto, diametroDp = 30,
                relleno = Color.WHITE,
                aro = ContextCompat.getColor(contexto, R.color.conatacoch_verde_oscuro),
                texto = "S", colorTexto = ContextCompat.getColor(contexto, R.color.conatacoch_verde_oscuro)
            )
        }

    /** Pasajero esperando un colectivo (zona de demanda del conductor). */
    fun pasajero(contexto: Context): BitmapDescriptor =
        cache.getOrPut("pasajero") {
            circulo(
                contexto, diametroDp = 32,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_verde),
                aro = ContextCompat.getColor(contexto, R.color.conatacoch_negro),
                texto = "P", colorTexto = ContextCompat.getColor(contexto, R.color.conatacoch_negro)
            )
        }

    /** Calle elegida en la lista del recorrido. */
    fun calle(contexto: Context): BitmapDescriptor =
        cache.getOrPut("calle") {
            circulo(
                contexto, diametroDp = 24,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_negro),
                aro = ContextCompat.getColor(contexto, R.color.conatacoch_verde), texto = null
            )
        }

    /** Punto del trazado que el administrador está editando: círculo verde sin texto. */
    fun puntoDeTrazado(contexto: Context): BitmapDescriptor =
        cache.getOrPut("punto") {
            circulo(
                contexto, diametroDp = 22,
                relleno = ContextCompat.getColor(contexto, R.color.conatacoch_verde),
                aro = Color.WHITE, texto = null
            )
        }

    private fun circulo(
        contexto: Context,
        diametroDp: Int,
        relleno: Int,
        aro: Int,
        texto: String?,
        colorTexto: Int = Color.WHITE
    ): BitmapDescriptor {
        val densidad = contexto.resources.displayMetrics.density
        val lado = (diametroDp * densidad).toInt().coerceAtLeast(8)
        val bitmap = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(bitmap)
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
        val centro = lado / 2f
        val grosorAro = 3f * densidad

        // Borde blanco exterior (se ve sobre cualquier fondo), aro de color y relleno
        pincel.color = Color.WHITE
        lienzo.drawCircle(centro, centro, centro, pincel)
        pincel.color = aro
        lienzo.drawCircle(centro, centro, centro - 1.5f * densidad, pincel)
        pincel.color = relleno
        lienzo.drawCircle(centro, centro, centro - 1.5f * densidad - grosorAro, pincel)

        if (texto != null) {
            pincel.color = colorTexto
            pincel.textAlign = Paint.Align.CENTER
            pincel.typeface = Typeface.DEFAULT_BOLD
            pincel.textSize = lado * 0.42f
            val baseY = centro - (pincel.descent() + pincel.ascent()) / 2f
            lienzo.drawText(texto, centro, baseY, pincel)
        }
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}
