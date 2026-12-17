package com.example.conatacochapp.ui.comun

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.conatacochapp.data.local.Preferencias

/**
 * Tono corto y vibración para avisos importantes. Sin voz (en la calle no se escucha y distrae al manejar), y el tono
 * se puede apagar en Configuración: entonces queda solo la vibración y el aviso en pantalla.
 */
object Alerta {

    /** [larga]: dos pulsos fuertes (reserva nueva, colectivo llegó); si no, uno corto (respuesta del pasajero). */
    fun sonarYVibrar(contexto: Context, vibrar: Boolean = true, larga: Boolean = true) {
        if (Preferencias(contexto).sonidoAvisos) try {
            val tono = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            tono.startTone(if (larga) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK, 600)
            Handler(Looper.getMainLooper()).postDelayed({ tono.release() }, 900)
        } catch (e: RuntimeException) {
            // algunos teléfonos no entregan el generador de tonos; queda la vibración
        }
        if (!vibrar) return
        val vibrador: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            contexto.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            contexto.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val patron = if (larga) longArrayOf(0, 450, 150, 450) else longArrayOf(0, 250)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrador?.vibrate(VibrationEffect.createWaveform(patron, -1))
        } else {
            @Suppress("DEPRECATION")
            vibrador?.vibrate(patron, -1)
        }
    }
}
