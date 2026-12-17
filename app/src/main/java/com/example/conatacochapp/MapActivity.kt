package com.example.conatacochapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.widget.doAfterTextChanged
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.conatacochapp.data.local.Preferencias
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.AvisoPasajeroDto
import com.example.conatacochapp.data.network.CalleDto
import com.example.conatacochapp.data.network.CrearCuentaRequest
import com.example.conatacochapp.data.network.CuentaPasajeroDto
import com.example.conatacochapp.data.network.LoginRequest
import com.example.conatacochapp.data.network.PassengerSession
import com.example.conatacochapp.data.network.RecorridoDto
import com.example.conatacochapp.data.network.ReservaDto
import com.example.conatacochapp.data.network.ReservaRequest
import com.example.conatacochapp.data.network.RespuestaLlegadaRequest
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.RutaBusquedaDto
import com.example.conatacochapp.data.network.RutaDetalleDto
import com.example.conatacochapp.data.network.ServerConfig
import com.example.conatacochapp.data.network.SoporteRequest
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ruta.RutaLogica
import com.example.conatacochapp.ui.comun.Formato
import com.example.conatacochapp.ui.comun.Hoja
import com.example.conatacochapp.ui.mapa.MapaEstilo
import com.example.conatacochapp.ui.mapa.Marcadores
import com.example.conatacochapp.ui.ruta.MaxHeightRecyclerView
import com.example.conatacochapp.ui.ruta.RutaAdapter
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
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
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.ChipGroup
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

/**
 * Pantalla del pasajero.
 *
 * Flujo: el pasajero escribe su ruta (línea, calle, comuna o el lugar a donde va) y toca la lupa -> el buscador
 * consulta la base de datos y, si escribió un lugar, busca las rutas que lo llevan desde donde está (con la
 * latitud y longitud reales de los recorridos) -> al elegir una ruta se muestra QUÉ COLECTIVO debe tomar y recién
 * ahí se dibuja el recorrido real en el mapa -> puede reservar eligiendo cómo paga (RutPay o efectivo).
 * Antes de elegir una ruta el mapa se ve normal, centrado en la ubicación real del teléfono.
 */
