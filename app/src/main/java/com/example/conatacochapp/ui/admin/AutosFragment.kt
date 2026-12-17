package com.example.conatacochapp.ui.admin

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.VehiculoDto
import com.example.conatacochapp.data.network.safeApiCall
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * CRUD de automóviles: los autos de colectivo inscritos en el registro del Ministerio (cargados del Excel
 * de julio 2026) más los que agrega la central, con su permiso de circulación, revisión técnica y SOAP.
 */
class AutosFragment : Fragment(R.layout.fragment_admin_autos) {

    private lateinit var adaptador: AutoAdapter
    private lateinit var etBuscar: TextInputEditText
    private lateinit var etLinea: TextInputEditText
    private lateinit var grupoFiltro: ChipGroup
    private lateinit var progreso: ProgressBar
    private lateinit var tvVacio: TextView
    private lateinit var tvTotal: TextView
    private var jobBusqueda: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etBuscar = view.findViewById(R.id.etBuscarAuto)
        etLinea = view.findViewById(R.id.etLineaAuto)
        grupoFiltro = view.findViewById(R.id.grupoFiltroAutos)
        progreso = view.findViewById(R.id.progressAutos)
        tvVacio = view.findViewById(R.id.tvAutosVacio)
        tvTotal = view.findViewById(R.id.tvAutosTotal)

        adaptador = AutoAdapter(
            onEditar = { FormularioAuto(this, it) { recargar() }.mostrar() },
            onEliminar = { confirmarEliminacion(it) }
        )
        val lista = view.findViewById<RecyclerView>(R.id.rvAutos)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adaptador

        view.findViewById<View>(R.id.btnNuevoAuto).setOnClickListener {
            FormularioAuto(this, null, etLinea.text?.toString()?.trim()?.ifEmpty { null }) { recargar() }.mostrar()
        }

        val alEscribir = {
            jobBusqueda?.cancel()
            jobBusqueda = viewLifecycleOwner.lifecycleScope.launch {
                delay(400)
                cargar()
            }
        }
        etBuscar.doAfterTextChanged { alEscribir() }
        etLinea.doAfterTextChanged { alEscribir() }
        grupoFiltro.setOnCheckedStateChangeListener { _, _ -> recargar() }

        recargar()
    }

    private fun filtroDocumentos(): String? = when (grupoFiltro.checkedChipId) {
        R.id.chipAutosVencidos -> "vencidos"
        R.id.chipAutosIncompletos -> "incompletos"
        else -> null
    }

    private suspend fun cargar() {
        val texto = etBuscar.text?.toString()?.trim().orEmpty()
        val linea = etLinea.text?.toString()?.trim().orEmpty()
        progreso.visibility = View.VISIBLE
        tvVacio.visibility = View.GONE

        val resultado = safeApiCall {
            RetrofitClient.adminApi.getVehicles(texto.ifEmpty { null }, linea.ifEmpty { null }, filtroDocumentos())
        }
        when (resultado) {
            is ApiResult.Success -> {
                val autos = resultado.data.orEmpty()
                adaptador.submitList(autos)
                tvTotal.text = when {
                    autos.size >= LIMITE -> "Primeros $LIMITE autos. Busca por patente o escribe la línea para ver los demás."
                    autos.size == 1 -> "1 auto"
                    else -> "${autos.size} autos"
                }
                tvVacio.text = "No hay autos para mostrar."
                tvVacio.visibility = if (autos.isEmpty()) View.VISIBLE else View.GONE
            }
            is ApiResult.Failure -> {
                adaptador.submitList(emptyList())
                tvTotal.text = ""
                tvVacio.text = resultado.message
                tvVacio.visibility = View.VISIBLE
                if (resultado.code == 401) manejarError(resultado)
            }
        }
        progreso.visibility = View.GONE
    }

    private fun recargar() {
        viewLifecycleOwner.lifecycleScope.launch { cargar() }
    }

    private fun confirmarEliminacion(auto: VehiculoDto) {
        val patente = AdminFormat.patenteLegible(auto.patente)
        AlertDialog.Builder(requireContext())
            .setTitle("Eliminar auto $patente")
            .setMessage(
                "Si el auto ya hizo viajes, queda dado de baja para conservar el historial; si no, se elimina. " +
                    "¿Continuar?"
            )
            .setPositiveButton("Eliminar") { _, _ -> eliminar(auto.id_vehiculo) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun eliminar(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.deleteVehicle(id) }) {
                is ApiResult.Success -> {
                    val r = resultado.data
                    toastLargo(r?.message ?: if (r?.dado_de_baja == true) "Auto dado de baja" else "Auto eliminado")
                    cargar()
                }
                is ApiResult.Failure -> manejarError(resultado)  // 409 si está en un turno abierto
            }
        }
    }

    private companion object {
        const val LIMITE = 300
    }
}
