package com.example.conatacochapp.ui.admin

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.FleetVehicleDto
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.RouteDto
import com.example.conatacochapp.data.network.RoutePoint
import com.example.conatacochapp.data.network.RutaBusquedaDto
import com.example.conatacochapp.data.network.RutaDetalleDto
import com.example.conatacochapp.data.network.TarifaRequest
import com.example.conatacochapp.ruta.Punto
import com.example.conatacochapp.ruta.RutaLogica
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.mapa.MapaEstilo
import com.example.conatacochapp.ui.mapa.Marcadores
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * RF002 / HU-10: mapa con la ubicación de los vehículos en ruta.
 * Consulta la flota cada 5 segundos mientras la pantalla está visible
 * (el RNF001 pide una latencia de posición de 3 a 5 segundos).
 *
 * RF002: también permite revisar y corregir el recorrido de cada ruta. El servidor calcula el recorrido real
 * con las calles de OpenStreetMap; si algo quedó mal, el administrador elige la ruta, toca el mapa para agregar
 * puntos y arrastra los existentes para moverlos. Al guardar, pasajeros y conductores ven el nuevo trazado.
 */
class FlotaFragment : Fragment(R.layout.fragment_admin_flota), OnMapReadyCallback {

    private var mapa: GoogleMap? = null
    private val marcadores = mutableMapOf<Int, Marker>()
    private var flotaActual: List<FleetVehicleDto> = emptyList()
    private var encuadreRealizado = false

    private var tvResumen: TextView? = null
    private var tvActualizado: TextView? = null

    // Recorrido de la ruta elegida
    private var rutaElegida: RutaDetalleDto? = null
    private var nombreTrazado = ""
    private var trazadoGuardado: List<LatLng> = emptyList()
    private var regresoGuardado: List<LatLng> = emptyList()
    private var polilineaGuardada: Polyline? = null
    private var polilineaRegreso: Polyline? = null
    private var editando = false
    private val puntosEdicion = mutableListOf<LatLng>()
    private var polilineaEdicion: Polyline? = null
    private var polilineaRecorrido: Polyline? = null
    private val marcadoresPunto = mutableListOf<Marker>()

    private var tvTrazadoEstado: TextView? = null
    private var btnEditar: MaterialButton? = null
    private var panelEdicion: View? = null
    private var btnGuardar: MaterialButton? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvResumen = view.findViewById(R.id.tvFlotaResumen)
        tvActualizado = view.findViewById(R.id.tvFlotaActualizado)
        tvTrazadoEstado = view.findViewById(R.id.tvTrazadoEstado)
        btnEditar = view.findViewById(R.id.btnEditarTrazado)
        panelEdicion = view.findViewById(R.id.panelEdicionTrazado)
        btnGuardar = view.findViewById(R.id.btnGuardarTrazado)

        btnEditar?.setOnClickListener { iniciarEdicion() }
        view.findViewById<View>(R.id.btnElegirRuta).setOnClickListener { elegirRuta() }
        view.findViewById<View>(R.id.btnOpcionesRuta).setOnClickListener { opcionesDeRuta() }
        view.findViewById<View>(R.id.btnDeshacerPunto).setOnClickListener { deshacerPunto() }
        view.findViewById<View>(R.id.btnLimpiarTrazado).setOnClickListener {
            puntosEdicion.clear()
            redibujarEdicion()
        }
        view.findViewById<View>(R.id.btnCancelarTrazado).setOnClickListener { terminarEdicion() }
        btnGuardar?.setOnClickListener { guardarTrazado() }

        (childFragmentManager.findFragmentById(R.id.mapFlota) as? SupportMapFragment)?.getMapAsync(this)

