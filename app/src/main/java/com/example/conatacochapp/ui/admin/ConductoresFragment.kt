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
import com.example.conatacochapp.data.network.DriverDto
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * RF001: el administrador puede crear, ver, editar y eliminar cuentas de conductor, con la ficha completa
 * del protocolo (datos personales, incorporación y licencia) y el vínculo con el registro del Ministerio.
 */
class ConductoresFragment : Fragment(R.layout.fragment_admin_conductores) {

    private lateinit var adaptador: DriverAdapter
    private lateinit var etBuscar: TextInputEditText
    private lateinit var progreso: ProgressBar
    private lateinit var tvVacio: TextView
    private lateinit var tvTotal: TextView
    private var jobBusqueda: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        etBuscar = view.findViewById(R.id.etBuscarConductor)
        progreso = view.findViewById(R.id.progressConductores)
        tvVacio = view.findViewById(R.id.tvConductoresVacio)
        tvTotal = view.findViewById(R.id.tvConductoresTotal)

        adaptador = DriverAdapter(
            onEditar = { mostrarFormulario(it) },
            onEliminar = { confirmarEliminacion(it) }
        )
        val lista = view.findViewById<RecyclerView>(R.id.rvConductores)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adaptador

        view.findViewById<View>(R.id.btnNuevoConductor).setOnClickListener { mostrarFormulario(null) }

        // Búsqueda con pequeña espera para no consultar al servidor en cada letra.
        etBuscar.doAfterTextChanged {
            jobBusqueda?.cancel()
            jobBusqueda = viewLifecycleOwner.lifecycleScope.launch {
                delay(350)
                cargar()
            }
        }

        viewLifecycleOwner.lifecycleScope.launch { cargar() }
    }

    private suspend fun cargar() {
        val consulta = etBuscar.text?.toString()?.trim().orEmpty()
        progreso.visibility = View.VISIBLE
        tvVacio.visibility = View.GONE

        when (val resultado = safeApiCall { RetrofitClient.adminApi.getDrivers(consulta.ifEmpty { null }) }) {
            is ApiResult.Success -> {
                val conductores = resultado.data.orEmpty()
                adaptador.submitList(conductores)
                tvTotal.text = if (conductores.size == 1) "1 conductor" else "${conductores.size} conductores"
                tvVacio.text = "No hay conductores para mostrar."
                tvVacio.visibility = if (conductores.isEmpty()) View.VISIBLE else View.GONE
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

    /** Ficha para crear (existente = null) o editar un conductor. */
    private fun mostrarFormulario(existente: DriverDto?) {
        FormularioConductor(this, existente) { recargar() }.mostrar()
    }

    private fun confirmarEliminacion(conductor: DriverDto) {
        val id = conductor.id_conductor ?: return
        AlertDialog.Builder(requireContext())
            .setTitle("Eliminar conductor")
            .setMessage("¿Eliminar a ${conductor.nombre}? Esta acción no se puede deshacer.")
            .setPositiveButton("Eliminar") { _, _ -> eliminar(id) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun eliminar(id: Int) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.deleteDriver(id) }) {
                is ApiResult.Success -> {
                    toast("Conductor eliminado")
                    cargar()
                }
                is ApiResult.Failure -> manejarError(resultado)
            }
        }
    }
}
