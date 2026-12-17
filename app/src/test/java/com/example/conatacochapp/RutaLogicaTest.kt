package com.example.conatacochapp

import com.example.conatacochapp.data.network.ReservaDto
import com.example.conatacochapp.data.network.RutaBusquedaDto
import com.example.conatacochapp.data.network.ViajeActivoDto
import com.example.conatacochapp.ruta.Punto
import com.example.conatacochapp.ruta.RutaLogica
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del buscador de rutas, la reserva y los textos de la app (no necesitan emulador). */
class RutaLogicaTest {

    @Test
    fun busqueda_pideAlMenosDosLetras() {
        assertFalse(RutaLogica.consultaValida(" a "))
        assertTrue(RutaLogica.consultaValida("ma"))
    }

    @Test
    fun etiquetaDelColectivo_muestraElNumeroDeLinea() {
        assertEquals("COLECTIVO N° 105", RutaLogica.etiquetaColectivo("105", "20061"))
        assertEquals("SERVICIO FOLIO 20061", RutaLogica.etiquetaColectivo(null, "20061"))
        assertEquals("SERVICIO FOLIO 7", RutaLogica.etiquetaColectivo("  ", "7"))
        assertEquals("N° 105", RutaLogica.etiquetaCorta("105", "1"))
        assertEquals("Folio 12345", RutaLogica.etiquetaCorta(null, "12345"))
    }

    @Test
    fun textosDeLaRuta() {
        assertEquals("Ruta folio 9", RutaLogica.nombreDeRuta(null, "9"))
        assertEquals(
            "Maipú, Cerrillos · Agretacombo",
            RutaLogica.detalleDeResultado(RutaBusquedaDto(folio = "1", comunas = listOf("Maipú", "Cerrillos"), operador = "Agretacombo"))
        )
        assertEquals("", RutaLogica.detalleDeResultado(RutaBusquedaDto(folio = "1")))
        assertEquals("Ningún colectivo en servicio en este momento", RutaLogica.textoColectivosEnServicio(0))
        assertEquals("1 colectivo en servicio ahora", RutaLogica.textoColectivosEnServicio(1))
        assertEquals("3 colectivos en servicio ahora", RutaLogica.textoColectivosEnServicio(3))
    }

    @Test
    fun reserva_metodoDePagoYEstados() {
        assertEquals("RutPay", RutaLogica.nombreMetodoPago("rutpay"))
        assertEquals("Efectivo", RutaLogica.nombreMetodoPago("efectivo"))
        assertTrue(RutaLogica.reservaAbierta("pendiente"))
        assertTrue(RutaLogica.reservaAbierta("aceptada"))
        assertFalse(RutaLogica.reservaAbierta("vencida"))
        assertEquals(
            "Va en camino: Juan · patente ABCD·12",
            RutaLogica.textoEstadoReserva(ReservaDto(estado = "aceptada", conductor = "Juan", patente = "ABCD12"))
        )
        // con el auto del turno y el código de seguridad
        assertEquals(
            "Va en camino: Juan · Toyota YARIS XLI 1.5 · patente BXPS·99\n" +
                "Código de seguridad: 0427. Pídele al conductor que te lo diga antes de subir.",
            RutaLogica.textoEstadoReserva(
                ReservaDto(
                    estado = "aceptada", conductor = "Juan", patente = "BXPS99",
                    marca = "Toyota", modelo = "YARIS XLI 1.5", codigo_seguridad = "0427"
                )
            )
        )
        // auto aún no registrado: se identifica por el código, sin decir que falta la patente
        val sinPatente = RutaLogica.textoEstadoReserva(ReservaDto(estado = "aceptada", conductor = "Juan", codigo_seguridad = "8150"))
        assertEquals("Va en camino: Juan\nCódigo de seguridad: 8150. Pídele al conductor que te lo diga antes de subir.", sinPatente)
        assertFalse(sinPatente.contains("patente"))
        assertEquals("Tu colectivo va en camino.", RutaLogica.textoEstadoReserva(ReservaDto(estado = "aceptada")))
    }

    @Test
    fun distancia_aMetrosOKilometros() {
        assertEquals("a 350 m de ti", RutaLogica.textoDistancia(350))
        assertEquals("a 1,2 km de ti", RutaLogica.textoDistancia(1234))
        assertEquals("", RutaLogica.textoDistancia(null))
    }

    @Test
    fun busquedaPorUbicacion_diceDondeSubirseYBajarse() {
        val ruta = RutaBusquedaDto(
            folio = "230000", distancia_m = 150, calle_cercana = "AV. PAJARITOS",
            distancia_destino_m = 80, calle_destino = "CHACABUCO"
        )
        assertEquals("Pasa a 150 m por AV. PAJARITOS · te deja a 80 m del destino", RutaLogica.detalleDeResultado(ruta))
        assertEquals("Súbete en AV. PAJARITOS, a 150 m (2 min caminando)", RutaLogica.textoSubida(ruta))
        assertEquals("Bájate en CHACABUCO, a 80 m de tu destino", RutaLogica.textoBajada(ruta))
        assertEquals(null, RutaLogica.textoSubida(RutaBusquedaDto(folio = "1")))
        assertEquals(null, RutaLogica.textoBajada(RutaBusquedaDto(folio = "1", distancia_m = 10, calle_cercana = "X")))
        assertEquals("Pasa a 1,3 km", RutaLogica.detalleDeResultado(RutaBusquedaDto(folio = "1", distancia_m = 1250)))
    }

