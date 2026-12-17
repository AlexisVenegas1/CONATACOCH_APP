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
import com.example.conatacochapp.data.network.VehiculoDto

private val comparadorAutos = object : DiffUtil.ItemCallback<VehiculoDto>() {
    override fun areItemsTheSame(a: VehiculoDto, b: VehiculoDto): Boolean = a.id_vehiculo == b.id_vehiculo
    override fun areContentsTheSame(a: VehiculoDto, b: VehiculoDto): Boolean = a == b
}

/** Lista de autos (CRUD de automóviles) con la patente como placa y el estado de sus documentos. */
class AutoAdapter(
    private val onEditar: (VehiculoDto) -> Unit,
    private val onEliminar: (VehiculoDto) -> Unit
) : ListAdapter<VehiculoDto, AutoAdapter.AutoViewHolder>(comparadorAutos) {

    class AutoViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val patente: TextView = vista.findViewById(R.id.tvPatente)
        val marcaModelo: TextView = vista.findViewById(R.id.tvMarcaModelo)
        val linea: TextView = vista.findViewById(R.id.tvAutoLinea)
        val documentos: TextView = vista.findViewById(R.id.tvDocumentos)
        val detalle: TextView = vista.findViewById(R.id.tvAutoDetalle)
        val btnEditar: View = vista.findViewById(R.id.btnEditarAuto)
        val btnEliminar: View = vista.findViewById(R.id.btnEliminarAuto)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AutoViewHolder {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_auto, parent, false)
        return AutoViewHolder(vista)
    }

    override fun onBindViewHolder(holder: AutoViewHolder, position: Int) {
        val auto = getItem(position)

        holder.patente.text = AdminFormat.patenteLegible(auto.patente)
        holder.marcaModelo.text = listOfNotNull(auto.marca, auto.modelo).joinToString(" ").ifBlank { "Auto" }
        holder.linea.text = when {
            auto.nro_linea != null -> listOfNotNull("Línea ${auto.nro_linea}", auto.ruta).joinToString(" · ")
            auto.folio != null -> "Folio ${auto.folio}"
            else -> "Sin línea asignada"
        }

        val estado = if (!auto.activo) "De baja" else AdminFormat.estadoDocumentos(auto.documentos)
        holder.documentos.text = estado
        val color = when (estado) {
            "Al día" -> "#10B981"
            "Por vencer" -> "#D97706"
            "Vencido" -> "#DC2626"
            else -> "#64748B"
        }
        holder.documentos.backgroundTintList = ColorStateList.valueOf(Color.parseColor(color))

        val partes = mutableListOf<String>()
        listOfNotNull(auto.anio?.toString(), auto.combustible, auto.capacidad?.let { "$it pasajeros" })
            .takeIf { it.isNotEmpty() }?.let { partes.add(it.joinToString(" · ")) }
        auto.conductor_en_turno?.let { partes.add("En turno: $it") }
            ?: auto.conductor_habitual?.let { partes.add("Conductor habitual: $it") }
        AdminFormat.detalleDocumentos(auto.documentos).takeIf { it.isNotEmpty() && auto.activo }?.let { partes.add(it) }
        if (auto.origen == "rnt") partes.add("Inscrito en el registro del Ministerio")
        holder.detalle.text = partes.joinToString("\n")

        holder.btnEditar.setOnClickListener { onEditar(auto) }
        holder.btnEliminar.setOnClickListener { onEliminar(auto) }
    }
}