class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private enum class Panel { BUSQUEDA, RUTA, RESERVA }

    // ---------- Mapa ----------
    private var googleMap: GoogleMap? = null
    private val lineasRuta = mutableListOf<Polyline>()
    private val marcadoresRuta = mutableListOf<Marker>()
    private val marcadoresColectivos = mutableListOf<Marker>()
    private var marcadorCalle: Marker? = null

    // ---------- Ubicación real del teléfono ----------
    private val clienteUbicacion by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var ubicacionActual: LatLng? = null
    private var escuchandoUbicacion = false
    private var permisoSolicitado = false

    private val callbackUbicacion = object : LocationCallback() {
        override fun onLocationResult(resultado: LocationResult) {
            val ubicacion = resultado.lastLocation ?: return
            alRecibirUbicacion(ubicacion.latitude, ubicacion.longitude)
        }
    }

    private val solicitarPermisoUbicacion = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        if (permisos.values.any { it }) {
            iniciarUbicacion()
        } else {
            tvUbicacionRecogida.text = "Sin permiso de ubicación (toca para activar)"
            mostrarToast("Sin permiso de ubicación no podemos mostrarte dónde estás.")
        }
    }

    // ---------- Búsqueda y ruta elegida ----------
    private lateinit var prefs: Preferencias
    private lateinit var adaptador: RutaAdapter
    private var jobBusqueda: Job? = null
    private var jobTrazado: Job? = null
    private var jobColectivos: Job? = null
    private var ignorarCambioDeTexto = false
    private var rutaElegida: RutaBusquedaDto? = null
    private var detalleRuta: RutaDetalleDto? = null

    // ---------- Reserva ----------
    private var reserva: ReservaDto? = null
    /** De incógnito (null o registrado = false) o con cuenta: se muestra en la tarjeta del menú. */
    private var cuenta: CuentaPasajeroDto? = null
    private var jobReserva: Job? = null
    // "Tu colectivo llegó" y el comprobante: se muestran una sola vez por reserva
    private var llegadasMostradas = mutableSetOf<Int>()
    private val comprobantesMostrados = mutableSetOf<Int>()
    private var dialogoLlegada: android.app.Dialog? = null
    private var panelActual = Panel.BUSQUEDA

    // ---------- Vistas ----------
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var cardPanel: MaterialCardView
    private lateinit var tvTituloPanel: TextView
    private lateinit var tvMarcaSuperior: TextView
    private lateinit var tvUbicacionRecogida: TextView
    private lateinit var panelBusqueda: LinearLayout
    private lateinit var etBuscarRuta: EditText
    private lateinit var btnLimpiarBusqueda: ImageView
    private lateinit var tvEstadoBusqueda: TextView
    private lateinit var rvResultados: MaxHeightRecyclerView
    private lateinit var panelRuta: LinearLayout
    private lateinit var tvBadgeColectivo: TextView
    private lateinit var tvRutaNombre: TextView
    private lateinit var tvRutaDetalle: TextView
    private lateinit var tvRutaSubida: TextView
    private lateinit var tvRutaBajada: TextView
    private lateinit var tvRutaTarifa: TextView
    private lateinit var tvRutaColectivos: TextView
    private lateinit var tvRutaEstado: TextView
    private lateinit var btnReservar: MaterialButton
    private lateinit var panelReserva: LinearLayout
    private lateinit var tvReservaBadge: TextView
    private lateinit var tvReservaTitulo: TextView
    private lateinit var tvReservaDetalle: TextView
    private lateinit var tvReservaEstado: TextView
    private lateinit var btnReservaPrimario: MaterialButton
    private lateinit var btnReservaSecundario: MaterialButton
    private lateinit var vPuntoAvisos: View
    private lateinit var tvPerfilDetalle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        prefs = Preferencias(this)
        PassengerSession.cargar(this)
        inicializarComponentesUI()

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // Botón "atrás": primero cierra el menú, luego vuelve del detalle de la ruta al buscador
        onBackPressedDispatcher.addCallback(this) {
            when {
                drawerLayout.isDrawerOpen(GravityCompat.START) -> drawerLayout.closeDrawer(GravityCompat.START)
                panelActual == Panel.RUTA -> volverABuscar()
                else -> {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        }

        // Sesión de pasajero anónimo (se necesita para reservar y para "Mis viajes") y versión del servidor
        lifecycleScope.launch {
            if (!asegurarSesion()) {
                mostrarToast("Sin conexión con el servidor (${ServerConfig.DIRECCION}).", largo = true)
            } else {
                revisarVersionDelServidor()
                revisarAvisosNuevos()
                actualizarCuenta()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (tienePermisoUbicacion()) {
            iniciarUbicacion()
        } else if (!permisoSolicitado) {
            permisoSolicitado = true
            solicitarPermisoUbicacion.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        } else {
            tvUbicacionRecogida.text = "Sin permiso de ubicación (toca para activar)"
        }
    }

    override fun onStop() {
        super.onStop()
        detenerUbicacion()
    }

    override fun onDestroy() {
        super.onDestroy()
        dialogoLlegada?.dismiss()
        detenerUbicacion()
    }

    // =====================================================================================
    // Vistas
    // =====================================================================================

    private fun inicializarComponentesUI() {
        drawerLayout = findViewById(R.id.drawerLayout)
        cardPanel = findViewById(R.id.cardBusquedaDestino)
        tvTituloPanel = findViewById(R.id.tvTituloPanel)
        tvMarcaSuperior = findViewById(R.id.tvMarcaSuperior)
        tvUbicacionRecogida = findViewById(R.id.tvUbicacionRecogida)

        panelBusqueda = findViewById(R.id.panelBusqueda)
        etBuscarRuta = findViewById(R.id.etBuscarRuta)
        btnLimpiarBusqueda = findViewById(R.id.btnLimpiarBusqueda)
        tvEstadoBusqueda = findViewById(R.id.tvEstadoBusqueda)
        rvResultados = findViewById(R.id.rvResultados)

        panelRuta = findViewById(R.id.panelRuta)
        tvBadgeColectivo = findViewById(R.id.tvBadgeColectivo)
        tvRutaNombre = findViewById(R.id.tvRutaNombre)
        tvRutaDetalle = findViewById(R.id.tvRutaDetalle)
        tvRutaSubida = findViewById(R.id.tvRutaSubida)
        tvRutaBajada = findViewById(R.id.tvRutaBajada)
        tvRutaTarifa = findViewById(R.id.tvRutaTarifa)
        tvRutaColectivos = findViewById(R.id.tvRutaColectivos)
        tvRutaEstado = findViewById(R.id.tvRutaEstado)
        btnReservar = findViewById(R.id.btnReservar)

        panelReserva = findViewById(R.id.panelReserva)
        tvReservaBadge = findViewById(R.id.tvReservaBadge)
        tvReservaTitulo = findViewById(R.id.tvReservaTitulo)
        tvReservaDetalle = findViewById(R.id.tvReservaDetalle)
        tvReservaEstado = findViewById(R.id.tvReservaEstado)
        btnReservaPrimario = findViewById(R.id.btnReservaPrimario)
        btnReservaSecundario = findViewById(R.id.btnReservaSecundario)
        vPuntoAvisos = findViewById(R.id.vPuntoAvisos)
        tvPerfilDetalle = findViewById(R.id.tvPerfilDetalle)

        // Lista de resultados del buscador
        adaptador = RutaAdapter { ruta -> seleccionarRuta(ruta) }
        rvResultados.layoutManager = LinearLayoutManager(this)
        rvResultados.adapter = adaptador
        rvResultados.maxHeightPx = dp(240)

        // El mapa deja libre la zona que tapa la tarjeta inferior (así la ruta y el punto azul no quedan debajo)
        cardPanel.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top != oldBottom - oldTop) ajustarEspacioDelMapa()
        }

        // Buscador: mientras se escribe consulta la base (sugerencias); la lupa o "buscar" del teclado hacen la
        // búsqueda completa, que además entiende lugares ("Plaza de Maipú") y usa la ubicación del teléfono.
        etBuscarRuta.doAfterTextChanged { texto -> alCambiarTextoDeBusqueda(texto?.toString().orEmpty()) }
        etBuscarRuta.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_SEARCH || accion == EditorInfo.IME_ACTION_DONE) {
                buscarAhora()
                true
            } else {
                false
            }
        }
        findViewById<View>(R.id.btnBuscarLupa).setOnClickListener { buscarAhora() }
        btnLimpiarBusqueda.setOnClickListener { etBuscarRuta.setText("") }

        // Ruta elegida
        findViewById<View>(R.id.btnCambiarRuta).setOnClickListener { volverABuscar() }
        findViewById<View>(R.id.btnVerCalles).setOnClickListener { mostrarCallesDelRecorrido() }
        btnReservar.setOnClickListener { elegirMetodoDePago() }

        // Reserva
        btnReservaPrimario.setOnClickListener { alPulsarBotonPrimarioDeReserva() }
        btnReservaSecundario.setOnClickListener { cancelarReserva() }

        // Recogida: si falta el permiso de ubicación, lleva a pedirlo; si no, muestra rutas cercanas
        findViewById<View>(R.id.btnSeleccionarRecogida).setOnClickListener {
            if (!tienePermisoUbicacion()) pedirPermisoODirigirAAjustes() else buscarCercaDeMi()
        }

        // Menú hamburguesa
        findViewById<MaterialCardView>(R.id.btnMenuHamburguesa).setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }
        findViewById<MaterialCardView>(R.id.btnCerrarDrawer).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
        }
        findViewById<MaterialCardView>(R.id.btnNotificaciones).setOnClickListener { mostrarAvisos() }

        // Botón "Mi ubicación": centra el mapa en la posición real del teléfono
        findViewById<MaterialCardView>(R.id.btnMiUbicacion).setOnClickListener { centrarEnMiUbicacion() }

        // Acciones del menú lateral
        fun alMenu(id: Int, accion: () -> Unit) = findViewById<View>(id).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            accion()
        }
        alMenu(R.id.cardPerfilUsuario) { mostrarCuenta() }
        alMenu(R.id.btnMenuMisViajes) { mostrarMisViajes() }
        alMenu(R.id.btnMenuMetodosPago) { mostrarMetodosDePago() }
        alMenu(R.id.btnMenuSeguridad) { mostrarSeguridad() }
        alMenu(R.id.btnMenuConfiguracion) { mostrarConfiguracion() }
        alMenu(R.id.btnMenuAyuda) { mostrarAyuda() }
        alMenu(R.id.btnIrALoginConductor) {
            try {
                startActivity(Intent(this, MainActivity::class.java))
            } catch (e: Exception) {
                mostrarToast("Error al abrir inicio de sesión: ${e.localizedMessage}", largo = true)
            }
        }

        mostrarPanel(Panel.BUSQUEDA)
    }

    private fun mostrarPanel(panel: Panel) {
        panelActual = panel
        panelBusqueda.visibility = if (panel == Panel.BUSQUEDA) View.VISIBLE else View.GONE
        panelRuta.visibility = if (panel == Panel.RUTA) View.VISIBLE else View.GONE
        panelReserva.visibility = if (panel == Panel.RESERVA) View.VISIBLE else View.GONE
        tvTituloPanel.text = when (panel) {
            Panel.BUSQUEDA -> "¿Qué colectivo necesitas?"
            Panel.RUTA -> "Este es tu colectivo"
            Panel.RESERVA -> "Tu reserva"
        }
    }

    // =====================================================================================
    // Mapa
    // =====================================================================================

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isMapToolbarEnabled = false
        map.uiSettings.isMyLocationButtonEnabled = false
        MapaEstilo.aplicar(this, map)

        // Mapa normal: sin ruta dibujada y centrado en tu ubicación (o en Santiago mientras se obtiene)
        val inicio = ubicacionActual
        if (inicio != null) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(inicio, 15f))
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(SANTIAGO, 11f))
        }
        activarPuntoAzul()
        ajustarEspacioDelMapa()
    }

    private fun ajustarEspacioDelMapa() {
        googleMap?.setPadding(0, dp(72), 0, cardPanel.height + dp(20))
    }

    private fun limpiarMapa() {
        lineasRuta.forEach { it.remove() }
        lineasRuta.clear()
        marcadoresRuta.forEach { it.remove() }
        marcadoresRuta.clear()
        marcadoresColectivos.forEach { it.remove() }
        marcadoresColectivos.clear()
        marcadorCalle?.remove()
        marcadorCalle = null
    }

    /** Dibuja el recorrido real: ida en verde con borde blanco y regreso en línea punteada oscura. */
    private fun dibujarRuta(ida: List<LatLng>, regreso: List<LatLng>, ruta: RutaBusquedaDto?) {
        val map = googleMap ?: return
        lineasRuta.forEach { it.remove() }
        lineasRuta.clear()
        marcadoresRuta.forEach { it.remove() }
        marcadoresRuta.clear()

        if (regreso.size >= 2 && prefs.mostrarRegreso) {
            map.addPolyline(
                PolylineOptions().addAll(regreso)
                    .color(ContextCompat.getColor(this, R.color.conatacoch_negro))
                    .width(7f)
                    .pattern(listOf(Dash(24f), Gap(14f)))
                    .jointType(JointType.ROUND)
                    .zIndex(0.5f)
            ).let { lineasRuta.add(it) }
        }
        map.addPolyline(
            PolylineOptions().addAll(ida).color(Color.WHITE).width(16f).jointType(JointType.ROUND).zIndex(1f)
        ).let { lineasRuta.add(it) }
        map.addPolyline(
            PolylineOptions().addAll(ida)
                .color(ContextCompat.getColor(this, R.color.conatacoch_verde))
                .width(10f)
                .jointType(JointType.ROUND)
                .zIndex(2f)
        ).let { lineasRuta.add(it) }

        map.addMarker(
            MarkerOptions().position(ida.first()).title("Inicio del recorrido")
                .icon(Marcadores.salida(this)).anchor(0.5f, 0.5f).zIndex(3f)
        )?.let { marcadoresRuta.add(it) }
        map.addMarker(
            MarkerOptions().position(ida.last()).title("Fin del recorrido de ida")
                .icon(Marcadores.llegada(this)).anchor(0.5f, 0.5f).zIndex(3f)
        )?.let { marcadoresRuta.add(it) }

        // Dónde subirse y bajarse, si la ruta salió de una búsqueda por ubicación
        val subida = ruta?.latitude?.let { lat -> ruta.longitude?.let { LatLng(lat, it) } }
        if (subida != null) {
            map.addMarker(
                MarkerOptions().position(subida).title("Súbete aquí").snippet(ruta.calle_cercana)
                    .icon(Marcadores.subida(this)).anchor(0.5f, 0.5f).zIndex(4f)
            )?.let { marcadoresRuta.add(it) }
        }
        val bajada = ruta?.bajada_latitude?.let { lat -> ruta.bajada_longitude?.let { LatLng(lat, it) } }
        if (bajada != null) {
            map.addMarker(
                MarkerOptions().position(bajada).title("Bájate aquí").snippet(ruta.calle_destino)
                    .icon(Marcadores.llegada(this)).anchor(0.5f, 0.5f).zIndex(4f)
            )?.let { marcadoresRuta.add(it) }
        }

        val limites = LatLngBounds.Builder()
        ida.forEach { limites.include(it) }
        if (prefs.mostrarRegreso) regreso.forEach { limites.include(it) }
        subida?.let { limites.include(it) }
        try {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(limites.build(), dp(48)))
        } catch (e: IllegalStateException) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(ida.first(), 13f))
        }
    }

    // =====================================================================================
    // Ubicación real del teléfono
    // =====================================================================================

    private fun tienePermisoUbicacion(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Punto azul de Google Maps con la posición del teléfono. */
    @SuppressLint("MissingPermission")
    private fun activarPuntoAzul() {
        if (tienePermisoUbicacion()) googleMap?.isMyLocationEnabled = true
    }

    @SuppressLint("MissingPermission")
    private fun iniciarUbicacion() {
        if (!tienePermisoUbicacion()) return
        activarPuntoAzul()
        if (escuchandoUbicacion) return

        val peticion = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMinUpdateIntervalMillis(2_000L)
            .build()
        clienteUbicacion.requestLocationUpdates(peticion, callbackUbicacion, Looper.getMainLooper())
        escuchandoUbicacion = true

        // Última posición conocida, solo si es reciente (una de hace horas puede ser de otro lugar)
        clienteUbicacion.lastLocation.addOnSuccessListener { ubicacion ->
            if (ubicacion != null && ubicacionActual == null &&
                System.currentTimeMillis() - ubicacion.time < EDAD_MAXIMA_UBICACION_MS
            ) {
                alRecibirUbicacion(ubicacion.latitude, ubicacion.longitude)
            }
        }

        if (ubicacionActual == null) {
            tvUbicacionRecogida.text = "Buscando tu ubicación..."
            lifecycleScope.launch {
                delay(15_000L)
                if (ubicacionActual == null && tienePermisoUbicacion()) {
                    tvUbicacionRecogida.text = "No logramos ubicarte. Activa el GPS del teléfono."
                }
            }
        }
    }

    private fun detenerUbicacion() {
        if (!escuchandoUbicacion) return
        clienteUbicacion.removeLocationUpdates(callbackUbicacion)
        escuchandoUbicacion = false
    }

    private fun alRecibirUbicacion(lat: Double, lng: Double) {
        val primera = ubicacionActual == null
        ubicacionActual = LatLng(lat, lng)
        // El emulador de Android Studio, si no se le cambia, dice estar en California (oficinas de Google).
        tvUbicacionRecogida.text = if (fueraDeChile(lat, lng)) {
            "Tu ubicación está fuera de Chile (¿emulador?). Cámbiala en Extended controls > Location."
        } else {
            "Tu ubicación actual"
        }
        // La primera vez, el mapa se centra donde estás (salvo que ya estés mirando una ruta)
        if (primera && rutaElegida == null && prefs.centrarAlAbrir) {
            googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 15f))
        }
    }

    private fun fueraDeChile(lat: Double, lng: Double): Boolean = lat > -17.0 || lat < -56.5 || lng < -76.0 || lng > -66.0

    private fun centrarEnMiUbicacion() {
        val posicion = ubicacionActual
        when {
            posicion != null -> googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(posicion, 16f))
            !tienePermisoUbicacion() -> pedirPermisoODirigirAAjustes()
            else -> mostrarToast("Aún buscamos tu ubicación. Revisa que el GPS esté activado.", largo = true)
        }
    }

    /** Pide el permiso; si Android ya no lo vuelve a preguntar, abre los ajustes de la app. */
    private fun pedirPermisoODirigirAAjustes() {
        if (!permisoSolicitado) {
            permisoSolicitado = true
            solicitarPermisoUbicacion.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        mostrarToast("Activa el permiso de Ubicación para esta app en Ajustes.", largo = true)
        abrirAjustesDeLaApp()
    }

    private fun abrirAjustesDeLaApp() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // =====================================================================================
    // Buscador de rutas
    // =====================================================================================

    /** Sugerencias mientras se escribe: solo la base de datos (línea, calle, comuna, nombre). */
    private fun alCambiarTextoDeBusqueda(texto: String) {
        btnLimpiarBusqueda.visibility = if (texto.isEmpty()) View.GONE else View.VISIBLE
        if (ignorarCambioDeTexto) return

        jobBusqueda?.cancel()
        if (!RutaLogica.consultaValida(texto)) {
            adaptador.submitList(emptyList())
            rvResultados.visibility = View.GONE
            if (texto.isBlank()) {
                tvEstadoBusqueda.visibility = View.GONE
            } else {
                mostrarEstadoDeBusqueda("Escribe al menos ${RutaLogica.MIN_LETRAS_BUSQUEDA} letras")
            }
            return
        }

        jobBusqueda = lifecycleScope.launch {
            delay(400L) // espera a que termine de escribir antes de consultar
            mostrarEstadoDeBusqueda("Buscando...")
            when (val resultado = safeApiCall { RetrofitClient.apiService.searchRoutes(texto.trim(), 12) }) {
                is ApiResult.Success -> {
                    val lista = resultado.data.orEmpty()
                    if (lista.isEmpty()) {
                        mostrarResultados(emptyList(), "Toca la lupa para buscar «${texto.trim()}» como un lugar.")
                    } else {
                        mostrarResultados(lista, null)
                    }
                }
                is ApiResult.Failure -> {
                    adaptador.submitList(emptyList())
                    rvResultados.visibility = View.GONE
                    mostrarEstadoDeBusqueda(resultado.message)
                }
            }
        }
    }

    /**
     * Búsqueda completa (lupa o tecla "buscar"):
     *  - Campo vacío: rutas que pasan cerca de tu ubicación.
     *  - Con texto: rutas de la base que coinciden (línea, calle, comuna) y, si el texto es un lugar,
     *    las rutas que te llevan hasta ahí desde donde estás (o que pasan por ese lugar).
     */
    private fun buscarAhora() {
        val texto = etBuscarRuta.text?.toString()?.trim().orEmpty()
        ocultarTeclado()
        if (texto.isEmpty()) {
            buscarCercaDeMi()
            return
        }
        if (!RutaLogica.consultaValida(texto)) {
            mostrarEstadoDeBusqueda("Escribe al menos ${RutaLogica.MIN_LETRAS_BUSQUEDA} letras")
            return
        }
        jobBusqueda?.cancel()
        jobBusqueda = lifecycleScope.launch {
            mostrarEstadoDeBusqueda("Buscando «$texto»...")
            val porTexto = async { safeApiCall { RetrofitClient.apiService.searchRoutes(texto, 15) } }
            val lugar = ubicarLugar(texto)

            var porLugar: List<RutaBusquedaDto> = emptyList()
            var errorLugar: String? = null
            if (lugar != null) {
                val origen = ubicacionActual?.takeUnless { fueraDeChile(it.latitude, it.longitude) }
                val resultado = if (origen != null) {
                    safeApiCall {
                        RetrofitClient.apiService.planDeViaje(origen.latitude, origen.longitude, lugar.second.latitude, lugar.second.longitude, 800, 10)
                    }
                } else {
                    safeApiCall { RetrofitClient.apiService.rutasCercanas(lugar.second.latitude, lugar.second.longitude, 600, 10) }
                }
                when (resultado) {
                    is ApiResult.Success -> porLugar = resultado.data.orEmpty()
                    is ApiResult.Failure -> errorLugar = resultado.message
                }
            }
            val textoResultado = porTexto.await()
            val coincidencias = (textoResultado as? ApiResult.Success)?.data.orEmpty()
            val folios = porLugar.map { it.folio }.toSet()
            val todas = porLugar + coincidencias.filter { it.folio !in folios }

            val encabezado = when {
                porLugar.isNotEmpty() && ubicacionActual != null ->
                    "Colectivos que te llevan a ${lugar?.first}. Arriba, los que te dejan más cerca."
                porLugar.isNotEmpty() -> "Colectivos que pasan por ${lugar?.first}."
                todas.isNotEmpty() -> null
                textoResultado is ApiResult.Failure -> textoResultado.message
                errorLugar != null -> errorLugar
                lugar != null -> "Ningún colectivo registrado pasa cerca de ${lugar.first}. Prueba con una calle o comuna cercana."
                else -> "No encontramos rutas para «$texto». Prueba con otra calle, comuna, número de línea o un lugar."
            }
            mostrarResultados(todas, encabezado)
        }
    }

    /** Rutas que pasan cerca de la ubicación del teléfono (usa la latitud y longitud de los recorridos). */
    private fun buscarCercaDeMi() {
        val aqui = ubicacionActual
        if (aqui == null) {
            if (!tienePermisoUbicacion()) pedirPermisoODirigirAAjustes()
            mostrarEstadoDeBusqueda("Necesitamos tu ubicación para mostrarte los colectivos cercanos. Escribe tu ruta o espera a que te ubiquemos.")
            return
        }
        if (fueraDeChile(aqui.latitude, aqui.longitude)) {
            mostrarEstadoDeBusqueda("Tu ubicación está fuera de Chile (en el emulador cámbiala en Extended controls > Location). Escribe tu ruta o una comuna.")
            return
        }
        jobBusqueda?.cancel()
        jobBusqueda = lifecycleScope.launch {
            mostrarEstadoDeBusqueda("Buscando colectivos que pasan cerca de ti...")
            when (val r = safeApiCall { RetrofitClient.apiService.rutasCercanas(aqui.latitude, aqui.longitude, 700, 12) }) {
                is ApiResult.Success -> {
                    val lista = r.data.orEmpty()
                    mostrarResultados(
                        lista,
                        if (lista.isEmpty()) "No hay recorridos registrados a menos de 700 m. Escribe tu ruta, una calle o a dónde vas."
                        else "Colectivos que pasan cerca de ti"
                    )
                }
                is ApiResult.Failure -> mostrarResultados(emptyList(), r.message)
            }
        }
    }

    /** Lugar escrito por el pasajero ("Plaza de Maipú", "Metro Del Sol") -> (nombre, coordenada). Null si no se encuentra. */
    private suspend fun ubicarLugar(texto: String): Pair<String, LatLng>? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        try {
            @Suppress("DEPRECATION")
            val lugares = Geocoder(this@MapActivity, Locale.Builder().setLanguage("es").setRegion("CL").build())
                .getFromLocationName("$texto, Región Metropolitana, Chile", 3, -34.35, -71.75, -32.9, -69.75)
            val lugar = lugares?.firstOrNull { !fueraDeChile(it.latitude, it.longitude) } ?: return@withContext null
            val nombre = listOfNotNull(lugar.featureName, lugar.thoroughfare, lugar.locality)
                .firstOrNull { it.isNotBlank() && !it.matches(Regex("\\d+")) } ?: texto
            nombre to LatLng(lugar.latitude, lugar.longitude)
        } catch (e: IOException) {
            null // sin servicio de direcciones: queda solo la búsqueda por texto
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun mostrarResultados(lista: List<RutaBusquedaDto>, mensaje: String?) {
        adaptador.submitList(lista)
        rvResultados.visibility = if (lista.isEmpty()) View.GONE else View.VISIBLE
        if (mensaje.isNullOrBlank()) tvEstadoBusqueda.visibility = View.GONE else mostrarEstadoDeBusqueda(mensaje)
    }

    private fun mostrarEstadoDeBusqueda(texto: String) {
        tvEstadoBusqueda.text = texto
        tvEstadoBusqueda.visibility = View.VISIBLE
    }

    // =====================================================================================
    // Ruta elegida: primero qué colectivo tomar, después el recorrido real en el mapa
    // =====================================================================================

    private fun seleccionarRuta(ruta: RutaBusquedaDto) {
        ocultarTeclado()
        jobBusqueda?.cancel()
        jobTrazado?.cancel()
        jobColectivos?.cancel()
        limpiarMapa()

        // Se limpia el buscador sin disparar otra búsqueda
        ignorarCambioDeTexto = true
        etBuscarRuta.setText("")
        ignorarCambioDeTexto = false
        btnLimpiarBusqueda.visibility = View.GONE
        adaptador.submitList(emptyList())
        rvResultados.visibility = View.GONE
        tvEstadoBusqueda.visibility = View.GONE

        rutaElegida = ruta
        detalleRuta = null

        // 1) Lo primero que ve el pasajero: el número del colectivo que debe tomar
        tvBadgeColectivo.text = RutaLogica.etiquetaColectivo(ruta.nro_linea, ruta.folio)
        tvRutaNombre.text = RutaLogica.nombreDeRuta(ruta.nombre, ruta.folio)
        val detalle = if (ruta.distancia_m != null) {
            RutaLogica.detalleDeResultado(ruta.copy(distancia_m = null))
        } else {
            RutaLogica.detalleDeResultado(ruta)
        }
        tvRutaDetalle.text = detalle
        tvRutaDetalle.visibility = if (detalle.isEmpty()) View.GONE else View.VISIBLE
        mostrarOpcional(tvRutaSubida, RutaLogica.textoSubida(ruta))
        mostrarOpcional(tvRutaBajada, RutaLogica.textoBajada(ruta))
        tvRutaTarifa.visibility = View.GONE
        tvRutaColectivos.text = ""
        tvRutaEstado.text = "Cargando el recorrido..."
        btnReservar.isEnabled = true
        mostrarPanel(Panel.RUTA)
        tvMarcaSuperior.text = "CONATACOCH · ${RutaLogica.etiquetaCorta(ruta.nro_linea, ruta.folio)}"

        // 2) Después se dibuja el recorrido real
        jobTrazado = lifecycleScope.launch { cargarYDibujarRuta(ruta) }
        iniciarSeguimientoDeColectivos(ruta.folio)
    }

    private fun mostrarOpcional(vista: TextView, texto: String?) {
        vista.text = texto.orEmpty()
        vista.visibility = if (texto.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    /**
     * Pide el detalle de la ruta. Si el servidor todavía está calculando el recorrido real (la primera vez que
     * alguien abre esa ruta), vuelve a preguntar cada pocos segundos hasta que esté listo.
     */
    private suspend fun cargarYDibujarRuta(ruta: RutaBusquedaDto) {
        var intentos = 0
        while (true) {
            val detalle: RutaDetalleDto = when (val r = safeApiCall { RetrofitClient.apiService.getRouteDetail(ruta.folio) }) {
                is ApiResult.Success -> r.data ?: return
                is ApiResult.Failure -> {
                    if (rutaElegida?.folio == ruta.folio) tvRutaEstado.text = r.message
                    return
                }
            }
            if (rutaElegida?.folio != ruta.folio) return // el pasajero ya eligió otra ruta
            detalleRuta = detalle
            detalle.tarifa?.let {
                tvRutaTarifa.text = "Tarifa ${Formato.pesos(it)}"
                tvRutaTarifa.visibility = View.VISIBLE
            }
            if (tvRutaDetalle.text.isNullOrBlank() && !detalle.operador.isNullOrBlank()) {
                tvRutaDetalle.text = detalle.operador
                tvRutaDetalle.visibility = View.VISIBLE
            }

            val ida = detalle.puntos.orEmpty().map { LatLng(it.lat, it.lng) }
            val regreso = detalle.puntos_regreso.orEmpty().map { LatLng(it.lat, it.lng) }
            if (ida.size >= 2) {
                dibujarRuta(ida, regreso, ruta)
                val leyenda = if (regreso.size >= 2 && prefs.mostrarRegreso) " · ida en verde, regreso punteado" else ""
                tvRutaEstado.text = RutaLogica.textoTrazado(detalle.trazado_estado, detalle.trazado_fuente) + leyenda
                return
            }
            tvRutaEstado.text = RutaLogica.textoTrazado(detalle.trazado_estado, detalle.trazado_fuente)
            if (!RutaLogica.trazadoEnProceso(detalle.trazado_estado) || intentos >= MAX_ESPERAS_TRAZADO) {
                // Sin recorrido en el mapa: al menos se muestran las calles en orden
                centrarEnLaPrimeraCalleConCoordenadas(detalle)
                return
            }
            intentos++
            delay(INTERVALO_TRAZADO_MS)
        }
    }

    private fun centrarEnLaPrimeraCalleConCoordenadas(detalle: RutaDetalleDto) {
        val calle = detalle.recorrido?.calles.orEmpty().firstOrNull { it.latitude != null && it.longitude != null } ?: return
        googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(calle.latitude!!, calle.longitude!!), 14f))
    }

    /** Lista de calles del recorrido (ida y regreso). Tocar una calle la muestra en el mapa con su coordenada real. */
    private fun mostrarCallesDelRecorrido() {
        val detalle = detalleRuta
        if (detalle == null) {
            mostrarToast("Espera un momento: estamos cargando el recorrido.")
            return
        }
        val hoja = Hoja(this).titulo(
            "Calles del recorrido",
            "${RutaLogica.etiquetaColectivo(detalle.nro_linea, detalle.folio)} · registro del Ministerio de Transportes"
        )
        fun agregar(titulo: String, recorrido: RecorridoDto?) {
            val calles = recorrido?.calles.orEmpty()
            if (calles.isEmpty()) return
            hoja.seccion("$titulo · ${calles.size} calles")
            var anterior: String? = null
            calles.sortedBy { it.orden }.forEach { c ->
                if (c.calle == anterior) return@forEach // calles repetidas seguidas en el registro
                anterior = c.calle
                val tieneCoordenada = c.latitude != null && c.longitude != null
                hoja.fila(
                    titulo = c.calle ?: "Calle sin nombre",
                    detalle = listOfNotNull(c.comuna, if (tieneCoordenada) "toca para verla en el mapa" else null).joinToString(" · "),
                    derecha = "${c.orden}",
                    colorDerecha = Color.parseColor("#94A3B8"),
                    alTocar = if (tieneCoordenada) ({ hoja.cerrar(); verCalleEnElMapa(c) }) else null
                )
            }
        }
        agregar("Ida", detalle.recorrido)
        agregar("Regreso", detalle.recorrido_regreso)
        if (detalle.recorridos_total > 2) {
            hoja.texto("Esta ruta tiene ${detalle.recorridos_total} recorridos en el registro (variantes y horarios). Aquí se muestra el principal.")
        }
        detalle.trazado_detalle?.takeIf { it.isNotBlank() }?.let { hoja.texto("Detalle del trazado: $it", tamano = 12f) }
        hoja.mostrar()
    }

    private fun verCalleEnElMapa(calle: CalleDto) {
        val map = googleMap ?: return
        val punto = LatLng(calle.latitude ?: return, calle.longitude ?: return)
        marcadorCalle?.remove()
        marcadorCalle = map.addMarker(
            MarkerOptions().position(punto).title(calle.calle).snippet(calle.comuna)
                .icon(Marcadores.calle(this)).anchor(0.5f, 0.5f).zIndex(5f)
        )
        marcadorCalle?.showInfoWindow()
        map.animateCamera(CameraUpdateFactory.newLatLngZoom(punto, 16.5f))
    }

    /** Vuelve al buscador: se quita la ruta del mapa y el mapa queda normal otra vez. */
    private fun volverABuscar() {
        jobTrazado?.cancel()
        jobColectivos?.cancel()
        limpiarMapa()
        rutaElegida = null
        detalleRuta = null
        mostrarPanel(Panel.BUSQUEDA)
        tvMarcaSuperior.text = "CONATACOCH"
        ubicacionActual?.let { googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 15f)) }
    }

    // ---------- Colectivos de la ruta en tiempo real ----------

    private fun iniciarSeguimientoDeColectivos(folio: String) {
        jobColectivos?.cancel()
        jobColectivos = lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    actualizarColectivos(folio)
                    delay(INTERVALO_COLECTIVOS_MS)
                }
            }
        }
    }

    private suspend fun actualizarColectivos(folio: String) {
        when (val resultado = safeApiCall { RetrofitClient.apiService.getRouteColectivos(folio) }) {
            is ApiResult.Success -> {
                if (rutaElegida?.folio != folio) return
                val colectivos = resultado.data.orEmpty()
                tvRutaColectivos.text = RutaLogica.textoColectivosEnServicio(colectivos.size)

                val map = googleMap ?: return
                val ruta = rutaElegida
                val titulo = if (ruta != null && !ruta.nro_linea.isNullOrBlank()) "Colectivo N° ${ruta.nro_linea}" else "Colectivo"
                colectivos.forEachIndexed { indice, c ->
                    val posicion = LatLng(c.latitude, c.longitude)
                    val detalle = listOfNotNull(
                        c.patente?.takeIf { it.isNotBlank() }?.let { "Patente $it" },
                        c.asientos_disponibles?.let { if (it == 1) "1 asiento libre" else "$it asientos libres" }
                    ).joinToString(" · ")
                    val insignia = Marcadores.colectivo(this, c.asientos_disponibles)
                    if (indice < marcadoresColectivos.size) {
                        val marcador = marcadoresColectivos[indice]
                        marcador.position = posicion
                        marcador.title = titulo
                        marcador.snippet = detalle
                        marcador.setIcon(insignia)
                    } else {
                        map.addMarker(
                            MarkerOptions().position(posicion).title(titulo).snippet(detalle)
                                .icon(insignia).anchor(0.5f, 0.5f).zIndex(6f)
                        )?.let { marcadoresColectivos.add(it) }
                    }
                }
                // Colectivos que ya no están en servicio
                while (marcadoresColectivos.size > colectivos.size) {
                    marcadoresColectivos.removeAt(marcadoresColectivos.lastIndex).remove()
                }
            }
            is ApiResult.Failure -> Unit // se reintenta en 5 segundos
        }
    }

    // =====================================================================================
    // Reserva
    // =====================================================================================

    /** Pide el método de pago (RutPay o Efectivo) antes de reservar. El preferido aparece marcado. */
    private fun elegirMetodoDePago() {
        val ruta = rutaElegida ?: return
        val dialogo = BottomSheetDialog(this)
        val vista = layoutInflater.inflate(R.layout.dialog_metodo_pago, null)
        vista.findViewById<TextView>(R.id.tvPagoSubtitulo).text = listOfNotNull(
            "${RutaLogica.etiquetaColectivo(ruta.nro_linea, ruta.folio)} · ${RutaLogica.nombreDeRuta(ruta.nombre, ruta.folio)}",
            detalleRuta?.tarifa?.let { "Tarifa ${Formato.pesos(it)} por persona" }
        ).joinToString(" · ")
        // Cuántas personas: el total se actualiza al elegir
        val grupoPersonas = vista.findViewById<ChipGroup>(R.id.grupoPersonas)
        val tvTotal = vista.findViewById<TextView>(R.id.tvPagoTotal)
        fun personas(): Int = when (grupoPersonas.checkedChipId) {
            R.id.chipPersonas2 -> 2
            R.id.chipPersonas3 -> 3
            R.id.chipPersonas4 -> 4
            else -> 1
        }
        fun mostrarTotal() {
            val tarifa = detalleRuta?.tarifa
            tvTotal.text = if (tarifa != null) "Total: ${Formato.pesos(tarifa * personas())}" else ""
        }
        grupoPersonas.setOnCheckedStateChangeListener { _, _ -> mostrarTotal() }
        mostrarTotal()
        val preferido = if (prefs.metodoPagoPreferido == "rutpay") R.id.opcionRutPay else R.id.opcionEfectivo
        vista.findViewById<MaterialCardView>(preferido).apply {
            strokeColor = ContextCompat.getColor(this@MapActivity, R.color.conatacoch_verde)
            strokeWidth = dp(2)
        }
        vista.findViewById<View>(R.id.opcionRutPay).setOnClickListener {
            dialogo.dismiss()
            reservar("rutpay", personas())
        }
        vista.findViewById<View>(R.id.opcionEfectivo).setOnClickListener {
            dialogo.dismiss()
            reservar("efectivo", personas())
        }
        dialogo.setContentView(vista)
        dialogo.show()
    }

    private fun reservar(metodoPago: String, personas: Int) {
        val ruta = rutaElegida ?: return
        btnReservar.isEnabled = false
        lifecycleScope.launch {
            val cuerpo = ReservaRequest(ruta.folio, metodoPago, ubicacionActual?.latitude, ubicacionActual?.longitude, personas)
            val resultado = conSesion { RetrofitClient.passengerApi.reservar(cuerpo) }
            when (resultado) {
                is ApiResult.Success -> {
                    val nueva = resultado.data
                    if (nueva != null) {
                        mostrarReserva(nueva)
                        seguirReserva(nueva.id_reserva)
                    }
                }
                is ApiResult.Failure -> mostrarToast(resultado.message, largo = true)
                null -> mostrarToast("No hay conexión con el servidor. Intenta de nuevo.", largo = true)
            }
            btnReservar.isEnabled = true
        }
    }

    private fun mostrarReserva(r: ReservaDto) {
        reserva = r
        mostrarPanel(Panel.RESERVA)
        tvReservaBadge.text = RutaLogica.etiquetaColectivo(r.nro_linea, r.folio)
        tvReservaTitulo.text = RutaLogica.tituloReserva(r.estado)
        tvReservaDetalle.text = listOfNotNull(
            r.ruta?.takeIf { it.isNotBlank() },
            RutaLogica.textoPersonas(r.personas),
            "Pago: ${RutaLogica.nombreMetodoPago(r.metodo_pago)}",
            (r.total ?: r.tarifa)?.let { Formato.pesos(it) }
        ).joinToString(" · ")
        tvReservaEstado.text = RutaLogica.textoEstadoReserva(r)

        when (r.estado) {
            "pendiente" -> {
                btnReservaPrimario.text = "Cancelar reserva"
                btnReservaSecundario.visibility = View.GONE
            }
            "aceptada" -> {
                btnReservaPrimario.text = "Ya viajé"
                // Ya a bordo no se cancela; el viaje lo termina el conductor (o "Ya viajé" como respaldo).
                btnReservaSecundario.text = "Cancelar reserva"
                btnReservaSecundario.visibility = if (r.subio_en == null) View.VISIBLE else View.GONE
                if (r.llegada_en != null && r.respuesta == null && r.subio_en == null && r.id_reserva !in llegadasMostradas) {
                    llegadasMostradas.add(r.id_reserva)
                    mostrarColectivoLlego(r)
                }
            }
            else -> {
                btnReservaPrimario.text = "Buscar otra ruta"
                btnReservaSecundario.visibility = View.GONE
                // Viaje terminado: comprobante (con RutPay, "Pago confirmado")
                if (r.estado == "finalizada" && r.id_reserva !in comprobantesMostrados) {
                    comprobantesMostrados.add(r.id_reserva)
                    mostrarComprobante(r)
                }
            }
        }
    }

    /** Comprobante del viaje: monto, fecha, auto y código de autorización del pago. */
    private fun mostrarComprobante(r: ReservaDto, alVolverARuta: (() -> Unit)? = null) {
        val pagado = r.codigo_autorizacion != null
        val titulo = when {
            r.metodo_pago == "rutpay" && pagado -> "Pago confirmado"
            r.estado == "finalizada" -> "Viaje terminado"
            else -> RutaLogica.nombreEstadoViaje(r.estado)
        }
        val hoja = com.example.conatacochapp.ui.comun.Hoja(this).titulo(titulo, "Comprobante del viaje N° ${r.id_reserva}")
        val monto = r.monto_pagado ?: r.total ?: r.tarifa
        hoja.cifras(
            (if (pagado) "Pagado" else "Total") to (monto?.let { Formato.pesos(it) } ?: "-"),
            "Personas" to r.personas.toString()
        )
        hoja.fila("Medio de pago", null, derecha = RutaLogica.nombreMetodoPago(r.metodo_pago), icono = R.drawable.ic_wallet)
        hoja.fila(
            RutaLogica.etiquetaColectivo(r.nro_linea, r.folio),
            r.ruta?.takeIf { it.isNotBlank() },
            icono = R.drawable.ic_location_pin
        )
        val auto = listOfNotNull(r.marca, r.modelo).joinToString(" ").takeIf { it.isNotBlank() }
        val conductor = listOfNotNull(
            r.conductor?.takeIf { it.isNotBlank() },
            auto,
            r.patente?.let { "patente ${com.example.conatacochapp.ui.admin.AdminFormat.patenteLegible(it)}" }
        ).joinToString(" · ")
        if (conductor.isNotEmpty()) hoja.fila("Conductor", conductor, icono = R.drawable.ic_person)
        hoja.fila("Fecha", Formato.fechaHora(r.pagado_en ?: r.finalizada_en ?: r.creada_en), icono = R.drawable.ic_clock)
        when {
            pagado -> hoja.fila("Código de autorización", null, derecha = r.codigo_autorizacion, icono = R.drawable.ic_shield)
            r.metodo_pago == "efectivo" && r.estado == "finalizada" ->
                hoja.texto("Pagaste en efectivo al conductor. El código aparece cuando él confirma que lo recibió.", tamano = 12.5f)
        }
        if (alVolverARuta != null) {
            hoja.boton("Ver esta ruta", com.example.conatacochapp.ui.comun.Hoja.Estilo.SECUNDARIO) {
                hoja.cerrar()
                alVolverARuta()
            }
        }
        hoja.boton("Listo") { hoja.cerrar() }
        hoja.mostrar()
    }

    /** Consulta la reserva cada pocos segundos para avisar cuando un conductor la acepta. */
    private fun seguirReserva(id: Int) {
        jobReserva?.cancel()
        jobReserva = lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive && reserva?.id_reserva == id && RutaLogica.reservaAbierta(reserva?.estado.orEmpty())) {
                    delay(INTERVALO_RESERVA_MS)
                    when (val resultado = safeApiCall { RetrofitClient.passengerApi.getReserva(id) }) {
                        is ApiResult.Success -> resultado.data?.let { nueva ->
                            val estadoAnterior = reserva?.estado
                            if (reserva?.id_reserva == id) {
                                mostrarReserva(nueva)
                                if (estadoAnterior != nueva.estado && nueva.estado == "aceptada") {
                                    mostrarToast("¡Un conductor aceptó tu reserva!", largo = true)
                                }
                            }
                        }
                        is ApiResult.Failure -> Unit
                    }
                }
            }
        }
    }

    private fun alPulsarBotonPrimarioDeReserva() {
        val actual = reserva
        if (actual == null) {
            volverABuscar()
            return
        }
        when (actual.estado) {
            "pendiente" -> cancelarReserva()
            "aceptada" -> terminarViaje()
            else -> {
                jobReserva?.cancel()
                reserva = null
                volverABuscar()
            }
        }
    }

    /** "¡Tu colectivo llegó!" a pantalla completa, con tono, y tres respuestas de un toque. */
    private fun mostrarColectivoLlego(r: ReservaDto) {
        if (isFinishing || isDestroyed) return
        dialogoLlegada?.dismiss()
        val d = android.app.Dialog(this, R.style.Theme_CONATACOCHAPP_PantallaCompleta)
        d.setContentView(R.layout.dialog_colectivo_llego)
        d.window?.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
        val auto = listOfNotNull(r.marca, r.modelo).joinToString(" ").takeIf { it.isNotBlank() }
        d.findViewById<TextView>(R.id.tvLlegoAuto).text = listOfNotNull(
            r.conductor?.takeIf { it.isNotBlank() },
            auto,
            r.patente?.let { "patente ${com.example.conatacochapp.ui.admin.AdminFormat.patenteLegible(it)}" }
        ).joinToString(" · ").ifBlank { RutaLogica.etiquetaColectivo(r.nro_linea, r.folio) }
        d.findViewById<TextView>(R.id.tvLlegoCalle).text = r.calle?.let { "Te espera en $it" } ?: "Te espera en el punto donde reservaste"
        val codigo = r.codigo_seguridad
        if (codigo == null) {
            d.findViewById<View>(R.id.cajaLlegoCodigo).visibility = View.GONE
        } else {
            d.findViewById<TextView>(R.id.tvLlegoCodigo).text = codigo
        }
        fun responder(respuesta: String) {
            d.dismiss()
            lifecycleScope.launch {
                when (val res = safeApiCall { RetrofitClient.passengerApi.responderLlegada(r.id_reserva, RespuestaLlegadaRequest(respuesta)) }) {
                    is ApiResult.Success -> res.data?.let { mostrarReserva(it) }
                    is ApiResult.Failure -> mostrarToast(res.message, largo = true)
                }
            }
        }
        d.findViewById<View>(R.id.btnLlegoVoy).setOnClickListener { responder("voy") }
        d.findViewById<View>(R.id.btnLlego2min).setOnClickListener { responder("2min") }
        d.findViewById<View>(R.id.btnLlegoNoVoy).setOnClickListener { responder("no_voy") }
        dialogoLlegada = d
        d.show()
        com.example.conatacochapp.ui.comun.Alerta.sonarYVibrar(this)
    }

    private fun cancelarReserva() {
        val actual = reserva ?: return
        lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.passengerApi.cancelarReserva(actual.id_reserva) }) {
                is ApiResult.Success -> resultado.data?.let { mostrarReserva(it) }
                is ApiResult.Failure -> mostrarToast(resultado.message, largo = true)
            }
        }
    }

    private fun terminarViaje() {
        val actual = reserva ?: return
        lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.passengerApi.terminarReserva(actual.id_reserva) }) {
                is ApiResult.Success -> resultado.data?.let {
                    mostrarReserva(it)
                    if (it.pago_registrado == true) mostrarToast("Pago RutPay registrado: ${Formato.pesos(it.monto_pagado ?: it.total ?: it.tarifa)}", largo = true)
                }
                is ApiResult.Failure -> mostrarToast(resultado.message, largo = true)
            }
        }
    }

    // =====================================================================================
    // Menú: Mis viajes, Métodos de pago, Seguridad, Configuración, Ayuda y avisos
    // =====================================================================================

    private fun mostrarMisViajes() {
        val donde = if (cuenta?.registrado == true) "guardadas en tu cuenta" else "en este teléfono"
        val hoja = Hoja(this).titulo("Mis viajes", "Tus reservas $donde. Toca un viaje para ver su comprobante.")
        val estado = hoja.texto("Cargando...")
        val lista = hoja.en(hoja.contenedor())
        hoja.mostrar()
        lifecycleScope.launch {
            when (val r = conSesion { RetrofitClient.passengerApi.misViajes() }) {
                is ApiResult.Success -> {
                    val viajes = r.data.orEmpty()
                    val terminados = viajes.count { it.estado == "finalizada" }
                    estado.text = if (viajes.isEmpty()) {
                        "Todavía no tienes viajes. Busca tu colectivo y resérvalo desde la pantalla principal."
                    } else {
                        "$terminados ${if (terminados == 1) "viaje terminado" else "viajes terminados"} · ${viajes.size} reservas en total"
                    }
                    tvPerfilDetalle.text = if (terminados == 1) "1 viaje" else "$terminados viajes"
                    viajes.forEach { v ->
                        lista.fila(
                            titulo = "${RutaLogica.etiquetaCorta(v.nro_linea, v.folio)} · ${RutaLogica.nombreDeRuta(v.ruta, v.folio)}",
                            detalle = listOfNotNull(
                                Formato.fechaHora(v.creada_en),
                                RutaLogica.textoPersonas(v.personas).takeIf { v.personas > 1 },
                                RutaLogica.nombreMetodoPago(v.metodo_pago),
                                (v.monto_pagado ?: v.total ?: v.tarifa)?.let { Formato.pesos(it) },
                                v.codigo_autorizacion?.let { "pagado" }
                            ).joinToString(" · "),
                            derecha = RutaLogica.nombreEstadoViaje(v.estado),
                            colorDerecha = colorDeEstado(v.estado),
                            alTocar = {
                                hoja.cerrar()
                                mostrarComprobante(v) {
                                    seleccionarRuta(RutaBusquedaDto(folio = v.folio, nro_linea = v.nro_linea, nombre = v.ruta))
                                }
                            }
                        )
                    }
                }
                is ApiResult.Failure -> estado.text = r.message
                null -> estado.text = "Sin conexión con el servidor."
            }
        }
    }

    private fun colorDeEstado(estado: String): Int = when (estado) {
        "finalizada", "aceptada" -> ContextCompat.getColor(this, R.color.conatacoch_verde_oscuro)
        "pendiente" -> ContextCompat.getColor(this, R.color.conatacoch_negro)
        else -> Color.parseColor("#94A3B8")
    }

    private fun mostrarMetodosDePago() {
        val hoja = Hoja(this).titulo("Métodos de pago", "Elige cómo pagas normalmente. Al reservar aparece marcado primero.")
        val actual = prefs.metodoPagoPreferido
        hoja.fila(
            titulo = "RutPay",
            detalle = "Pago electrónico con tu RUT. Queda registrado al terminar el viaje.",
            derecha = if (actual == "rutpay") "Preferido" else null,
            icono = R.drawable.ic_wallet,
            alTocar = {
                prefs.metodoPagoPreferido = "rutpay"
                hoja.cerrar()
                mostrarToast("RutPay quedó como tu método preferido")
            }
        )
        hoja.fila(
            titulo = "Efectivo",
            detalle = "Pagas al conductor al subir.",
            derecha = if (actual == "efectivo") "Preferido" else null,
            icono = R.drawable.ic_wallet,
            alTocar = {
                prefs.metodoPagoPreferido = "efectivo"
                hoja.cerrar()
                mostrarToast("Efectivo quedó como tu método preferido")
            }
        )
        hoja.seccion("Tu cuenta RutPay")
        val cuenta = hoja.campo("RUT o correo de tu cuenta RutPay", prefs.cuentaRutPay, InputType.TYPE_CLASS_TEXT, maximo = 60)
        hoja.boton("Guardar", Hoja.Estilo.SECUNDARIO) {
            prefs.cuentaRutPay = cuenta.text?.toString()?.trim().orEmpty()
            mostrarToast("Guardado en este teléfono")
            hoja.cerrar()
        }
        hoja.texto(
            "Cómo funciona: al reservar eliges RutPay o efectivo. Cuando el conductor acepta y tocas \"Ya viajé\", " +
                "el pago RutPay queda registrado a nombre del conductor con la tarifa de la ruta, y la central lo ve en sus reportes.",
            tamano = 12.5f
        )
        hoja.mostrar()
    }

    private fun mostrarSeguridad() {
        val hoja = Hoja(this).titulo("Seguridad", "Tu contacto de emergencia y números útiles")
        val r = reserva
        if (r != null && RutaLogica.reservaAbierta(r.estado)) {
            hoja.boton("Compartir mi viaje") { compartirViaje(r) }
        } else if (rutaElegida != null) {
            hoja.boton("Compartir la ruta que voy a tomar") { compartirViaje(null) }
        }
        hoja.seccion("Contacto de emergencia")
        val nombre = hoja.campo("Nombre", prefs.contactoEmergenciaNombre, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, maximo = 60)
        val telefono = hoja.campo("Teléfono (ej. +56912345678)", prefs.contactoEmergenciaTelefono, InputType.TYPE_CLASS_PHONE, maximo = 20)
        hoja.boton("Guardar contacto", Hoja.Estilo.SECUNDARIO) {
            prefs.contactoEmergenciaNombre = nombre.text?.toString()?.trim().orEmpty()
            prefs.contactoEmergenciaTelefono = telefono.text?.toString()?.trim().orEmpty()
            mostrarToast("Contacto guardado en este teléfono")
        }
        if (prefs.contactoEmergenciaTelefono.isNotBlank()) {
            hoja.fila("Llamar a ${prefs.contactoEmergenciaNombre.ifBlank { "mi contacto" }}", prefs.contactoEmergenciaTelefono, icono = R.drawable.ic_person) {
                llamar(prefs.contactoEmergenciaTelefono)
            }
        }
        hoja.seccion("Emergencias")
        hoja.fila("Carabineros", "133", icono = R.drawable.ic_shield) { llamar("133") }
        hoja.fila("Ambulancia (SAMU)", "131", icono = R.drawable.ic_shield) { llamar("131") }
        hoja.fila("Bomberos", "132", icono = R.drawable.ic_shield) { llamar("132") }
        hoja.seccion("Consejos")
        hoja.texto(
            "• Antes de subir, revisa que la patente sea la que muestra tu reserva.\n" +
                "• Sube y baja por la vereda, nunca en medio de la calle.\n" +
                "• Comparte tu viaje si vas de noche o por un lugar que no conoces.\n" +
                "• Los conductores de CONATACOCH tienen un botón de pánico conectado con la central."
        )
        hoja.mostrar()
    }

    private fun compartirViaje(r: ReservaDto?) {
        val ruta = rutaElegida
        val linea = r?.let { RutaLogica.etiquetaColectivo(it.nro_linea, it.folio) }
            ?: ruta?.let { RutaLogica.etiquetaColectivo(it.nro_linea, it.folio) } ?: "un colectivo"
        val partes = mutableListOf("Voy en $linea de CONATACOCH")
        (r?.ruta ?: ruta?.nombre)?.let { partes.add("ruta $it") }
        r?.let { listOfNotNull(it.marca, it.modelo).joinToString(" ") }?.takeIf { it.isNotBlank() }?.let { partes.add("auto $it") }
        r?.patente?.let { partes.add("patente $it") }
        r?.conductor?.let { partes.add("conductor $it") }
        r?.codigo_seguridad?.let { partes.add("código de seguridad $it") }
        var texto = partes.joinToString(", ") + "."
        ubicacionActual?.let { texto += " Estoy aquí: https://maps.google.com/?q=${it.latitude},${it.longitude}" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        startActivity(Intent.createChooser(intent, "Compartir mi viaje"))
    }

    private fun llamar(numero: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${numero.replace(" ", "")}")))
        } catch (e: Exception) {
            mostrarToast("No se pudo abrir el teléfono.")
        }
    }

    private fun mostrarConfiguracion() {
        val hoja = Hoja(this).titulo("Configuración")
        hoja.interruptor("Centrar el mapa en mí al abrir", "El mapa parte donde estás", prefs.centrarAlAbrir) {
            prefs.centrarAlAbrir = it
        }
        hoja.interruptor("Sonido en los avisos", "Tono corto cuando tu colectivo llega. Sin sonido queda la vibración", prefs.sonidoAvisos) {
            prefs.sonidoAvisos = it
        }
        hoja.interruptor("Mostrar el recorrido de regreso", "Línea punteada oscura en el mapa", prefs.mostrarRegreso) {
            prefs.mostrarRegreso = it
        }
        hoja.seccion("Permisos")
        hoja.fila(
            "Ubicación",
            if (tienePermisoUbicacion()) "Permitida: el mapa usa la ubicación real del teléfono" else "Sin permiso: toca para activarla",
            icono = R.drawable.ic_location_pin
        ) { abrirAjustesDeLaApp() }
        hoja.seccion("Servidor")
        val estadoServidor = hoja.fila("Servidor ${ServerConfig.DIRECCION}", "Comprobando conexión...", icono = R.drawable.ic_circle_dot)
        hoja.seccion("Tus datos")
        hoja.fila("Borrar mi historial de este teléfono", "Se olvidan tus viajes y avisos. La próxima vez entras como pasajero nuevo.") {
            AlertDialog.Builder(this)
                .setTitle("Borrar historial")
                .setMessage("Tus viajes dejarán de verse en este teléfono. ¿Continuar?")
                .setPositiveButton("Borrar") { _, _ ->
                    PassengerSession.borrar(this)
                    prefs.ultimoAvisoVisto = ""
                    hoja.cerrar()
                    mostrarToast("Historial borrado")
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
        hoja.texto("CONATACOCH · Confederación Nacional de Taxis Colectivos de Chile · app versión ${versionDeLaApp()}", tamano = 12f)
        hoja.mostrar()

        lifecycleScope.launch {
            val texto = when (val r = safeApiCall { RetrofitClient.apiService.estadoServidor() }) {
                is ApiResult.Success -> {
                    val version = r.data?.version
                    if (version == null || (version.substringBefore('.').toIntOrNull() ?: 0) < VERSION_MINIMA_SERVIDOR) {
                        "Conectado, pero con una versión anterior del backend (${version ?: "sin versión"}). Actualízalo en AWS."
                    } else {
                        "Conectado · backend versión $version"
                    }
                }
                is ApiResult.Failure -> "Sin conexión: ${r.message}"
            }
            reemplazarDetalle(estadoServidor, texto)
        }
    }

    /** Cambia la segunda línea de una fila de la Hoja (la que muestra el estado). */
    private fun reemplazarDetalle(fila: View, texto: String) {
        val textos = mutableListOf<TextView>()
        fun recorrer(v: View) {
            if (v is TextView) textos.add(v)
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) recorrer(v.getChildAt(i))
        }
        recorrer(fila)
        textos.getOrNull(1)?.text = texto
    }

    private fun versionDeLaApp(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
    } catch (e: Exception) {
        "1.0"
    }

    private fun mostrarAyuda() {
        val hoja = Hoja(this).titulo("Ayuda y soporte", "Preguntas frecuentes y contacto con la central")
        hoja.seccion("¿Cómo encuentro mi colectivo?")
        hoja.texto(
            "Escribe el número de línea, una calle, tu comuna o el lugar a donde vas (por ejemplo \"Plaza de Maipú\") y toca la lupa. " +
                "Con el buscador vacío, la lupa te muestra los colectivos que pasan cerca de ti."
        )
        hoja.seccion("¿Cómo reservo?")
        hoja.texto(
            "Elige la ruta, toca \"Reservar colectivo\" y elige RutPay o efectivo. Un conductor de esa línea recibe tu reserva " +
                "y, cuando la acepta, ves su patente."
        )
        hoja.seccion("¿Qué significan los colores del mapa?")
        hoja.texto(
            "La línea verde es el recorrido de ida y la punteada oscura el de regreso, dibujados sobre las calles reales del " +
                "registro del Ministerio de Transportes. A es el inicio y B el final. El círculo negro con número es un colectivo " +
                "y el número son sus asientos libres."
        )
        hoja.seccion("Escríbenos")
        val mensaje = hoja.campo("Cuéntanos qué pasó", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, lineas = 3, maximo = 500)
        val contacto = hoja.campo("Tu teléfono o correo (opcional)", "", InputType.TYPE_CLASS_TEXT, maximo = 120)
        hoja.boton("Enviar a la central") { boton ->
            val texto = mensaje.text?.toString()?.trim().orEmpty()
            if (texto.length < 10) {
                mensaje.error = "Escribe al menos 10 caracteres"
                return@boton
            }
            boton.isEnabled = false
            lifecycleScope.launch {
                val cuerpo = SoporteRequest(texto, contacto.text?.toString()?.trim()?.takeIf { it.isNotEmpty() })
                when (val r = conSesion { RetrofitClient.passengerApi.enviarSoporte(cuerpo) }) {
                    is ApiResult.Success -> {
                        mostrarToast(r.data?.message ?: "Mensaje enviado", largo = true)
                        hoja.cerrar()
                    }
                    is ApiResult.Failure -> {
                        mostrarToast(r.message, largo = true)
                        boton.isEnabled = true
                    }
                    null -> {
                        mostrarToast("Sin conexión con el servidor.", largo = true)
                        boton.isEnabled = true
                    }
                }
            }
        }
        hoja.mostrar()
    }

    private fun mostrarAvisos() {
        val hoja = Hoja(this).titulo("Avisos", "De la central y de tus reservas (últimos 7 días)")
        val estado = hoja.texto("Cargando...")
        val lista = hoja.en(hoja.contenedor())
        hoja.mostrar()
        lifecycleScope.launch {
            when (val r = conSesion { RetrofitClient.passengerApi.avisos() }) {
                is ApiResult.Success -> {
                    val avisos = r.data.orEmpty()
                    estado.text = if (avisos.isEmpty()) "No tienes avisos." else ""
                    estado.visibility = if (avisos.isEmpty()) View.VISIBLE else View.GONE
                    avisos.forEach { a: AvisoPasajeroDto ->
                        lista.fila(
                            titulo = a.titulo,
                            detalle = "${a.mensaje}\n${Formato.fechaHora(a.fecha)}",
                            icono = if (a.tipo == "central") R.drawable.ic_bell else R.drawable.ic_navigation
                        )
                    }
                    avisos.firstOrNull()?.let { prefs.ultimoAvisoVisto = it.id }
                    vPuntoAvisos.visibility = View.GONE
                }
                is ApiResult.Failure -> estado.text = r.message
                null -> estado.text = "Sin conexión con el servidor."
            }
        }
    }

    private suspend fun revisarAvisosNuevos() {
        val r = conSesion { RetrofitClient.passengerApi.avisos() }
        if (r is ApiResult.Success) {
            val primero = r.data.orEmpty().firstOrNull()
            vPuntoAvisos.visibility = if (primero != null && primero.id != prefs.ultimoAvisoVisto) View.VISIBLE else View.GONE
        }
    }

    /** Si el backend de AWS es más antiguo que esta app, se avisa una vez (las búsquedas nuevas no funcionarían). */
    private suspend fun revisarVersionDelServidor() {
        val r = safeApiCall { RetrofitClient.apiService.estadoServidor() }
        if (r !is ApiResult.Success) return
        val mayor = r.data?.version?.substringBefore('.')?.toIntOrNull() ?: 0
        if (mayor < VERSION_MINIMA_SERVIDOR && !isFinishing) {
            AlertDialog.Builder(this)
                .setTitle("Servidor desactualizado")
                .setMessage(
                    "El servidor ${ServerConfig.DIRECCION} tiene una versión anterior del backend. El buscador, los recorridos " +
                        "reales y el botón de pánico necesitan la versión nueva: súbela a AWS y reinicia el servicio " +
                        "(guía de AWS, sección Mantención)."
                )
                .setPositiveButton("Entendido", null)
                .show()
        }
    }

    // =====================================================================================
    // Cuenta opcional del pasajero (entrega final): incógnito por defecto, cuenta para guardar los viajes
    // =====================================================================================

    /** Lee si el pasajero navega de incógnito o con cuenta y lo muestra en la tarjeta del menú. */
    private fun actualizarCuenta() {
        lifecycleScope.launch {
            val c = (conSesion { RetrofitClient.passengerApi.cuenta() } as? ApiResult.Success)?.data ?: return@launch
            cuenta = c
            findViewById<TextView>(R.id.tvPerfilTitulo).text =
                if (c.registrado) "Hola, ${c.nombre.orEmpty().substringBefore(' ')}" else "De incógnito"
            val viajes = if (c.viajes == 1) "1 viaje" else "${c.viajes} viajes"
            tvPerfilDetalle.text = if (c.registrado) "$viajes · en tu cuenta" else "$viajes · sin cuenta"
        }
    }

    private fun viajeEnCurso(): Boolean = reserva?.let { RutaLogica.reservaAbierta(it.estado) } == true

    private fun mostrarCuenta() {
        val c = cuenta
        val hoja = Hoja(this)
        if (c?.registrado == true) {
            hoja.titulo("Tu cuenta", "${c.nombre} · ${c.correo}")
            hoja.texto("Tus viajes quedan guardados en tu cuenta: los ves en cualquier teléfono donde entres con tu correo.")
            hoja.espacio()
            hoja.boton("Ver mis viajes") { hoja.cerrar(); mostrarMisViajes() }
            hoja.boton("Cerrar sesión y volver a incógnito", Hoja.Estilo.SECUNDARIO) { hoja.cerrar(); cerrarSesionPasajero() }
            hoja.boton("Eliminar mi cuenta y mis datos", Hoja.Estilo.PELIGRO) { hoja.cerrar(); confirmarEliminarCuenta(registrado = true) }
        } else {
            hoja.titulo("Navegas de incógnito", "Para usar la app no pedimos tu nombre, correo ni teléfono")
            hoja.texto("Tus viajes quedan solo en este teléfono. Si quieres, crea una cuenta: tus viajes se guardan y los " +
                "ves desde cualquier teléfono. Es opcional.")
            hoja.espacio()
            hoja.boton("Crear cuenta para guardar mis viajes") { hoja.cerrar(); mostrarCrearCuenta() }
            hoja.boton("Ya tengo cuenta: iniciar sesión", Hoja.Estilo.SECUNDARIO) { hoja.cerrar(); mostrarIniciarSesion() }
            hoja.boton("Ver mis viajes", Hoja.Estilo.SECUNDARIO) { hoja.cerrar(); mostrarMisViajes() }
            hoja.boton("Borrar mis datos de este teléfono", Hoja.Estilo.PELIGRO) { hoja.cerrar(); confirmarEliminarCuenta(registrado = false) }
        }
        hoja.mostrar()
    }

    private fun mostrarCrearCuenta() {
        val hoja = Hoja(this).titulo("Crear cuenta", "Los viajes que hiciste en este teléfono pasan a tu cuenta")
        val nombre = hoja.campo("Nombre", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, maximo = 100)
        val correo = hoja.campo("Correo", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, maximo = 100)
        val clave = hoja.campo("Contraseña (8 o más, con letras y números)", "",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, maximo = 72)
        val error = hoja.error()
        hoja.texto("Solo guardamos tu nombre, tu correo y tus viajes, para mostrarte tu historial. La contraseña se guarda " +
            "cifrada. Puedes eliminar tu cuenta cuando quieras desde este mismo menú.", tamano = 12.5f)
        hoja.boton("Crear cuenta") { boton ->
            val n = nombre.text?.toString().orEmpty().trim()
            val co = correo.text?.toString().orEmpty().trim()
            val cl = clave.text?.toString().orEmpty()
            RutaLogica.problemaCuenta(n, co, cl)?.let {
                error.text = it
                error.visibility = View.VISIBLE
                return@boton
            }
            boton.isEnabled = false
            lifecycleScope.launch {
                when (val r = conSesion { RetrofitClient.passengerApi.crearCuenta(CrearCuentaRequest(n, co, cl)) }) {
                    is ApiResult.Success -> {
                        PassengerSession.guardar(this@MapActivity, r.data?.token)
                        hoja.cerrar()
                        mostrarToast("Cuenta creada. Tus viajes quedan guardados.")
                        actualizarCuenta()
                    }
                    is ApiResult.Failure -> {
                        error.text = r.message
                        error.visibility = View.VISIBLE
                        boton.isEnabled = true
                    }
                    null -> {
                        error.text = "Sin conexión con el servidor."
                        error.visibility = View.VISIBLE
                        boton.isEnabled = true
                    }
                }
            }
        }
        hoja.mostrar()
    }

    private fun mostrarIniciarSesion() {
        if (viajeEnCurso()) {
            mostrarToast("Termina o cancela tu viaje en curso antes de cambiar de cuenta.", largo = true)
            return
        }
        val hoja = Hoja(this).titulo("Iniciar sesión", "Entra con tu correo para ver los viajes guardados en tu cuenta")
        val correo = hoja.campo("Correo", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, maximo = 100)
        val clave = hoja.campo("Contraseña", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, maximo = 72)
        val error = hoja.error()
        hoja.texto("Los viajes que hiciste de incógnito en este teléfono quedan aparte.", tamano = 12.5f)
        hoja.boton("Entrar") { boton ->
            val co = correo.text?.toString().orEmpty().trim()
            val cl = clave.text?.toString().orEmpty()
            if (co.isEmpty() || cl.isEmpty()) {
                error.text = "Ingresa tu correo y contraseña."
                error.visibility = View.VISIBLE
                return@boton
            }
            boton.isEnabled = false
            lifecycleScope.launch {
                when (val r = safeApiCall { RetrofitClient.apiService.loginPassenger(LoginRequest(co, cl)) }) {
                    is ApiResult.Success -> {
                        PassengerSession.guardar(this@MapActivity, r.data?.token)
                        reserva = null
                        hoja.cerrar()
                        mostrarToast("Hola, ${r.data?.user?.displayName?.substringBefore(' ') ?: "de nuevo"}")
                        actualizarCuenta()
                    }
                    is ApiResult.Failure -> {
                        error.text = r.message
                        error.visibility = View.VISIBLE
                        boton.isEnabled = true
                    }
                }
            }
        }
        hoja.mostrar()
    }

    /** Vuelve a incógnito en este teléfono; los viajes siguen en la cuenta. */
    private fun cerrarSesionPasajero() {
        if (viajeEnCurso()) {
            mostrarToast("Termina o cancela tu viaje en curso antes de cerrar sesión.", largo = true)
            return
        }
        PassengerSession.borrar(this)
        cuenta = null
        reserva = null
        lifecycleScope.launch {
            asegurarSesion()
            actualizarCuenta()
        }
        mostrarToast("Volviste a incógnito. Tus viajes siguen guardados en tu cuenta.", largo = true)
    }

    private fun confirmarEliminarCuenta(registrado: Boolean) {
        val texto = if (registrado) {
            "Se borran tu nombre, tu correo y tu contraseña, y tus viajes quedan sin datos personales. No se puede deshacer."
        } else {
            "Se borra tu historial de viajes de este teléfono y quedan sin datos que te identifiquen. No se puede deshacer."
        }
        AlertDialog.Builder(this)
            .setTitle(if (registrado) "¿Eliminar tu cuenta?" else "¿Borrar tus datos?")
            .setMessage(texto)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton(if (registrado) "Eliminar cuenta" else "Borrar") { _, _ ->
                lifecycleScope.launch {
                    when (val r = conSesion { RetrofitClient.passengerApi.eliminarCuenta() }) {
                        is ApiResult.Success -> {
                            PassengerSession.borrar(this@MapActivity)
                            cuenta = null
                            reserva = null
                            asegurarSesion()
                            actualizarCuenta()
                            mostrarToast(r.data?.message ?: "Tus datos se eliminaron.", largo = true)
                        }
                        is ApiResult.Failure -> mostrarToast(r.message, largo = true)
                        null -> mostrarToast("Sin conexión con el servidor.")
                    }
                }
            }
            .show()
    }

    // =====================================================================================
    // Sesión y utilidades
    // =====================================================================================

    /** Crea el pasajero anónimo en el servidor si aún no hay sesión. true si hay sesión. */
    private suspend fun asegurarSesion(): Boolean {
        if (PassengerSession.isLoggedIn) return true
        return when (val resultado = safeApiCall { RetrofitClient.apiService.createAnonymousPassenger() }) {
            is ApiResult.Success -> {
                PassengerSession.guardar(this, resultado.data?.token)
                PassengerSession.isLoggedIn
            }
            is ApiResult.Failure -> false
        }
    }

    /**
     * Ejecuta una llamada del pasajero. Si el servidor ya no reconoce la sesión (venció a los 7 días o se borró),
     * crea otra y reintenta una vez. Devuelve null si no hay conexión para crear la sesión.
     */
    private suspend fun <T> conSesion(llamada: suspend () -> retrofit2.Response<T>): ApiResult<T>? {
        if (!asegurarSesion()) return null
        var resultado = safeApiCall { llamada() }
        if (resultado is ApiResult.Failure && resultado.code == 401) {
            PassengerSession.borrar(this)
            if (!asegurarSesion()) return null
            resultado = safeApiCall { llamada() }
        }
        return resultado
    }

    private fun ocultarTeclado() {
        val teclado = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        teclado.hideSoftInputFromWindow(etBuscarRuta.windowToken, 0)
        etBuscarRuta.clearFocus()
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

    private fun mostrarToast(texto: String, largo: Boolean = false) {
        Toast.makeText(this, texto, if (largo) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    companion object {
        private val SANTIAGO = LatLng(-33.4489, -70.6693)
        private const val INTERVALO_COLECTIVOS_MS = 5_000L
        private const val INTERVALO_RESERVA_MS = 4_000L
        private const val INTERVALO_TRAZADO_MS = 4_000L
        private const val MAX_ESPERAS_TRAZADO = 30
        private const val EDAD_MAXIMA_UBICACION_MS = 2 * 60 * 1000L
        private const val VERSION_MINIMA_SERVIDOR = 3
    }
}
