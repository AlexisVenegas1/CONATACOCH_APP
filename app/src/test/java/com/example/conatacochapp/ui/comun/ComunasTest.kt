package com.example.conatacochapp.ui.comun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComunasTest {
    @Test
    fun laRegionMetropolitanaTiene52ComunasSinRepetir() {
        assertEquals(52, Comunas.REGION_METROPOLITANA.size)
        assertEquals(52, Comunas.REGION_METROPOLITANA.map { Comunas.clave(it) }.toSet().size)
    }

    @Test
    fun reconoceLaComunaEscritaDeOtraForma() {
        assertEquals("Maipú", Comunas.oficial("  maipu "))
        assertEquals("Ñuñoa", Comunas.oficial("ÑUÑOA"))
        assertEquals("Estación Central", Comunas.oficial("estacion   central"))
        assertEquals("San José de Maipo", Comunas.oficial("San Jose de Maipo"))
    }

    @Test
    fun rechazaLoQueNoEsUnaComunaDeLaRegion() {
        assertNull(Comunas.oficial(""))
        assertNull(Comunas.oficial(null))
        assertNull(Comunas.oficial("Viña del Mar"))
        assertNull(Comunas.oficial("La Granja - San Ramón"))
    }
}
