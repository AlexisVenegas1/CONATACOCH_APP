package com.example.conatacochapp.ui.mapa

import android.content.Context
import android.content.res.Resources
import com.example.conatacochapp.R
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.MapStyleOptions

/**
 * Mapa más limpio para que la ruta y los colectivos se vean primero: sin comercios ni íconos de transporte,
 * y con colores más suaves. Sigue siendo el mapa normal de Google.
 */
object MapaEstilo {

    fun aplicar(contexto: Context, mapa: GoogleMap) {
        try {
            mapa.setMapStyle(MapStyleOptions.loadRawResourceStyle(contexto, R.raw.map_style_conatacoch))
        } catch (e: Resources.NotFoundException) {
            // Si el estilo no se puede cargar, queda el mapa normal.
            e.printStackTrace()
        }
    }
}
