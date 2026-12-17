package com.example.conatacochapp.ui.admin

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.DriverDto

private val comparadorConductores = object : DiffUtil.ItemCallback<DriverDto>() {
    override fun areItemsTheSame(a: DriverDto, b: DriverDto): Boolean = a.id_conductor == b.id_conductor
    override fun areContentsTheSame(a: DriverDto, b: DriverDto): Boolean = a == b
}

/** Lista de conductores con acciones de editar y eliminar (RF001). */
class DriverAdapter(
    private val onEditar: (DriverDto) -> Unit,
    private val onEliminar: (DriverDto) -> Unit
) : ListAdapter<DriverDto, DriverAdapter.ConductorViewHolder>(comparadorConductores) {

    class ConductorViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val iniciales: TextView = vista.findViewById(R.id.tvIniciales)
        val nombre: TextView = vista.findViewById(R.id.tvNombre)
        val rutCorreo: TextView = vista.findViewById(R.id.tvRutCorreo)
        val estado: TextView = vista.findViewById(R.id.tvEstado)
        val detalle: TextView = vista.findViewById(R.id.tvDetalle)
        val btnEditar: View = vista.findViewById(R.id.btnEditar)
        val btnEliminar: View = vista.findViewById(R.id.btnEliminar)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConductorViewHolder {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_conductor, parent, false)
        return ConductorViewHolder(vista)
    }

    override fun onBindViewHolder(holder: ConductorViewHolder, position: Int) {
        val conductor = getItem(position)

        holder.iniciales.text = AdminFormat.iniciales(conductor.nombre)
        holder.nombre.text = conductor.nombre
        holder.rutCorreo.text = "${conductor.rut} · ${conductor.correo}"

        val estado = (conductor.estado ?: "activo").lowercase()
        holder.estado.text = estado.replaceFirstChar { it.uppercase() }
        val colorEstado = when (estado) {
            "activo" -> "#10B981"
            "suspendido" -> "#EF4444"
            else -> "#64748B"
        }
        holder.estado.backgroundTintList = ColorStateList.valueOf(Color.parseColor(colorEstado))

        val partes = mutableListOf<String>()
        conductor.linea?.takeIf { it.isNotBlank() }?.let { partes.add("Línea $it") }
        conductor.comuna?.takeIf { it.isNotBlank() }?.let { partes.add(it) }
        conductor.clase_licencia_a2_a3?.takeIf { it.isNotBlank() }?.let { partes.add("Licencia $it") }
        val dias = conductor.dias_para_vencer_licencia
        when {
            dias != null && dias < 0 -> partes.add("LICENCIA VENCIDA")
            dias != null && dias <= 30 -> partes.add("Licencia vence en $dias días")
        }
        conductor.patente?.takeIf { it.isNotBlank() }?.let { partes.add(AdminFormat.patenteLegible(it)) }
        if (conductor.en_turno == true) partes.add("En turno")
        // Cuentas creadas antes de la ficha completa: hay que completarlas (lo pide el protocolo).
        if (conductor.fecha_incorporacion.isNullOrBlank() || conductor.municipio_licencia.isNullOrBlank()) {
            partes.add("Ficha incompleta")
        }
        holder.detalle.text = if (partes.isEmpty()) "Sin datos" else partes.joinToString(" · ")

        holder.btnEditar.setOnClickListener { onEditar(conductor) }
        holder.btnEliminar.setOnClickListener { onEliminar(conductor) }
    }
}