    @Test
    fun textosDelRecorridoRealYDelServidor() {
        assertEquals("Recorrido real sobre las calles del registro", RutaLogica.textoTrazado("listo", "osm"))
        assertEquals("Recorrido dibujado por la central", RutaLogica.textoTrazado("listo", "admin"))
        assertTrue(RutaLogica.trazadoEnProceso("generando"))
        assertFalse(RutaLogica.trazadoEnProceso("listo"))
        assertTrue(RutaLogica.textoTrazado(null, null).contains("reservar igual"))
        assertTrue(RutaLogica.esServidorDesactualizado(404, "Ruta no encontrada."))
        assertFalse(RutaLogica.esServidorDesactualizado(404, "No encontramos esa ruta."))
        assertEquals("En curso", RutaLogica.nombreEstadoViaje("aceptada"))
        assertEquals(6, RutaLogica.AVISOS_CENTRAL.size)
    }

    @Test
    fun distanciaEntreDosPuntos() {
        val metros = RutaLogica.distanciaMetros(Punto(-33.45, -70.66), Punto(-33.46, -70.66))
        assertTrue(metros > 1100 && metros < 1120)
    }

    @Test
    fun simplificar_conservaLaFormaConMenosPuntos() {
        // Una L: 100 puntos en línea recta hacia el sur y luego 100 hacia el este
        val sur = (0 until 100).map { Punto(-33.5 - it * 0.0001, -70.7) }
        val este = (1..100).map { Punto(-33.5 - 99 * 0.0001, -70.7 + it * 0.0001) }
        val linea = sur + este
        val simple = RutaLogica.simplificar(linea, 3.0)
        assertEquals(3, simple.size)
        assertEquals(linea.first(), simple.first())
        assertEquals(linea.last(), simple.last())
        assertTrue(RutaLogica.simplificarHasta(linea, 2).size <= 2)
    }
    @Test
    fun asientos_coloresYLleno() {
        assertEquals("#10B981", RutaLogica.colorAsientos(4))
        assertEquals("#10B981", RutaLogica.colorAsientos(3))
        assertEquals("#F59E0B", RutaLogica.colorAsientos(2))
        assertEquals("#F59E0B", RutaLogica.colorAsientos(1))
        assertEquals("#DC2626", RutaLogica.colorAsientos(0))
        assertEquals("#64748B", RutaLogica.colorAsientos(null))
        assertEquals("LLENO", RutaLogica.textoAsientos(0))
        assertEquals("3", RutaLogica.textoAsientos(3))
        assertEquals("2 personas", RutaLogica.textoPersonas(2))
    }

    @Test
    fun reserva_sinConductoresLlegadaYNoSePresento() {
        assertTrue(RutaLogica.textoEstadoReserva(ReservaDto(estado = "pendiente", sin_conductores = true)).startsWith("Ahora no hay conductores"))
        assertEquals("Esperando que un conductor la acepte...", RutaLogica.textoEstadoReserva(ReservaDto(estado = "pendiente")))
        val llego = ReservaDto(estado = "aceptada", llegada_en = "2026-11-01T12:00:00Z", calle = "AV. PAJARITOS", codigo_seguridad = "0427")
        assertEquals("¡Tu colectivo llegó a AV. PAJARITOS! Avísale al conductor si vas.\nCódigo de seguridad: 0427.", RutaLogica.textoEstadoReserva(llego))
        assertTrue(RutaLogica.textoEstadoReserva(llego.copy(respuesta = "2min")).contains("Necesito 2 minutos"))
        assertEquals("Vas a bordo. ¡Buen viaje!", RutaLogica.textoEstadoReserva(llego.copy(subio_en = "2026-11-01T12:02:00Z")))
        assertTrue(RutaLogica.textoEstadoReserva(ReservaDto(estado = "no_presento")).contains("no te presentaste"))
        assertEquals("Reserva cerrada", RutaLogica.tituloReserva("no_presento"))
        assertEquals("No se presentó", RutaLogica.nombreEstadoViaje("no_presento"))
    }

    @Test
    fun viajeDelConductor_pasos() {
        val v = ViajeActivoDto(id_reserva = 1)
        assertEquals("Ve a buscarlo y toca Llegué cuando estés ahí.", RutaLogica.pasoDelViaje(v))
        assertEquals("Le avisamos que llegaste. Esperando su respuesta...", RutaLogica.pasoDelViaje(v.copy(llegada_en = "x")))
        assertEquals("Respondió: Ya voy", RutaLogica.pasoDelViaje(v.copy(llegada_en = "x", respuesta = "voy")))
        assertEquals("A bordo. Termina el viaje al dejarlo.", RutaLogica.pasoDelViaje(v.copy(llegada_en = "x", subio_en = "y")))
        assertEquals("YA NO VA", RutaLogica.textoRespuestaConductor("no_voy"))
    }

    @Test
    fun cuentaDelPasajeroUsaLasMismasReglasQueElServidor() {
        assertNull(RutaLogica.problemaCuenta("Ana Pasajera", "ana@correo.cl", "Clave2026"))
        assertEquals("Escribe tu nombre.", RutaLogica.problemaCuenta(" A ", "ana@correo.cl", "Clave2026"))
        assertEquals("El correo no es válido.", RutaLogica.problemaCuenta("Ana", "ana@correo", "Clave2026"))
        assertEquals("El correo no es válido.", RutaLogica.problemaCuenta("Ana", "ana correo@cl.cl", "Clave2026"))
        val clave = "La contraseña debe tener al menos 8 caracteres, con letras y números."
        assertEquals(clave, RutaLogica.problemaCuenta("Ana", "ana@correo.cl", "corta1"))
        assertEquals(clave, RutaLogica.problemaCuenta("Ana", "ana@correo.cl", "sinnumeros"))
        assertEquals(clave, RutaLogica.problemaCuenta("Ana", "ana@correo.cl", "12345678"))
    }
}
