package com.example.conatacochapp.ui.admin

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.TransactionDto

private val comparadorTransacciones = object : DiffUtil.ItemCallback<TransactionDto>() {
    override fun areItemsTheSame(a: TransactionDto, b: TransactionDto): Boolean = a == b
    override fun areContentsTheSame(a: TransactionDto, b: TransactionDto): Boolean = a == b
}

/** Lista de transacciones del reporte de recaudación (RF004). */
class TransactionAdapter : ListAdapter<TransactionDto, TransactionAdapter.TransaccionViewHolder>(comparadorTransacciones) {

    class TransaccionViewHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        val conductor: TextView = vista.findViewById(R.id.tvTrxConductor)
        val detalle: TextView = vista.findViewById(R.id.tvTrxDetalle)
        val monto: TextView = vista.findViewById(R.id.tvTrxMonto)
        val estado: TextView = vista.findViewById(R.id.tvTrxEstado)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransaccionViewHolder {
        val vista = LayoutInflater.from(parent.context).inflate(R.layout.item_transaccion, parent, false)
        return TransaccionViewHolder(vista)
    }

    override fun onBindViewHolder(holder: TransaccionViewHolder, position: Int) {
        val trx = getItem(position)

        holder.conductor.text = trx.conductor ?: "Conductor #${trx.id_conductor ?: "-"}"
        holder.detalle.text = listOfNotNull(
            AdminFormat.fechaCorta(trx.fecha),
            "Línea ${trx.linea ?: "-"}",
            trx.metodo_pago?.let { AdminFormat.nombreMetodoPago(it) }
        ).joinToString(" · ")
        holder.monto.text = AdminFormat.pesos(trx.monto)

        val estado = (trx.estado ?: "completada").lowercase()
        holder.estado.text = estado.replaceFirstChar { it.uppercase() }
        val color = when {
            estado.contains("rechaz") || estado.contains("fall") -> "#EF4444"
            estado.contains("pend") -> "#F59E0B"
            else -> "#10B981"
        }
        holder.estado.setTextColor(Color.parseColor(color))
    }
}
