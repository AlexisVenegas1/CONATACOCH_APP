package com.example.conatacochapp.ui.ruta

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Lista que ocupa lo que necesita su contenido, pero nunca más que [maxHeightPx] (después se desplaza). */
class MaxHeightRecyclerView @JvmOverloads constructor(
    contexto: Context,
    atributos: AttributeSet? = null,
    estilo: Int = 0
) : RecyclerView(contexto, atributos, estilo) {

    var maxHeightPx: Int = Int.MAX_VALUE

    override fun onMeasure(anchoSpec: Int, altoSpec: Int) {
        val limite = View.MeasureSpec.makeMeasureSpec(maxHeightPx, View.MeasureSpec.AT_MOST)
        super.onMeasure(anchoSpec, limite)
    }
}
