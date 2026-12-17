package com.example.conatacochapp.ui.admin

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.DriverDto
import com.example.conatacochapp.data.network.ReportResponse
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.comun.Hoja
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Calendar

/**
 * RF004 / HU-12: reporte de recaudación electrónica filtrable por fecha, conductor y línea,
 * con exportación a CSV (se abre en Excel o Google Sheets).
 */
class ReportesFragment : Fragment(R.layout.fragment_admin_reportes) {

    private var desde: String = hoy()
    private var hasta: String = hoy()
    private var conductores: List<DriverDto> = emptyList()
    private var ultimoReporte: ReportResponse? = null

    private lateinit var btnDesde: Button
    private lateinit var btnHasta: Button
    private lateinit var spConductor: Spinner
    private lateinit var etLinea: TextInputEditText
    private lateinit var tvTotal: TextView
    private lateinit var tvCantidad: TextView
    private lateinit var tvVacio: TextView
    private lateinit var progreso: ProgressBar
    private lateinit var adaptador: TransactionAdapter

    // El usuario elige dónde guardar el archivo; no se necesitan permisos de almacenamiento.
    private val exportarCsv = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) guardarCsv(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        btnDesde = view.findViewById(R.id.btnDesde)
        btnHasta = view.findViewById(R.id.btnHasta)
        spConductor = view.findViewById(R.id.spConductorReporte)
        etLinea = view.findViewById(R.id.etLineaReporte)
        tvTotal = view.findViewById(R.id.tvTotalRecaudado)
        tvCantidad = view.findViewById(R.id.tvTotalTransacciones)
        tvVacio = view.findViewById(R.id.tvReporteVacio)
        progreso = view.findViewById(R.id.progressReporte)

        adaptador = TransactionAdapter()
        val lista = view.findViewById<RecyclerView>(R.id.rvTransacciones)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adaptador

        actualizarBotonesFecha()
        btnDesde.setOnClickListener {
            elegirFecha(desde) {
                desde = it
                actualizarBotonesFecha()
            }
        }
        btnHasta.setOnClickListener {
            elegirFecha(hasta) {
                hasta = it
                actualizarBotonesFecha()
            }
        }

        view.findViewById<View>(R.id.btnGenerarReporte).setOnClickListener { generar() }
        view.findViewById<View>(R.id.btnExportarCsv).setOnClickListener { exportar() }
        view.findViewById<View>(R.id.btnCierresTurno).setOnClickListener { mostrarCierres(hasta) }
        view.findViewById<View>(R.id.btnReportesPdf).setOnClickListener { ReportesFallos(this).mostrar() }

        // Primero se cargan los conductores para el filtro y luego se genera el reporte de hoy.
        viewLifecycleOwner.lifecycleScope.launch {
            cargarConductores()
            consultarReporte()
        }
    }

    private suspend fun cargarConductores() {
        when (val resultado = safeApiCall { RetrofitClient.adminApi.getDrivers(null) }) {
            is ApiResult.Success -> {
                conductores = resultado.data.orEmpty()
                val opciones = listOf("Todos los conductores") + conductores.map { "${it.nombre} (${it.rut})" }
                spConductor.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, opciones).also {
                    it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                }
            }
            is ApiResult.Failure -> {
                if (resultado.code == 401) manejarError(resultado)
            }
        }
    }

    private fun generar() {
        viewLifecycleOwner.lifecycleScope.launch { consultarReporte() }
    }

    private suspend fun consultarReporte() {
        if (desde > hasta) {
            toast("La fecha \"Desde\" no puede ser posterior a \"Hasta\".")
            return
        }

        // Posición 0 = todos los conductores; getOrNull(-1) devuelve null.
        val idConductor = conductores.getOrNull(spConductor.selectedItemPosition - 1)?.id_conductor
        val linea = etLinea.text?.toString()?.trim().orEmpty().ifEmpty { null }

        progreso.visibility = View.VISIBLE
        tvVacio.visibility = View.GONE

        when (val resultado = safeApiCall {
            RetrofitClient.adminApi.getTransactions(desde, hasta, idConductor, linea)
        }) {
            is ApiResult.Success -> {
                val reporte = resultado.data ?: ReportResponse()
                ultimoReporte = reporte
                mostrar(reporte)
            }
            is ApiResult.Failure -> {
                ultimoReporte = null
                adaptador.submitList(emptyList())
                tvTotal.text = "-"
                tvCantidad.text = resultado.message
                manejarError(resultado)
            }
        }
        progreso.visibility = View.GONE
    }

    private fun mostrar(reporte: ReportResponse) {
        val total = totalDe(reporte)
        val cantidad = if (reporte.total_transacciones > 0) reporte.total_transacciones else reporte.transacciones.size

        tvTotal.text = AdminFormat.pesos(total)
        tvCantidad.text = "$cantidad pagos · $desde a $hasta\n" +
            "Efectivo ${AdminFormat.pesos(reporte.total_efectivo)} · RutPay ${AdminFormat.pesos(reporte.total_rutpay)}"
        adaptador.submitList(reporte.transacciones)
        tvVacio.visibility = if (reporte.transacciones.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Cierres de turno de un día: cuánto hizo cada conductor (viajes, efectivo confirmado y RutPay). */
    private fun mostrarCierres(fecha: String) {
        val hoja = com.example.conatacochapp.ui.comun.Hoja(requireActivity())
            .titulo("Cierres de turno", "Turnos iniciados el ${AdminFormat.fechaChilena(fecha)}")
        val caja = hoja.contenedor()
        hoja.en(caja).texto("Cargando...")
        hoja.mostrar()
        viewLifecycleOwner.lifecycleScope.launch {
            val r = safeApiCall { RetrofitClient.adminApi.getCierresTurno(fecha, null) }
            caja.removeAllViews()
            val h = hoja.en(caja)
            when (r) {
                is ApiResult.Success -> {
                    val c = r.data ?: return@launch
                    h.cifras(
                        "Total" to AdminFormat.pesos(c.totales.total.toDouble()),
                        "Turnos" to c.totales.turnos.toString(),
                        "Viajes" to c.totales.viajes.toString()
                    )
                    h.texto("Efectivo ${AdminFormat.pesos(c.totales.efectivo.toDouble())} · RutPay ${AdminFormat.pesos(c.totales.rutpay.toDouble())}", tamano = 13f)
                    if (c.turnos.isEmpty()) h.texto("Ningún turno ese día.")
                    c.turnos.forEach { t ->
                        h.fila(
                            titulo = listOfNotNull(t.conductor, t.patente?.let { AdminFormat.patenteLegible(it) }).joinToString(" · "),
                            detalle = listOfNotNull(
                                "${AdminFormat.fechaCorta(t.inicio).takeLast(5)} a ${t.fin?.let { AdminFormat.fechaCorta(it).takeLast(5) } ?: "en curso"}",
                                "${t.viajes} viajes",
                                "efectivo ${AdminFormat.pesos(t.efectivo.toDouble())}",
                                "RutPay ${AdminFormat.pesos(t.rutpay.toDouble())}",
                                t.efectivo_sin_confirmar.takeIf { it > 0 }?.let { "$it efectivo sin confirmar" }
                            ).joinToString(" · "),
                            derecha = AdminFormat.pesos(t.total.toDouble())
                        )
                    }
                }
                is ApiResult.Failure -> {
                    h.texto(r.message)
                    if (r.code == 401) manejarError(r)
                }
            }
        }
    }

    /** El total lo calcula el servidor y solo suma las transacciones completadas. */
    private fun totalDe(reporte: ReportResponse): Double = reporte.total_recaudado

    private fun exportar() {
        val reporte = ultimoReporte
        if (reporte == null || reporte.transacciones.isEmpty()) {
            toast("Genera un reporte con datos antes de exportar.")
            return
        }
        exportarCsv.launch("recaudacion_${desde}_${hasta}.csv")
    }

    private fun guardarCsv(uri: Uri) {
        val reporte = ultimoReporte ?: return
        val resolver = requireContext().contentResolver
        val total = totalDe(reporte)

        viewLifecycleOwner.lifecycleScope.launch {
            val guardado = withContext(Dispatchers.IO) {
                try {
                    resolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { escritor ->
                        // BOM para que Excel reconozca bien las tildes. Separador ";" (Excel en español).
                        escritor.write("\uFEFF")
                        escritor.write("Fecha;Conductor;Línea;Medio de pago;Monto (CLP);Estado;Código\r\n")
                        for (trx in reporte.transacciones) {
                            val fila = listOf(
                                AdminFormat.fechaCorta(trx.fecha),
                                trx.conductor ?: "Conductor #${trx.id_conductor ?: "-"}",
                                trx.linea ?: "",
                                AdminFormat.nombreMetodoPago(trx.metodo_pago),
                                numeroCsv(trx.monto),
                                trx.estado ?: "",
                                trx.codigo_autorizacion ?: ""
                            ).joinToString(";") { AdminFormat.campoCsv(it) }
                            escritor.write(fila + "\r\n")
                        }
                        escritor.write("Total;;;;${numeroCsv(total)};;\r\n")
                        true
                    } ?: false
                } catch (e: IOException) {
                    false
                }
            }
            toast(if (guardado) "Reporte exportado." else "No se pudo guardar el archivo.")
        }
    }

    private fun numeroCsv(monto: Double): String =
        if (monto % 1.0 == 0.0) monto.toLong().toString() else monto.toString()

    private fun actualizarBotonesFecha() {
        btnDesde.text = "Desde: $desde"
        btnHasta.text = "Hasta: $hasta"
    }

    private fun elegirFecha(actual: String, alElegir: (String) -> Unit) {
        val partes = actual.split("-").mapNotNull { it.toIntOrNull() }
        val ahora = Calendar.getInstance()
        val anio = partes.getOrElse(0) { ahora.get(Calendar.YEAR) }
        val mes = partes.getOrElse(1) { ahora.get(Calendar.MONTH) + 1 } - 1
        val dia = partes.getOrElse(2) { ahora.get(Calendar.DAY_OF_MONTH) }

        DatePickerDialog(requireContext(), { _, y, m, d -> alElegir(formatoFecha(y, m + 1, d)) }, anio, mes, dia).show()
    }

    private fun hoy(): String {
        val c = Calendar.getInstance()
        return formatoFecha(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    private fun formatoFecha(anio: Int, mes: Int, dia: Int): String =
        String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", anio, mes, dia)
}