        // La consulta periódica solo corre mientras la pantalla está visible.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    actualizarFlota()
                    delay(INTERVALO_MS)
                }
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        mapa = map
        MapaEstilo.aplicar(requireContext(), map)

        dibujarTrazadoGuardado()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(trazadoGuardado.firstOrNull() ?: SANTIAGO, if (trazadoGuardado.isEmpty()) 11f else 13f))

        // Toque en el mapa: agrega un punto al trazado cuando se está editando
        map.setOnMapClickListener { posicion ->
            if (editando) {
                puntosEdicion.add(posicion)
                redibujarEdicion()
            }
        }

        // Tocar el globo de un colectivo muestra su recorrido de las últimas horas (historial GPS en MongoDB).
        map.setOnInfoWindowClickListener { marcador ->
            val id = marcadores.entries.firstOrNull { it.value == marcador }?.key ?: return@setOnInfoWindowClickListener
            mostrarRecorrido(id, marcador.title.orEmpty())
        }

        // Arrastrar un punto lo mueve
        map.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
            override fun onMarkerDragStart(marcador: Marker) {}

            override fun onMarkerDrag(marcador: Marker) {
                moverPunto(marcador)
            }

            override fun onMarkerDragEnd(marcador: Marker) {
                moverPunto(marcador)
            }
        })

        actualizarTextoTrazado()

        // Si la flota llegó antes que el mapa, se dibuja ahora.
        dibujar(flotaActual)
    }

    // ---------- Trazado ----------

    private fun dibujarTrazadoGuardado() {
        val map = mapa ?: return
        polilineaGuardada?.remove()
        polilineaRegreso?.remove()
        polilineaGuardada = null
        polilineaRegreso = null
        if (regresoGuardado.size >= 2) {
            polilineaRegreso = map.addPolyline(
                PolylineOptions().addAll(regresoGuardado).color(ContextCompat.getColor(requireContext(), R.color.conatacoch_negro))
                    .width(6f).pattern(listOf(Dash(20f), Gap(12f)))
            )
        }
        if (trazadoGuardado.size >= 2) {
            polilineaGuardada = map.addPolyline(
                PolylineOptions()
                    .addAll(trazadoGuardado)
                    .color(ContextCompat.getColor(requireContext(), R.color.conatacoch_verde_oscuro))
                    .width(9f)
            )
        }
    }

    private fun actualizarTextoTrazado() {
        val ruta = rutaElegida
        tvTrazadoEstado?.text = when {
            editando -> "Toca el mapa para agregar puntos y arrastra un punto para moverlo (${puntosEdicion.size} puntos)"
            ruta == null -> "Elige una ruta para ver su recorrido real, corregirlo o cambiar su tarifa"
            else -> "${RutaLogica.etiquetaCorta(ruta.nro_linea, ruta.folio)} · $nombreTrazado\n" +
                RutaLogica.textoTrazado(ruta.trazado_estado, ruta.trazado_fuente) +
                (ruta.tarifa?.let { " · tarifa " + com.example.conatacochapp.ui.comun.Formato.pesos(it) } ?: "")
        }
    }

    // ---------- Elegir ruta y opciones ----------

    private fun elegirRuta() {
        val campo = EditText(requireContext()).apply {
            hint = "Número de línea, folio, calle o comuna"
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Buscar ruta")
            .setView(campo)
            .setPositiveButton("Buscar") { _, _ -> buscarRutas(campo.text?.toString()?.trim().orEmpty()) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun buscarRutas(texto: String) {
        if (texto.length < 2) {
            toast("Escribe al menos 2 letras.")
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.apiService.searchRoutes(texto, 20) }) {
                is ApiResult.Success -> {
                    val rutas = r.data.orEmpty()
                    if (rutas.isEmpty()) {
                        toast("No hay rutas para «$texto».")
                        return@launch
                    }
                    val nombres = rutas.map { x: RutaBusquedaDto ->
                        "${RutaLogica.etiquetaCorta(x.nro_linea, x.folio)} · ${RutaLogica.nombreDeRuta(x.nombre, x.folio)}" +
                            if (x.tiene_trazado) "" else " (sin recorrido)"
                    }.toTypedArray()
                    AlertDialog.Builder(requireContext())
                        .setTitle("Elige la ruta")
                        .setItems(nombres) { _, i -> cargarRuta(rutas[i].folio) }
                        .show()
                }
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun cargarRuta(folio: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.apiService.getRouteDetail(folio) }) {
                is ApiResult.Success -> {
                    val ruta = r.data ?: return@launch
                    if (editando) terminarEdicion()
                    rutaElegida = ruta
                    nombreTrazado = RutaLogica.nombreDeRuta(ruta.nombre, ruta.folio)
                    trazadoGuardado = ruta.puntos.orEmpty().map { LatLng(it.lat, it.lng) }
                    regresoGuardado = ruta.puntos_regreso.orEmpty().map { LatLng(it.lat, it.lng) }
                    dibujarTrazadoGuardado()
                    actualizarTextoTrazado()
                    encuadrarRuta()
                    if (trazadoGuardado.isEmpty()) {
                        toastLargo(RutaLogica.textoTrazado(ruta.trazado_estado, ruta.trazado_fuente))
                    }
                }
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun encuadrarRuta() {
        val map = mapa ?: return
        val todos = trazadoGuardado + regresoGuardado
        if (todos.size < 2) return
        val limites = LatLngBounds.Builder()
        todos.forEach { limites.include(it) }
        try {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(limites.build(), 100))
        } catch (e: IllegalStateException) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(todos.first(), 13f))
        }
    }

    private fun opcionesDeRuta() {
        val ruta = rutaElegida
        val opciones = mutableListOf<Pair<String, () -> Unit>>()
        if (ruta != null) {
            opciones.add("Recalcular el recorrido real (OpenStreetMap)" to { recalcular(ruta.folio) })
            if (ruta.trazado_fuente == "admin") {
                opciones.add("Volver al recorrido calculado (borrar el dibujado a mano)" to { borrarDibujo(ruta.folio) })
            }
            opciones.add("Cambiar la tarifa de esta ruta" to { cambiarTarifa(ruta) })
        }
        opciones.add("Estado de los recorridos de todas las rutas" to { estadoGeneral() })
        AlertDialog.Builder(requireContext())
            .setTitle(ruta?.let { RutaLogica.etiquetaCorta(it.nro_linea, it.folio) } ?: "Rutas")
            .setItems(opciones.map { it.first }.toTypedArray()) { _, i -> opciones[i].second() }
            .show()
    }

    private fun recalcular(folio: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.regenerateRoute(folio) }) {
                is ApiResult.Success -> {
                    toastLargo(r.data?.message ?: "Calculando el recorrido real...")
                    delay(8_000L)
                    cargarRuta(folio)
                }
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun borrarDibujo(folio: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.deleteRouteTrazado(folio) }) {
                is ApiResult.Success -> {
                    toastLargo(r.data?.message ?: "Trazado eliminado")
                    delay(8_000L)
                    cargarRuta(folio)
                }
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun cambiarTarifa(ruta: RutaDetalleDto) {
        val campo = EditText(requireContext()).apply {
            hint = "Pesos por pasajero (ej. 1000)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(ruta.tarifa?.toString().orEmpty())
            setPadding(48, 32, 48, 32)
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Tarifa de ${RutaLogica.etiquetaCorta(ruta.nro_linea, ruta.folio)}")
            .setView(campo)
            .setPositiveButton("Guardar") { _, _ ->
                val valor = campo.text?.toString()?.trim()?.toIntOrNull()
                if (valor == null || valor < 100 || valor > 20000) {
                    toast("La tarifa debe estar entre 100 y 20.000 pesos.")
                    return@setPositiveButton
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    when (val r = safeApiCall { RetrofitClient.adminApi.setRouteFare(ruta.folio, TarifaRequest(valor)) }) {
                        is ApiResult.Success -> {
                            toast("Tarifa guardada")
                            cargarRuta(ruta.folio)
                        }
                        is ApiResult.Failure -> manejarError(r)
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun estadoGeneral() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.getRoutesStatus() }) {
                is ApiResult.Success -> {
                    val e = r.data ?: return@launch
                    val nombres = mapOf(
                        "listo" to "Con recorrido real", "parcial" to "Con recorrido (faltan calles)",
                        "pendiente" to "Pendientes", "sin_datos" to "Sin datos en el mapa", "error" to "Con error"
                    )
                    val texto = buildString {
                        e.por_estado.forEach { append("${nombres[it.estado] ?: it.estado}: ${it.rutas}\n") }
                        if (e.en_cola > 0) append("Calculándose ahora: ${e.en_cola}\n")
                        if (e.problemas.isNotEmpty()) {
                            append("\nRevisar:\n")
                            e.problemas.take(15).forEach {
                                append("• ${RutaLogica.etiquetaCorta(it.nro_linea, it.folio)} ${it.nombre ?: ""}: ${it.detalle ?: it.estado}\n")
                            }
                        }
                    }
                    AlertDialog.Builder(requireContext())
                        .setTitle("Recorridos de las rutas")
                        .setMessage(texto.ifBlank { "Sin datos." })
                        .setPositiveButton("Cerrar", null)
                        .show()
                }
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun iniciarEdicion() {
        if (mapa == null) {
            toast("El mapa aún no está listo.")
            return
        }
        if (rutaElegida == null) {
            toast("Primero elige la ruta que quieres corregir.")
            elegirRuta()
            return
        }
        editando = true
        puntosEdicion.clear()
        // Se edita una versión simplificada del recorrido (unas decenas de puntos fáciles de arrastrar)
        puntosEdicion.addAll(
            RutaLogica.simplificarHasta(trazadoGuardado.map { Punto(it.latitude, it.longitude) }, MAX_PUNTOS_EDICION)
                .map { LatLng(it.lat, it.lng) }
        )
        polilineaGuardada?.isVisible = false
        polilineaRegreso?.isVisible = false
        btnEditar?.visibility = View.GONE
        panelEdicion?.visibility = View.VISIBLE
        redibujarEdicion()
    }

    private fun terminarEdicion() {
        editando = false
        puntosEdicion.clear()
        polilineaEdicion?.remove()
        polilineaEdicion = null
        marcadoresPunto.forEach { it.remove() }
        marcadoresPunto.clear()
        polilineaGuardada?.isVisible = true
        polilineaRegreso?.isVisible = true
        panelEdicion?.visibility = View.GONE
        btnEditar?.visibility = View.VISIBLE
        btnGuardar?.isEnabled = true
        actualizarTextoTrazado()
    }

    private fun deshacerPunto() {
        if (puntosEdicion.isNotEmpty()) {
            puntosEdicion.removeAt(puntosEdicion.lastIndex)
            redibujarEdicion()
        }
    }

    private fun moverPunto(marcador: Marker) {
        val indice = marcador.tag as? Int ?: return
        if (indice in puntosEdicion.indices) {
            puntosEdicion[indice] = marcador.position
            polilineaEdicion?.points = puntosEdicion.toList()
        }
    }

    /** Vuelve a dibujar la línea y los puntos del trazado que se está editando. */
    private fun redibujarEdicion() {
        val map = mapa ?: return
        polilineaEdicion?.remove()
        marcadoresPunto.forEach { it.remove() }
        marcadoresPunto.clear()

        polilineaEdicion = map.addPolyline(
            PolylineOptions()
                .addAll(puntosEdicion)
                .color(Color.parseColor("#F59E0B"))
                .width(9f)
        )
        puntosEdicion.forEachIndexed { indice, punto ->
            val marcador = map.addMarker(
                MarkerOptions()
                    .position(punto)
                    .title("Punto ${indice + 1}")
                    .draggable(true)
                    .icon(Marcadores.puntoDeTrazado(requireContext()))
                    .anchor(0.5f, 0.5f)
            )
            if (marcador != null) {
                marcador.tag = indice
                marcadoresPunto.add(marcador)
            }
        }
        actualizarTextoTrazado()
    }

    private fun guardarTrazado() {
        val ruta = rutaElegida ?: return
        if (puntosEdicion.size < 2) {
            toast("El trazado necesita al menos 2 puntos.")
            return
        }

        val nuevo = puntosEdicion.toList()
        btnGuardar?.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val cuerpo = RouteDto(nombreTrazado.take(80), nuevo.map { RoutePoint(it.latitude, it.longitude) })
            when (val resultado = safeApiCall { RetrofitClient.adminApi.saveRouteTrazado(ruta.folio, cuerpo) }) {
                is ApiResult.Success -> {
                    trazadoGuardado = nuevo
                    rutaElegida = ruta.copy(trazado_fuente = "admin", trazado_estado = "listo")
                    terminarEdicion()
                    dibujarTrazadoGuardado()
                    toastLargo("Trazado guardado. Pasajeros y conductores de esta ruta lo verán al abrir su mapa.")
                }
                is ApiResult.Failure -> {
                    btnGuardar?.isEnabled = true
                    manejarError(resultado)
                }
            }
        }
    }

    // ---------- Flota ----------

    private suspend fun actualizarFlota() {
        when (val resultado = safeApiCall { RetrofitClient.adminApi.getFleet() }) {
            is ApiResult.Success -> {
                flotaActual = resultado.data.orEmpty()
                val cantidad = flotaActual.size
                tvResumen?.text = if (cantidad == 1) "1 vehículo en ruta" else "$cantidad vehículos en ruta"
                val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                tvActualizado?.text = "Actualizado a las $hora"
                dibujar(flotaActual)
            }
            is ApiResult.Failure -> {
                tvResumen?.text = "Sin datos de la flota"
                tvActualizado?.text = resultado.message
                if (resultado.code == 401) manejarError(resultado)
            }
        }
    }

    private fun dibujar(flota: List<FleetVehicleDto>) {
        val map = mapa ?: return

        // Quita los marcadores de vehículos que ya no están en ruta.
        val idsActuales = flota.map { it.id_conductor }.toSet()
        marcadores.keys.filter { it !in idsActuales }.forEach { id -> marcadores.remove(id)?.remove() }

        for (vehiculo in flota) {
            val posicion = LatLng(vehiculo.latitude, vehiculo.longitude)
            val titulo = listOfNotNull(vehiculo.nombre.ifBlank { null }, vehiculo.patente).joinToString(" · ")
            val asientos = vehiculo.asientos_disponibles?.let { "$it asientos libres" } ?: "asientos sin informar"
            val detalle = "Línea ${vehiculo.linea ?: "-"} · $asientos · toca para ver su recorrido"

            val existente = marcadores[vehiculo.id_conductor]
            if (existente == null) {
                map.addMarker(
                    MarkerOptions().position(posicion).title(titulo).snippet(detalle)
                        .icon(Marcadores.colectivo(requireContext(), vehiculo.asientos_disponibles))
                        .anchor(0.5f, 0.5f)
                )?.let { marcadores[vehiculo.id_conductor] = it }
            } else {
                existente.position = posicion
                existente.title = titulo
                existente.snippet = detalle
                existente.setIcon(Marcadores.colectivo(requireContext(), vehiculo.asientos_disponibles))
            }
        }

        // Solo la primera vez se ajusta la cámara a la flota, para no pelear con el usuario si mueve el mapa.
        if (!encuadreRealizado && flota.isNotEmpty()) {
            encuadreRealizado = true
            encuadrar(map, flota)
        }
    }

    /** Dibuja el recorrido GPS del colectivo en las últimas 8 horas (lo guarda MongoDB, una muestra cada 15 s). */
    private fun mostrarRecorrido(idConductor: Int, titulo: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.getRecorrido(idConductor, 8) }) {
                is ApiResult.Success -> {
                    val map = mapa ?: return@launch
                    val puntos = r.data?.puntos.orEmpty().map { LatLng(it.latitude, it.longitude) }
                    polilineaRecorrido?.remove()
                    polilineaRecorrido = null
                    if (puntos.size < 2) {
                        toastLargo("$titulo aún no tiene recorrido guardado en las últimas 8 horas.")
                        return@launch
                    }
                    polilineaRecorrido = map.addPolyline(
                        PolylineOptions().addAll(puntos)
                            .color(ContextCompat.getColor(requireContext(), R.color.conatacoch_panico))
                            .width(9f)
                            .jointType(JointType.ROUND)
                    )
                    val limites = LatLngBounds.Builder().apply { puntos.forEach { include(it) } }.build()
                    try {
                        map.animateCamera(CameraUpdateFactory.newLatLngBounds(limites, 120))
                    } catch (e: Exception) {
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(puntos.last(), 14f))
                    }
                    toastLargo("Recorrido de $titulo: ${puntos.size} posiciones de las últimas 8 horas (historial en MongoDB).")
                }
                is ApiResult.Failure -> if (r.code == 401) manejarError(r) else toastLargo(r.message)
            }
        }
    }

    private fun encuadrar(map: GoogleMap, flota: List<FleetVehicleDto>) {
        val primero = LatLng(flota[0].latitude, flota[0].longitude)
        if (flota.size == 1) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(primero, 15f))
            return
        }

        val limites = LatLngBounds.Builder()
        flota.forEach { limites.include(LatLng(it.latitude, it.longitude)) }
        val ancho = view?.width ?: 0
        val alto = view?.height ?: 0

        try {
            if (ancho > 0 && alto > 0) {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(limites.build(), ancho, alto, 120))
            } else {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(primero, 14f))
            }
        } catch (e: Exception) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(primero, 14f))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        marcadores.clear()
        marcadoresPunto.clear()
        puntosEdicion.clear()
        polilineaGuardada = null
        polilineaRegreso = null
        polilineaEdicion = null
        polilineaRecorrido = null
        editando = false
        mapa = null
        tvResumen = null
        tvActualizado = null
        tvTrazadoEstado = null
        btnEditar = null
        panelEdicion = null
        btnGuardar = null
    }

    companion object {
        private const val INTERVALO_MS = 5_000L
        private const val MAX_PUNTOS_EDICION = 150
        private val SANTIAGO = LatLng(-33.4489, -70.6693)
    }
}
