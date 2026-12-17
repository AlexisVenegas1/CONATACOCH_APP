package com.example.conatacochapp.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.SummaryDto
import com.example.conatacochapp.data.network.safeApiCall
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Indicadores generales de la operación. */
class ResumenFragment : Fragment(R.layout.fragment_admin_resumen) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<View>(R.id.btnActualizarResumen).setOnClickListener { cargar(view) }
        view.findViewById<View>(R.id.btnReportesFallos).setOnClickListener { ReportesFallos(this).mostrar() }
        cargar(view)
    }

    private fun cargar(raiz: View) {
        val estado = raiz.findViewById<TextView>(R.id.tvResumenEstado)
        estado.text = "Actualizando..."

        viewLifecycleOwner.lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.getSummary() }) {
                is ApiResult.Success -> {
                    val resumen = resultado.data ?: SummaryDto()
                    raiz.findViewById<TextView>(R.id.tvKpiConductores).text = resumen.total_conductores.toString()
                    raiz.findViewById<TextView>(R.id.tvKpiActivos).text = resumen.conductores_activos.toString()
                    raiz.findViewById<TextView>(R.id.tvKpiEnRuta).text = resumen.vehiculos_en_ruta.toString()
                    raiz.findViewById<TextView>(R.id.tvKpiRecaudacion).text = AdminFormat.pesos(resumen.recaudacion_hoy)
                    raiz.findViewById<TextView>(R.id.tvKpiAlertas).text = resumen.alertas_hoy.toString()
                    raiz.findViewById<TextView>(R.id.tvResumenRutas).text = listOf(
                        "Rutas con recorrido real: ${resumen.rutas_con_trazado} de ${resumen.rutas_total}",
                        "Reservas de hoy: ${resumen.reservas_hoy}",
                        "Mensajes sin leer en la central: ${resumen.mensajes_sin_leer}",
                        "Alertas de pánico activas: ${resumen.alertas_panico_activas}",
                        "Autos registrados: ${resumen.autos_registrados} (${resumen.autos_en_turno} en turno)",
                        "Autos con documentos vencidos: ${resumen.autos_documentos_vencidos}",
                        "Licencias vencidas: ${resumen.licencias_vencidas} · por vencer en 30 días: ${resumen.licencias_por_vencer}"
                    ).joinToString("\n")

                    (safeApiCall { RetrofitClient.adminApi.getDatabases() } as? ApiResult.Success)?.data?.let { bd ->
                        val tvRutas = raiz.findViewById<TextView>(R.id.tvResumenRutas)
                        tvRutas.text = tvRutas.text.toString() + "\n\n" + AdminFormat.textoBasesDeDatos(bd)
                    }

                    val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    estado.text = "Actualizado a las $hora"
                }
                is ApiResult.Failure -> {
                    estado.text = resultado.message
                    if (resultado.code == 401) manejarError(resultado)
                }
            }
        }
    }
}
