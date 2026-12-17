package com.example.conatacochapp.ui.ruta

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.RutaBusquedaDto
import com.example.conatacochapp.ruta.RutaLogica

private val comparadorRutas = object : DiffUtil.ItemCallback<RutaBusquedaDto>() {
    override fun areItemsTheSame(a: RutaBusquedaDto, b: RutaBusquedaDto): Boolean = a.folio == b.folio
    override fun areContentsTheSame(a: RutaBusquedaDto, b: RutaBusquedaDto): Boolean = a == b
}

/** Resultados del buscador de rutas: número de colectivo, nombre y comunas. */
class RutaAdapter(
    private val alElegir: (RutaBusquedaDto) -> Unit
) : ListAdapter<RutaBusquedaDto, RutaAdapter.RutaViewHolder>(comparadorRutas) {

    class RutaViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val linea: TextView = vista.findViewById(R.id.tvItemLinea)
        val nombre: TextView = vista.findViewById(R.id.tvItemNombre)
        val detalle: TextView = vista.findViewById(R.id.tvItemDetalle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RutaViewHolder {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_ruta_resultado, parent, false)
        return RutaViewHolder(vista)
    }

    override fun onBindViewHolder(holder: RutaViewHolder, position: Int) {
        val ruta = getItem(position)
        holder.linea.text = RutaLogica.etiquetaCorta(ruta.nro_linea, ruta.folio)
        holder.nombre.text = RutaLogica.nombreDeRuta(ruta.nombre, ruta.folio)
        val detalle = RutaLogica.detalleDeResultado(ruta)
        holder.detalle.text = detalle
        holder.detalle.visibility = if (detalle.isEmpty()) View.GONE else View.VISIBLE
        holder.itemView.setOnClickListener { alElegir(ruta) }
    }
}
