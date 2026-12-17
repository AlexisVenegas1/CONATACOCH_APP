package com.example.conatacochapp.ui.comun

import java.text.Normalizer

/**
 * Las 52 comunas de la Región Metropolitana (piloto de CONATACOCH en Maipú). Los formularios de la central las
 * ofrecen en una lista, así no se escribe "Maipu", "MAIPÚ" o "Maipú " como tres comunas distintas.
 */
object Comunas {
    val REGION_METROPOLITANA: List<String> = listOf(
        "Alhué", "Buin", "Calera de Tango", "Cerrillos", "Cerro Navia", "Colina", "Conchalí", "Curacaví",
        "El Bosque", "El Monte", "Estación Central", "Huechuraba", "Independencia", "Isla de Maipo", "La Cisterna",
        "La Florida", "La Granja", "La Pintana", "La Reina", "Lampa", "Las Condes", "Lo Barnechea", "Lo Espejo",
        "Lo Prado", "Macul", "Maipú", "María Pinto", "Melipilla", "Ñuñoa", "Padre Hurtado", "Paine",
        "Pedro Aguirre Cerda", "Peñaflor", "Peñalolén", "Pirque", "Providencia", "Pudahuel", "Puente Alto",
        "Quilicura", "Quinta Normal", "Recoleta", "Renca", "San Bernardo", "San Joaquín", "San José de Maipo",
        "San Miguel", "San Pedro", "San Ramón", "Santiago", "Talagante", "Tiltil", "Vitacura"
    )

    /** Sin tildes, sin mayúsculas y sin espacios de más: "  maipu " y "Maipú" son la misma comuna. */
    fun clave(texto: String): String =
        Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replace("\\p{M}+".toRegex(), "")
            .lowercase().replace("\\s+".toRegex(), " ")

    /** El nombre oficial de la comuna escrita, o null si no está en la lista. */
    fun oficial(texto: String?): String? {
        if (texto.isNullOrBlank()) return null
        val buscada = clave(texto)
        return REGION_METROPOLITANA.firstOrNull { clave(it) == buscada }
    }
}
