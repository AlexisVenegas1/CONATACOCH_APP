package com.example.conatacochapp.ui.conductor

import android.app.Activity
import android.app.Dialog
import android.os.CountDownTimer
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ReservaConductorDto
import com.example.conatacochapp.ruta.RutaLogica
import com.example.conatacochapp.ui.comun.Alerta
import com.example.conatacochapp.ui.comun.Formato
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * Aviso de reserva a pantalla completa, como una llamada entrante: precio en grande, personas y medio de pago,
 * calle y distancia, y 30 segundos para responder. Si se acaba el tiempo cuenta como "sin respuesta".
 * [alResponder] recibe true (aceptar), false (rechazar) o null (se acabó el tiempo).
 */
class AvisoReserva(
    private val actividad: Activity,
    private val vibrar: Boolean,
    private val alResponder: (ReservaConductorDto, Boolean?) -> Unit
) {
    private var dialogo: Dialog? = null
    private var cuenta: CountDownTimer? = null

    fun abierto(): Boolean = dialogo?.isShowing == true

    fun mostrar(reserva: ReservaConductorDto, posicion: Int, total: Int) {
        if (actividad.isFinishing || actividad.isDestroyed) return
        cerrar()
        val d = Dialog(actividad, R.style.Theme_CONATACOCHAPP_PantallaCompleta)
        d.setContentView(R.layout.dialog_aviso_reserva)
        d.setCancelable(false)
        d.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        d.findViewById<TextView>(R.id.tvAvisoCuantas).text = "$posicion de $total"
        d.findViewById<TextView>(R.id.tvAvisoLinea).text = listOfNotNull(
            RutaLogica.etiquetaColectivo(reserva.nro_linea, reserva.folio),
            reserva.ruta?.takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        d.findViewById<TextView>(R.id.tvAvisoPrecio).text = (reserva.total ?: reserva.tarifa)?.let { Formato.pesos(it) } ?: "Tarifa de la ruta"
        d.findViewById<TextView>(R.id.tvAvisoPago).text =
            "${RutaLogica.textoPersonas(reserva.personas)} · ${RutaLogica.nombreMetodoPago(reserva.metodo_pago)}"
        d.findViewById<TextView>(R.id.tvAvisoCalle).text = reserva.calle?.let { "Espera en $it" } ?: "Espera en su ubicación"
        d.findViewById<TextView>(R.id.tvAvisoDistancia).text =
            RutaLogica.textoDistancia(reserva.distancia_m).ifEmpty { "Distancia desconocida (sin GPS del pasajero)" }

        val barra = d.findViewById<LinearProgressIndicator>(R.id.barraAviso)
        val tiempo = d.findViewById<TextView>(R.id.tvAvisoTiempo)
        var respondido = false
        fun responder(aceptar: Boolean?) {
            if (respondido) return
            respondido = true
            cerrar()
            alResponder(reserva, aceptar)
        }
        d.findViewById<MaterialButton>(R.id.btnAvisoAceptar).setOnClickListener { responder(true) }
        d.findViewById<MaterialButton>(R.id.btnAvisoRechazar).setOnClickListener { responder(false) }

        cuenta = object : CountDownTimer(SEGUNDOS * 1000L, 100L) {
            override fun onTick(restante: Long) {
                barra.progress = (restante / 100L).toInt()
                tiempo.text = "${(restante / 1000L) + 1} s para responder"
            }

            override fun onFinish() {
                barra.progress = 0
                responder(null)
            }
        }.start()

        dialogo = d
        d.show()
        Alerta.sonarYVibrar(actividad, vibrar)
    }

    fun cerrar() {
        cuenta?.cancel()
        cuenta = null
        dialogo?.dismiss()
        dialogo = null
    }

    companion object {
        const val SEGUNDOS = 30
    }
}
