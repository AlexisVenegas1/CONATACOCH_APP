package com.example.conatacochapp

import com.example.conatacochapp.data.network.BasesDatosDto
import com.example.conatacochapp.data.network.DocumentoFechaDto
import com.example.conatacochapp.data.network.MongoEstadoDto
import com.example.conatacochapp.data.network.PostgresEstadoDto
import com.example.conatacochapp.data.network.DocumentosAutoDto
import com.example.conatacochapp.ui.admin.AdminFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

/** Pruebas de las validaciones del panel de administrador (no necesitan emulador). */
class AdminFormatTest {

    @Test
    fun normalizarRut_quitaPuntosYEspacios() {
        assertEquals("12345678-5", AdminFormat.normalizarRut("12.345.678-5"))
        assertEquals("12345678-5", AdminFormat.normalizarRut(" 123456785 "))
        assertEquals("7654321-K", AdminFormat.normalizarRut("7.654.321-k"))
    }

    @Test
    fun rutValido_aceptaRutCorrectos() {
        assertTrue(AdminFormat.rutValido("12.345.678-5"))
        assertTrue(AdminFormat.rutValido("11111111-1"))
        assertTrue(AdminFormat.rutValido("15678901-1"))
    }

    @Test
    fun rutValido_rechazaDigitoVerificadorIncorrecto() {
        assertFalse(AdminFormat.rutValido("12345678-9"))
        assertFalse(AdminFormat.rutValido("11111111-2"))
    }

    @Test
    fun rutValido_rechazaFormatosInvalidos() {
        assertFalse(AdminFormat.rutValido(""))
        assertFalse(AdminFormat.rutValido("123"))
        assertFalse(AdminFormat.rutValido("abcdefgh-1"))
    }

    @Test
    fun iniciales_usaNombreYApellido() {
        assertEquals("JP", AdminFormat.iniciales("Juan Pérez"))
        assertEquals("MA", AdminFormat.iniciales("María"))
        assertEquals("?", AdminFormat.iniciales("   "))
    }

    @Test
    fun fechaCorta_convierteLaHoraUtcALaHoraLocal() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Etc/GMT+3")) // UTC-3, sin horario de verano
            assertEquals("2026-10-19 11:30", AdminFormat.fechaCorta("2026-10-19T14:30:00.000Z"))
        } finally {
            TimeZone.setDefault(original)
        }
        assertEquals("-", AdminFormat.fechaCorta(null))
        assertEquals("texto raro", AdminFormat.fechaCorta("texto raro"))
    }

    @Test
    fun campoCsv_escapaSeparadoresYComillas() {
        assertEquals("Maipú", AdminFormat.campoCsv("Maipú"))
        assertEquals("\"a;b\"", AdminFormat.campoCsv("a;b"))
        assertEquals("\"dijo \"\"hola\"\"\"", AdminFormat.campoCsv("dijo \"hola\""))
        assertEquals("", AdminFormat.campoCsv(null))
    }
    @Test
    fun normalizarTelefono_aceptaFormatosChilenos() {
        assertEquals("+56912345678", AdminFormat.normalizarTelefono("+56 9 1234 5678", movil = true))
        assertEquals("+56912345678", AdminFormat.normalizarTelefono("912345678", movil = true))
        assertEquals("+56221234567", AdminFormat.normalizarTelefono("(2) 2123-4567"))
        assertNull(AdminFormat.normalizarTelefono("221234567", movil = true))  // fijo donde se pide celular
        assertNull(AdminFormat.normalizarTelefono("12345"))
        assertEquals("+56 9 1234 5678", AdminFormat.telefonoLegible("+56912345678"))
    }

    @Test
    fun patente_validaYMuestraComoEnLaPlaca() {
        // BXPS99: auto de la línea 6001 en el registro del Ministerio (julio 2026)
        assertEquals("BXPS99", AdminFormat.normalizarPatente("bxps-99"))
        assertEquals("AB1234", AdminFormat.normalizarPatente("AB 1234"))
        assertNull(AdminFormat.normalizarPatente("ABC123"))
        assertNull(AdminFormat.normalizarPatente("BXPS9"))
        assertEquals("BXPS·99", AdminFormat.patenteLegible("BXPS99"))
        assertEquals("AB·1234", AdminFormat.patenteLegible("AB1234"))
    }

    @Test
    fun fechas_formatoChilenoYSumaDeAnios() {
        assertEquals("15-03-2026", AdminFormat.fechaChilena("2026-03-15"))
        assertEquals("2032-05-10", AdminFormat.sumarAnios("2022-05-10", 10))
        assertEquals("2025-02-28", AdminFormat.sumarAnios("2024-02-29", 1))
    }

    @Test
    fun estadoDocumentos_priorizaLoVencido() {
        val vencido = DocumentoFechaDto("SOAP", "2026-03-31")
        assertEquals("Vencido", AdminFormat.estadoDocumentos(DocumentosAutoDto(vencidos = listOf(vencido), faltantes = listOf("revisión técnica"))))
        assertEquals("Sin documentos", AdminFormat.estadoDocumentos(DocumentosAutoDto(faltantes = listOf("SOAP"))))
        assertEquals("Por vencer", AdminFormat.estadoDocumentos(DocumentosAutoDto(por_vencer = listOf(vencido))))
        assertEquals("Al día", AdminFormat.estadoDocumentos(DocumentosAutoDto()))
        assertEquals(
            "SOAP venció el 31-03-2026 · Falta: revisión técnica",
            AdminFormat.detalleDocumentos(DocumentosAutoDto(vencidos = listOf(vencido), faltantes = listOf("revisión técnica")))
        )
    }
    @Test
    fun textoBasesDeDatos_muestraLasDosBases() {
        val pg = PostgresEstadoDto(true, mapOf("rutas" to 397, "conductores" to 2, "vehiculos" to 13051, "reservas" to 0))
        val sinMongo = AdminFormat.textoBasesDeDatos(BasesDatosDto(pg, MongoEstadoDto(configurado = false)))
        assertTrue(sinMongo.startsWith("PostgreSQL (relacional): conectada · 397 rutas"))
        assertTrue(sinMongo.endsWith("sin configurar en el servidor (falta MONGODB_URI)"))
        val caido = AdminFormat.textoBasesDeDatos(BasesDatosDto(pg, MongoEstadoDto(configurado = true, conectado = false)))
        assertTrue(caido.endsWith("sin conexión; el servidor sigue con PostgreSQL"))
        val conectado = AdminFormat.textoBasesDeDatos(
            BasesDatosDto(pg, MongoEstadoDto(true, true, colecciones = mapOf("flota_tiempo_real" to 1, "historial_gps" to 240, "rutas_geo" to 2)))
        )
        assertTrue(conectado.endsWith("1 colectivos en vivo, 240 posiciones en el historial, 2 rutas en GeoJSON"))
    }
    @Test
    fun nombreMetodoPago_antiguosSonRutPay() {
        assertEquals("Efectivo", AdminFormat.nombreMetodoPago("efectivo"))
        assertEquals("RutPay", AdminFormat.nombreMetodoPago("rutpay"))
        assertEquals("RutPay", AdminFormat.nombreMetodoPago(null))
    }
}
