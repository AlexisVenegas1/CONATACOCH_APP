package com.example.conatacochapp

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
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
import com.example.conatacochapp.data.local.Preferencias
import com.example.conatacochapp.data.local.SecureTokenStore
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.AutoConductorDto
import com.example.conatacochapp.data.network.AvisoCentralRequest
import com.example.conatacochapp.data.network.CambioClaveRequest
import com.example.conatacochapp.data.network.ConductorFichaDto
import com.example.conatacochapp.data.network.DriverAlertDto
import com.example.conatacochapp.data.network.DriverSession
import com.example.conatacochapp.data.network.FinViajeRequest
import com.example.conatacochapp.data.network.PanicRequest
import com.example.conatacochapp.data.network.PeriodoGananciasDto
import com.example.conatacochapp.data.network.RechazoRequest
import com.example.conatacochapp.data.network.ReservaConductorDto
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.RutaDetalleDto
import com.example.conatacochapp.data.network.ServerConfig
import com.example.conatacochapp.data.network.TurnoDto
import com.example.conatacochapp.data.network.TurnoRequest
import com.example.conatacochapp.data.network.ViajeAccionResponse
import com.example.conatacochapp.data.network.ViajeActivoDto
import com.example.conatacochapp.data.network.ZonaDto
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ruta.RutaLogica
import com.example.conatacochapp.ui.admin.AdminFormat
import com.example.conatacochapp.ui.comun.Alerta
import com.example.conatacochapp.ui.comun.Formato
import com.example.conatacochapp.ui.comun.Hoja
import com.example.conatacochapp.ui.conductor.AvisoReserva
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
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Panel del conductor: mapa con el recorrido real de su línea, su posición, los pasajeros que esperan,
 * asientos libres, botón de pánico, avisos a la central, historial, ganancias y documentos.
 */
class DriverActivity : AppCompatActivity(), OnMapReadyCallback {

    private var googleMap: GoogleMap? = null
    private val lineasRuta = mutableListOf<Polyline>()
    private val marcadoresPasajeros = mutableListOf<Marker>()
    private var marcadorPropio: Marker? = null
    private var limitesRuta: LatLngBounds? = null
    private var camaraSeguirPrimeraVez = true

    private lateinit var prefs: Preferencias

    // Vistas de UI
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var tvAsientosCantidad: TextView
    private lateinit var tvEstadoConductor: TextView
    private lateinit var tvTituloJornada: TextView
    private lateinit var tvEstadoRuta: TextView
    private lateinit var tvSubSeguridad: TextView
    private lateinit var tvSubHistorial: TextView
    private lateinit var tvSubZona: TextView
    private lateinit var tvSubGanancias: TextView
    private lateinit var tvColectivosLinea: TextView
    private lateinit var tvPatenteTurno: TextView
    private lateinit var tvAutoTurno: TextView
    private lateinit var tvAutoTurnoSub: TextView
    private lateinit var tvCodigoTurno: TextView
    private lateinit var cajaCodigoTurno: View

    private lateinit var tracker: DriverTracker
    private var cantidadAsientos = 3
    private var permisoSolicitado = false
    private var ficha: ConductorFichaDto? = null
    private var miRuta: RutaDetalleDto? = null
    private var zona: ZonaDto? = null

    // Turno: el auto con que sale hoy (puede manejar distintos autos de su línea) y el código de seguridad
    private var turno: TurnoDto? = null
    private var hojaAuto: Hoja? = null
    private var revisandoTurno = false

    // Alertas del administrador (RF003)
    private val alertasMostradas = mutableSetOf<Int>()
    private var dialogoAlerta: AlertDialog? = null

    // Botón de pánico
    private lateinit var btnPanico: MaterialCardView
    private lateinit var tvPanicoTitulo: TextView
    private lateinit var tvPanicoSub: TextView
    private var jobConteoPanico: Job? = null
    private var enviandoPanico = false       // se está enviando la alerta a la central
    private var panicoActivo = false         // la central tiene una alerta activa de este conductor
    private var versionPanico = 0            // sube con cada cambio local, para descartar consultas viejas
    private var dialogoPanico: AlertDialog? = null
    private var ultimaPosicion: LatLng? = null

    // Reservas de pasajeros para la línea de este conductor (aviso a pantalla completa)
    private val reservasMostradas = mutableSetOf<Int>()
    private lateinit var aviso: AvisoReserva

    // Viajes en curso ("Tu pasajero")
    private var viajes: List<ViajeActivoDto> = emptyList()
    private val respuestasVistas = mutableMapOf<Int, String?>()
    private val marcadoresTusPasajeros = mutableListOf<Marker>()
    private var accionEnCurso = false

    private val solicitarPermisoUbicacion = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        if (permisos.values.any { it }) {
            prepararTurno()
        } else {
            actualizarEstado("Sin permiso de ubicación")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sin sesión validada por el servidor no hay panel de conductor.
        if (!DriverSession.isLoggedIn) {
            volverAlLogin(null)
            return
        }

        setContentView(R.layout.activity_driver)
        prefs = Preferencias(this)
        aplicarPantallaEncendida()

        tracker = DriverTracker(
            context = applicationContext,
            scope = lifecycleScope,
            alSesionInvalida = { mensaje -> cerrarSesion(mensaje, avisarAlServidor = false) },
            alAsientosDelServidor = { n -> ponerAsientos(n) },
            alSinTurno = { mensaje ->
                mostrarSinTurno()
                toast(mensaje, largo = true)
                mostrarEleccionAuto()
            },
            alCambiarEstado = { texto -> actualizarEstado(texto) },
            alNuevaPosicion = { lat, lng -> moverMarcadorPropio(lat, lng) }
        )

        aviso = AvisoReserva(this, prefs.vibrarReservas) { reserva, aceptar -> responderAviso(reserva, aceptar) }
        inicializarUI()

        (supportFragmentManager.findFragmentById(R.id.mapConductor) as? SupportMapFragment)?.getMapAsync(this)

        // Alertas de la central, estado del pánico y reservas: cada 10 segundos mientras la pantalla está visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    revisarEstadoPanico()
                    revisarAlertas()
                    revisarReservas()
                    delay(INTERVALO_ALERTAS_MS)
                }
            }
        }
        // Tu pasajero: cada 4 segundos, para ver su respuesta apenas contesta.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    actualizarViajes()
                    delay(INTERVALO_VIAJES_MS)
                }
            }
        }
        // Ficha, zona de demanda y resumen del día (tarjetas): cada 30 segundos.
        lifecycleScope.launch {
            cargarFicha()
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    actualizarTarjetas()
                    delay(INTERVALO_TARJETAS_MS)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!::tracker.isInitialized) return

        if (tracker.tienePermiso()) {
            prepararTurno()
        } else if (!permisoSolicitado) {
            permisoSolicitado = true
            solicitarPermisoUbicacion.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    override fun onStop() {
        super.onStop()
        if (::tracker.isInitialized) tracker.detener()
    }

    private fun inicializarUI() {
        drawerLayout = findViewById(R.id.drawerLayoutConductor)
        tvAsientosCantidad = findViewById(R.id.tvAsientosCantidad)
        tvEstadoConductor = findViewById(R.id.tvEstadoConductor)
        tvTituloJornada = findViewById(R.id.tvTituloJornada)
        tvEstadoRuta = findViewById(R.id.tvEstadoRutaConductor)
        tvSubSeguridad = findViewById(R.id.tvSubSeguridad)
        tvSubHistorial = findViewById(R.id.tvSubHistorial)
        tvSubZona = findViewById(R.id.tvSubZona)
        tvSubGanancias = findViewById(R.id.tvSubGanancias)
        tvColectivosLinea = findViewById(R.id.tvColectivosLinea)
        tvPatenteTurno = findViewById(R.id.tvPatenteTurno)
        tvAutoTurno = findViewById(R.id.tvAutoTurno)
        tvAutoTurnoSub = findViewById(R.id.tvAutoTurnoSub)
        tvCodigoTurno = findViewById(R.id.tvCodigoTurno)
        cajaCodigoTurno = findViewById(R.id.cajaCodigoTurno)
        findViewById<View>(R.id.cardAutoTurno).setOnClickListener {
            if (turno != null) mostrarOpcionesTurno() else prepararTurno()
        }
        btnPanico = findViewById(R.id.btnPanico)
        tvPanicoTitulo = findViewById(R.id.tvPanicoTitulo)
        tvPanicoSub = findViewById(R.id.tvPanicoSub)

        // Nombre e iniciales del conductor que inició sesión
        val nombreConductor = DriverSession.nombre ?: intent.getStringExtra("NOMBRE_CONDUCTOR") ?: "Conductor"
        mostrarNombre(nombreConductor)
        actualizarAsientosEnPantalla()

        // Menú Hamburguesa
        findViewById<MaterialCardView>(R.id.btnMenuHamburguesaConductor).setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }
        findViewById<MaterialCardView>(R.id.btnCerrarDrawerConductor).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
        }

        // Botón de ubicación: centra el mapa en el vehículo (o muestra la ruta completa si aún no hay GPS)
        findViewById<MaterialCardView>(R.id.btnNavegacionConductor).setOnClickListener {
            val posicion = marcadorPropio?.position
            val limites = limitesRuta
            when {
                posicion != null -> googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(posicion, 15.5f))
                limites != null -> googleMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(limites, 80))
                else -> toast("Aún no hay señal GPS.")
            }
        }

        // Stepper de Asientos Disponibles (Ley No Chat: botones grandes de un solo toque)
        findViewById<MaterialCardView>(R.id.btnRestarAsiento).setOnClickListener {
            if (cantidadAsientos > 0) {
                cantidadAsientos--
                actualizarAsientosUI()
            }
        }
        findViewById<MaterialCardView>(R.id.btnSumarAsiento).setOnClickListener {
            if (cantidadAsientos < 4) {
                cantidadAsientos++
                actualizarAsientosUI()
            }
        }

        // Avisos a la central: un toque, sin escribir
        findViewById<MaterialCardView>(R.id.btnPushToTalk).setOnClickListener { mostrarAvisosACentral() }

        // BOTÓN DE PÁNICO: un toque abre una cuenta regresiva de 5 segundos (para cancelar un toque por error);
        // mantenerlo presionado envía la alerta de inmediato. Con la alerta activa, un toque permite cancelarla.
        btnPanico.setOnClickListener {
            when {
                enviandoPanico -> Unit
                panicoActivo -> preguntarCancelarPanico()
                else -> confirmarPanicoConCuentaRegresiva()
            }
        }
        btnPanico.setOnLongClickListener {
            if (!panicoActivo && !enviandoPanico) {
                btnPanico.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                dialogoPanico?.dismiss()
                jobConteoPanico?.cancel()
                lifecycleScope.launch { enviarPanico() }
            } else if (panicoActivo) {
                preguntarCancelarPanico()
            }
            true
        }

        // Tarjetas del menú arrastrable
        findViewById<View>(R.id.cardSeguridadConductor).setOnClickListener { mostrarSeguridad() }
        findViewById<View>(R.id.cardHistorialConductor).setOnClickListener { mostrarHistorial() }
        findViewById<View>(R.id.cardZonaActivaConductor).setOnClickListener { mostrarZona() }
        findViewById<View>(R.id.cardGananciasConductor).setOnClickListener { mostrarGanancias() }

        // Opciones del menú lateral
        fun alMenu(id: Int, accion: () -> Unit) = findViewById<View>(id).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            accion()
        }
        alMenu(R.id.btnMenuInicioConductor) {}
        alMenu(R.id.btnMenuTusViajesConductor) { mostrarHistorial() }
        alMenu(R.id.btnMenuGananciasConductor) { mostrarGanancias() }
        alMenu(R.id.btnMenuDocumentosConductor) { mostrarDocumentos() }
        alMenu(R.id.btnMenuConfiguracionConductor) { mostrarConfiguracion() }
        alMenu(R.id.btnMenuCerrarSesionConductor) { cerrarSesion("Sesión cerrada", avisarAlServidor = true) }
    }

    private fun mostrarNombre(nombre: String) {
        findViewById<TextView>(R.id.tvNombreConductor)?.text = nombre
        val partes = nombre.trim().split(" ").filter { it.isNotBlank() }
        findViewById<TextView>(R.id.tvInsigniaIniciales)?.text = when {
            partes.size >= 2 -> "${partes[0].first().uppercaseChar()}${partes[1].first().uppercaseChar()}"
            partes.isNotEmpty() -> partes[0].take(2).uppercase()
            else -> "?"
        }
    }

    private fun aplicarPantallaEncendida() {
        if (prefs.pantallaEncendida) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /** Asientos con su color: 4 y 3 verde, 2 y 1 amarillo, 0 rojo con LLENO. */
    private fun actualizarAsientosEnPantalla() {
        tvAsientosCantidad.text = RutaLogica.textoAsientos(cantidadAsientos)
        tvAsientosCantidad.textSize = if (cantidadAsientos <= 0) 17f else 24f
        tvAsientosCantidad.setTextColor(Color.parseColor(RutaLogica.colorAsientos(cantidadAsientos)))
        marcadorPropio?.setIcon(Marcadores.colectivo(this, cantidadAsientos))
    }

    /** El conductor cambió los asientos a mano: se envían al servidor con la próxima posición. */
    private fun actualizarAsientosUI() {
        actualizarAsientosEnPantalla()
        if (::tracker.isInitialized) tracker.asientosPorEnviar = cantidadAsientos
        toast(if (cantidadAsientos <= 0) "Colectivo lleno" else "Asientos disponibles: $cantidadAsientos")
    }

    /** Asientos según el servidor (aceptar una reserva los descuenta, terminar el viaje los devuelve). */
    private fun ponerAsientos(n: Int?) {
        if (n == null || n !in 0..4 || n == cantidadAsientos) return
        if (::tracker.isInitialized && tracker.asientosPorEnviar != null) return
        cantidadAsientos = n
        actualizarAsientosEnPantalla()
    }

    private fun actualizarEstado(texto: String) {
        if (::tvEstadoConductor.isInitialized) tvEstadoConductor.text = texto
    }

    // =====================================================================================
    // Turno: con qué auto sale hoy y código de seguridad
    // =====================================================================================

    /**
     * Antes de transmitir la ubicación el conductor debe tener un turno abierto con el auto que maneja hoy
     * (en los sindicatos un conductor maneja distintos autos de su línea). Si ya tiene uno, sigue con ese.
     */
    private fun prepararTurno() {
        if (!tracker.tienePermiso()) {
            actualizarEstado("Sin permiso de ubicación")
            return
        }
        if (revisandoTurno) return
        revisandoTurno = true
        lifecycleScope.launch {
            val r = safeApiCall { RetrofitClient.driverApi.turnoActual() }
            revisandoTurno = false
            when (r) {
                is ApiResult.Success -> {
                    val t = r.data?.turno
                    if (t != null) {
                        aplicarTurno(t)
                        tracker.iniciar()
                    } else {
                        mostrarSinTurno()
                        mostrarEleccionAuto()
                    }
                }
                is ApiResult.Failure -> when (r.code) {
                    401, 403 -> cerrarSesion(r.message, avisarAlServidor = false)
                    // Servidor anterior, sin turnos: el turno se abre solo con la primera ubicación.
                    404 -> tracker.iniciar()
                    else -> {
                        mostrarSinTurno()
                        actualizarEstado("Sin conexión con la central")
                        tvAutoTurnoSub.text = "Sin conexión. Toca para reintentar."
                    }
                }
            }
        }
    }

    private fun textoAuto(t: TurnoDto): String? =
        listOfNotNull(t.marca, t.modelo).joinToString(" ").takeIf { it.isNotBlank() }

    private fun aplicarTurno(t: TurnoDto) {
        turno = t
        tvPatenteTurno.text = t.patente?.let { AdminFormat.patenteLegible(it) } ?: "······"
        tvAutoTurno.text = textoAuto(t) ?: if (t.patente == null) "Auto no registrado aún" else "Tu auto de hoy"
        tvAutoTurnoSub.text = "En turno · toca para cambiar de auto"
        tvCodigoTurno.text = t.codigo_seguridad ?: "----"
        cajaCodigoTurno.visibility = View.VISIBLE
        t.asientos_disponibles?.let {
            if (it in 0..4) {
                cantidadAsientos = it
                actualizarAsientosEnPantalla()
            }
        }
        actualizarDetalleDrawer()
    }

    private fun mostrarSinTurno() {
        turno = null
        tvPatenteTurno.text = "······"
        tvAutoTurno.text = "Fuera de turno"
        tvAutoTurnoSub.text = "Toca para elegir tu auto e iniciar el turno"
        cajaCodigoTurno.visibility = View.GONE
        actualizarEstado("Fuera de turno")
        actualizarDetalleDrawer()
    }

    private fun actualizarDetalleDrawer() {
        val f = ficha
        val patente = turno?.patente ?: f?.patente
        findViewById<TextView>(R.id.tvDetalleConductorDrawer)?.text = listOfNotNull(
            f?.ruta?.let { RutaLogica.etiquetaCorta(it.nro_linea, it.folio) } ?: f?.linea?.let { "Línea $it" },
            patente?.let { "Patente ${AdminFormat.patenteLegible(it)}" }
        ).joinToString(" · ").ifBlank { "Conductor CONATACOCH" }
    }

    /** "¿Qué auto manejas hoy?": autos de su línea; los que usa otro o tienen documentos vencidos no se pueden elegir. */
    private fun mostrarEleccionAuto() {
        if (isFinishing || isDestroyed || hojaAuto?.dialogo?.isShowing == true) return
        if (turno == null) actualizarEstado("Elige tu auto para iniciar el turno")
        val hoja = Hoja(this).titulo(
            "¿Qué auto manejas hoy?",
            "Elige el auto de tu línea con el que sales a trabajar. El pasajero verá su patente y tu código de seguridad."
        )
        hojaAuto = hoja
        val etBuscar = hoja.campo("Buscar por patente", "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, maximo = 8)
        val error = hoja.error()
        val caja = hoja.contenedor()
        hoja.en(caja).texto("Cargando los autos de tu línea...")
        hoja.boton("Mi auto no está en la lista", Hoja.Estilo.SECUNDARIO) { confirmarAutoNoRegistrado(hoja, error) }
        hoja.dialogo.setOnDismissListener {
            hojaAuto = null
            if (turno == null) mostrarSinTurno()
        }
        hoja.mostrar()

        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.misAutos() }) {
                is ApiResult.Success -> {
                    val autos = r.data?.autos.orEmpty()
                    fun pintar() {
                        val filtro = etBuscar.text?.toString().orEmpty().uppercase().filter { it.isLetterOrDigit() }
                        caja.removeAllViews()
                        val h = hoja.en(caja)
                        val visibles = autos.filter { filtro.isEmpty() || it.patente.contains(filtro) }
                        when {
                            autos.isEmpty() -> h.texto("No hay autos registrados en tu línea. Pide a la central que los agregue, o usa \"Mi auto no está en la lista\".")
                            visibles.isEmpty() -> h.texto("Ningún auto de tu línea tiene esa patente.")
                        }
                        visibles.forEach { auto -> filaAuto(h, auto, hoja, error) }
                    }
                    pintar()
                    etBuscar.doAfterTextChanged { pintar() }
                }
                is ApiResult.Failure -> {
                    caja.removeAllViews()
                    hoja.en(caja).texto(r.message)
                    if (r.code == 401) cerrarSesion(r.message, avisarAlServidor = false)
                }
            }
        }
    }

    private fun filaAuto(h: Hoja, auto: AutoConductorDto, hoja: Hoja, error: TextView) {
        val actual = turno?.id_vehiculo == auto.id_vehiculo
        val rojo = ContextCompat.getColor(this, R.color.conatacoch_panico)
        val verde = ContextCompat.getColor(this, R.color.conatacoch_verde_oscuro)
        val (etiqueta, color) = when {
            actual -> "En uso" to verde
            auto.en_uso_por != null -> "Lo usa ${auto.en_uso_por}" to rojo
            auto.documentos_vencidos.isNotEmpty() -> "Documentos vencidos" to rojo
            auto.habitual -> "Tu auto" to verde
            auto.ultimo_uso != null -> "Lo usaste antes" to verde
            else -> null to verde
        }
        h.fila(
            AdminFormat.patenteLegible(auto.patente),
            listOfNotNull(
                listOfNotNull(auto.marca, auto.modelo).joinToString(" ").takeIf { it.isNotBlank() },
                auto.anio?.toString(),
                auto.combustible
            ).joinToString(" · "),
            derecha = etiqueta,
            icono = R.drawable.ic_navigation,
            colorDerecha = color,
            alTocar = {
                when {
                    actual -> hoja.cerrar()
                    !auto.disponible -> {
                        error.text = when {
                            auto.en_uso_por != null -> "Ese auto lo está usando ${auto.en_uso_por}. Elige otro."
                            else -> "No puedes salir con ese auto: tiene vencido ${auto.documentos_vencidos.joinToString(", ")}. Avisa a la central."
                        }
                        error.visibility = View.VISIBLE
                    }
                    else -> iniciarTurno(hoja, error, auto.id_vehiculo, sinAuto = false)
                }
            }
        )
    }

    private fun confirmarAutoNoRegistrado(hoja: Hoja, error: TextView) {
        AlertDialog.Builder(this)
            .setTitle("Auto no registrado")
            .setMessage(
                "Sales con un auto que aún no está en la flota de la app. El pasajero confirmará que eres tú con tu " +
                    "código de seguridad. Pide a la central que agregue el auto lo antes posible."
            )
            .setPositiveButton("Iniciar turno") { _, _ -> iniciarTurno(hoja, error, null, sinAuto = true) }
            .setNegativeButton("Volver", null)
            .show()
    }

    private fun iniciarTurno(hoja: Hoja, error: TextView, idVehiculo: Int?, sinAuto: Boolean) {
        error.visibility = View.GONE
        lifecycleScope.launch {
            val peticion = TurnoRequest(
                en_turno = true,
                id_vehiculo = idVehiculo,
                sin_auto = if (sinAuto) true else null,
                asientos_disponibles = cantidadAsientos
            )
            when (val r = safeApiCall { RetrofitClient.driverApi.setTurno(peticion) }) {
                is ApiResult.Success -> {
                    val t = r.data?.turno
                    if (t != null) aplicarTurno(t)
                    hoja.cerrar()
                    tracker.iniciar()
                    toast(t?.codigo_seguridad?.let { "Turno iniciado. Tu código de seguridad es $it." } ?: "Turno iniciado")
                }
                is ApiResult.Failure -> {
                    if (r.code == 401) {
                        cerrarSesion(r.message, avisarAlServidor = false)
                    } else {
                        // 409: auto ocupado o con documentos vencidos; 403: licencia vencida o cuenta inactiva.
                        error.text = r.message
                        error.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun mostrarOpcionesTurno() {
        val t = turno ?: return
        val hoja = Hoja(this).titulo("Tu turno", "Desde ${Formato.fechaHora(t.inicio)}")
        hoja.fila(
            t.patente?.let { "Patente ${AdminFormat.patenteLegible(it)}" } ?: "Auto no registrado aún",
            listOfNotNull(textoAuto(t), t.anio?.toString()).joinToString(" · ").ifBlank { null },
            icono = R.drawable.ic_navigation
        )
        hoja.seccion("Código de seguridad")
        hoja.texto(t.codigo_seguridad ?: "----", ContextCompat.getColor(this, R.color.conatacoch_verde_oscuro), 34f, negrita = true)
        hoja.texto("Cuando llegues, dile este código al pasajero: él ve el mismo número en su app y así sabe que eres su colectivo.")
        hoja.boton("Cambiar de auto") {
            hoja.cerrar()
            mostrarEleccionAuto()
        }
        hoja.boton("Terminar turno", Hoja.Estilo.SECUNDARIO) {
            hoja.cerrar()
            terminarTurno()
        }
        hoja.mostrar()
    }

    /** Cierre de turno: lo que hizo y cobró en este turno (la central ve lo mismo en sus reportes). */
    private fun mostrarCierreTurno(t: com.example.conatacochapp.data.network.ResumenTurnoDto) {
        val hoja = Hoja(this).titulo(
            "Turno terminado",
            listOfNotNull(
                t.patente?.let { "Auto ${AdminFormat.patenteLegible(it)}" },
                "${Formato.fechaHora(t.inicio)} a ${Formato.fechaHora(t.fin)}"
            ).joinToString(" · ")
        )
        hoja.cifras("Total cobrado" to Formato.pesos(t.total), "Viajes" to t.viajes.toString(), "Pasajeros" to t.pasajeros.toString())
        hoja.fila("Efectivo recibido", null, derecha = Formato.pesos(t.efectivo), icono = R.drawable.ic_wallet)
        hoja.fila("RutPay", null, derecha = Formato.pesos(t.rutpay), icono = R.drawable.ic_wallet)
        if (t.no_presentados > 0) hoja.fila("No se presentaron", null, derecha = t.no_presentados.toString(), icono = R.drawable.ic_person)
        if (t.efectivo_sin_confirmar > 0) {
            hoja.texto(
                "${t.efectivo_sin_confirmar} viaje(s) en efectivo terminaron sin confirmar el pago, así que no se suman.",
                ContextCompat.getColor(this, R.color.conatacoch_panico), 13f
            )
        }
        hoja.texto("Ya no apareces en el mapa. La central recibe este mismo cierre.", tamano = 12f)
        hoja.boton("Listo") { hoja.cerrar() }
        hoja.mostrar()
    }

    private fun terminarTurno() {
        tracker.detener()
        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.setTurno(TurnoRequest(en_turno = false)) }) {
                is ApiResult.Success -> {
                    mostrarSinTurno()
                    val resumen = r.data?.resumen
                    if (resumen != null) mostrarCierreTurno(resumen) else toast("Turno terminado. Ya no apareces en el mapa.")
                }
                is ApiResult.Failure -> {
                    if (r.code == 401 || r.code == 403) cerrarSesion(r.message, avisarAlServidor = false)
                    else {
                        toast(r.message, largo = true)
                        if (turno != null) tracker.iniciar()
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Mapa: recorrido real de la línea del conductor
    // =====================================================================================

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isMapToolbarEnabled = false
        MapaEstilo.aplicar(this, map)
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(ultimaPosicion ?: SANTIAGO, if (ultimaPosicion != null) 15f else 11f))
        ultimaPosicion?.let { moverMarcadorPropio(it.latitude, it.longitude) }
        miRuta?.let { dibujarMiRuta(it) }
        zona?.let { dibujarPasajeros(it) }
        lifecycleScope.launch { cargarMiRuta() }
    }

    /** Pide la ruta de la línea del conductor. Si el servidor la está calculando, vuelve a preguntar. */
    private suspend fun cargarMiRuta() {
        var intentos = 0
        while (true) {
            when (val r = safeApiCall { RetrofitClient.driverApi.miRuta() }) {
                is ApiResult.Success -> {
                    val ruta = r.data ?: return
                    miRuta = ruta
                    tvTituloJornada.text = "${RutaLogica.etiquetaColectivo(ruta.nro_linea, ruta.folio)}"
                    val nombre = RutaLogica.nombreDeRuta(ruta.nombre, ruta.folio)
                    if (!ruta.puntos.isNullOrEmpty()) {
                        dibujarMiRuta(ruta)
                        tvEstadoRuta.text = "$nombre · ${RutaLogica.textoTrazado(ruta.trazado_estado, ruta.trazado_fuente)}"
                        return
                    }
                    tvEstadoRuta.text = "$nombre · ${RutaLogica.textoTrazado(ruta.trazado_estado, ruta.trazado_fuente)}"
                    if (!RutaLogica.trazadoEnProceso(ruta.trazado_estado) || intentos >= 30) return
                }
                is ApiResult.Failure -> {
                    tvTituloJornada.text = "Listo para conducir"
                    tvEstadoRuta.text = if (r.code == 404) {
                        "No tienes una línea asignada. Pide a la central que registre tu línea (número de línea o folio) en tu ficha."
                    } else {
                        "No se pudo cargar tu ruta: ${r.message}"
                    }
                    return
                }
            }
            intentos++
            delay(4_000L)
        }
    }

    private fun dibujarMiRuta(ruta: RutaDetalleDto) {
        val map = googleMap ?: return
        lineasRuta.forEach { it.remove() }
        lineasRuta.clear()
        val ida = ruta.puntos.orEmpty().map { LatLng(it.lat, it.lng) }
        val regreso = ruta.puntos_regreso.orEmpty().map { LatLng(it.lat, it.lng) }
        if (ida.size < 2) return
        if (regreso.size >= 2) {
            lineasRuta.add(
                map.addPolyline(
                    PolylineOptions().addAll(regreso).color(ContextCompat.getColor(this, R.color.conatacoch_negro))
                        .width(7f).pattern(listOf(Dash(24f), Gap(14f))).jointType(JointType.ROUND).zIndex(0.5f)
                )
            )
        }
        lineasRuta.add(map.addPolyline(PolylineOptions().addAll(ida).color(Color.WHITE).width(16f).jointType(JointType.ROUND).zIndex(1f)))
        lineasRuta.add(
            map.addPolyline(
                PolylineOptions().addAll(ida).color(ContextCompat.getColor(this, R.color.conatacoch_verde))
                    .width(10f).jointType(JointType.ROUND).zIndex(2f)
            )
        )
        val limites = LatLngBounds.Builder()
        (ida + regreso).forEach { limites.include(it) }
        limitesRuta = limites.build()
        // Si todavía no hay GPS, se muestra la ruta completa
        if (marcadorPropio == null) {
            try {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(limitesRuta!!, 80))
            } catch (e: IllegalStateException) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(ida.first(), 13f))
            }
        }
    }

    /** Mueve el marcador del propio vehículo con la posición real del GPS. */
    private fun moverMarcadorPropio(lat: Double, lng: Double) {
        val posicion = LatLng(lat, lng)
        ultimaPosicion = posicion
        val map = googleMap ?: return
        val marcador = marcadorPropio
        if (marcador == null) {
            marcadorPropio = map.addMarker(
                MarkerOptions().position(posicion).title("Tu colectivo")
                    .icon(Marcadores.colectivo(this, cantidadAsientos)).anchor(0.5f, 0.5f).zIndex(5f)
            )
        } else {
            marcador.position = posicion
        }
        if (camaraSeguirPrimeraVez) {
            camaraSeguirPrimeraVez = false
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(posicion, 15f))
        }
    }

    private fun dibujarPasajeros(z: ZonaDto) {
        val map = googleMap ?: return
        marcadoresPasajeros.forEach { it.remove() }
        marcadoresPasajeros.clear()
        z.pendientes.forEach { p ->
            val lat = p.latitude ?: return@forEach
            val lng = p.longitude ?: return@forEach
            map.addMarker(
                MarkerOptions().position(LatLng(lat, lng)).title("Pasajero esperando")
                    .snippet(listOfNotNull(p.calle, RutaLogica.nombreMetodoPago(p.metodo_pago)).joinToString(" · "))
                    .icon(Marcadores.pasajero(this)).anchor(0.5f, 0.5f).zIndex(4f)
            )?.let { marcadoresPasajeros.add(it) }
        }
    }

    // =====================================================================================
    // Tarjetas con datos reales: seguridad, historial, zona y ganancias
    // =====================================================================================

    private suspend fun cargarFicha() {
        when (val r = safeApiCall { RetrofitClient.driverApi.me() }) {
            is ApiResult.Success -> r.data?.let { f ->
                ficha = f
                mostrarNombre(f.nombre.ifBlank { DriverSession.nombre ?: "Conductor" })
                actualizarDetalleDrawer()
                f.asientos_disponibles?.let {
                    if (it in 0..4) {
                        cantidadAsientos = it
                        actualizarAsientosEnPantalla()
                    }
                }
            }
            is ApiResult.Failure -> if (r.code == 401 || r.code == 403) cerrarSesion(r.message, avisarAlServidor = false)
        }
    }

    private suspend fun actualizarTarjetas() {
        (safeApiCall { RetrofitClient.driverApi.ganancias() } as? ApiResult.Success)?.data?.let { g ->
            tvSubGanancias.text = "${Formato.pesos(g.hoy.total)} hoy"
            tvSubHistorial.text = if (g.hoy.viajes == 1) "1 viaje hoy" else "${g.hoy.viajes} viajes hoy"
        }
        (safeApiCall { RetrofitClient.driverApi.zona() } as? ApiResult.Success)?.data?.let { z ->
            zona = z
            val n = z.pendientes.size
            tvSubZona.text = when {
                z.folio == null -> "Sin línea asignada"
                n == 0 -> "Sin pasajeros esperando"
                n == 1 -> "1 pasajero esperando"
                else -> "$n pasajeros esperando"
            }
            tvColectivosLinea.text = z.colectivos_en_servicio.toString()
            dibujarPasajeros(z)
        }
        tvSubSeguridad.text = if (panicoActivo) "Alerta ACTIVA" else "Pánico y emergencias"
    }

    private fun mostrarSeguridad() {
        val hoja = Hoja(this).titulo("Seguridad", "Tu botón de pánico está conectado con la central")
        hoja.cifras(
            "Alerta de pánico" to if (panicoActivo) "ACTIVA" else "No",
            "Central" to ServerConfig.DIRECCION.substringBefore(':')
        )
        if (panicoActivo) {
            hoja.boton("Cancelar alerta (falsa alarma)", Hoja.Estilo.SECUNDARIO) { hoja.cerrar(); preguntarCancelarPanico() }
        } else {
            hoja.boton("Enviar alerta de pánico", Hoja.Estilo.PELIGRO) { hoja.cerrar(); confirmarPanicoConCuentaRegresiva() }
        }
        hoja.texto("También puedes tocar el botón rojo SOS del mapa (o mantenerlo presionado para enviar al instante).", tamano = 12.5f)
        hoja.seccion("Emergencias")
        hoja.fila("Carabineros", "133", icono = R.drawable.ic_shield) { llamar("133") }
        hoja.fila("Ambulancia (SAMU)", "131", icono = R.drawable.ic_shield) { llamar("131") }
        hoja.fila("Bomberos", "132", icono = R.drawable.ic_shield) { llamar("132") }
        ficha?.fono_emergencia?.takeIf { it.isNotBlank() }?.let { tel ->
            hoja.fila("Mi contacto de emergencia", tel, icono = R.drawable.ic_person) { llamar(tel) }
        }
        hoja.seccion("Mis últimas alertas")
        val lista = hoja.en(hoja.contenedor())
        val estado = lista.texto("Cargando...")
        hoja.mostrar()
        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.historialPanico() }) {
                is ApiResult.Success -> {
                    val alertas = r.data.orEmpty()
                    estado.text = if (alertas.isEmpty()) "No has enviado alertas." else ""
                    estado.visibility = if (alertas.isEmpty()) View.VISIBLE else View.GONE
                    alertas.forEach { a ->
                        lista.fila(
                            "Alerta ${Formato.fechaHora(a.creada_en)}",
                            a.atendida_en?.let { "Cerrada ${Formato.fechaHora(it)}" },
                            derecha = when (a.estado) { "activa" -> "Activa"; "atendida" -> "Atendida"; else -> "Cancelada" },
                            colorDerecha = if (a.estado == "activa") ContextCompat.getColor(this@DriverActivity, R.color.conatacoch_panico)
                            else ContextCompat.getColor(this@DriverActivity, R.color.conatacoch_verde_oscuro)
                        )
                    }
                }
                is ApiResult.Failure -> estado.text = r.message
            }
        }
    }

    private fun mostrarHistorial() {
        val hoja = Hoja(this).titulo("Tus viajes", "Reservas que aceptaste")
        val estado = hoja.texto("Cargando...")
        val lista = hoja.en(hoja.contenedor())
        hoja.mostrar()
        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.historial() }) {
                is ApiResult.Success -> {
                    val viajes = r.data.orEmpty()
                    estado.text = if (viajes.isEmpty()) {
                        "Aún no tienes viajes. Cuando un pasajero de tu línea reserve, te llegará un aviso para aceptarlo."
                    } else {
                        "${viajes.size} viajes · los más recientes primero"
                    }
                    viajes.forEach { v ->
                        lista.fila(
                            titulo = "${RutaLogica.etiquetaCorta(v.nro_linea, v.folio)} · ${Formato.fechaHora(v.aceptada_en)}",
                            detalle = listOfNotNull(RutaLogica.nombreMetodoPago(v.metodo_pago), RutaLogica.nombreEstadoViaje(v.estado)).joinToString(" · "),
                            derecha = if (v.estado == "cancelada") "-" else Formato.pesos(v.tarifa)
                        )
                    }
                }
                is ApiResult.Failure -> estado.text = r.message
            }
        }
    }

    private fun mostrarGanancias() {
        val hoja = Hoja(this).titulo("Ganancias", "Pagos registrados: RutPay y el efectivo que confirmaste")
        val caja = hoja.contenedor()
        val estado = hoja.en(caja).texto("Cargando...")
        hoja.mostrar()
        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.ganancias() }) {
                is ApiResult.Success -> {
                    val g = r.data ?: return@launch
                    caja.removeAllViews()
                    val h = hoja.en(caja)
                    fun periodo(titulo: String, p: PeriodoGananciasDto) {
                        h.seccion(titulo)
                        h.cifras("Total" to Formato.pesos(p.total), "Viajes" to p.viajes.toString(), "RutPay" to Formato.pesos(p.rutpay))
                        h.texto("Efectivo recibido: ${Formato.pesos(p.efectivo ?: p.efectivo_estimado)} (${p.viajes_efectivo} viajes) · RutPay: ${p.viajes_rutpay} viajes", tamano = 12.5f)
                    }
                    periodo("Hoy", g.hoy)
                    periodo("Últimos 7 días", g.semana)
                    periodo("Últimos 30 días", g.mes)
                    h.texto(
                        "Tarifa de tu ruta: ${Formato.pesos(g.tarifa)} por pasajero. El efectivo se suma cuando confirmas que lo " +
                            "recibiste al terminar el viaje; RutPay se registra solo. La central ve los mismos totales.",
                        tamano = 12f
                    )
                }
                is ApiResult.Failure -> estado.text = r.message
            }
        }
    }

    private fun mostrarZona() {
        val hoja = Hoja(this).titulo("Zona activa", "Tu pasajero y quienes esperan en tu línea ahora")
        val caja = hoja.contenedor()
        hoja.en(caja).texto("Cargando...")
        hoja.mostrar()
        lifecycleScope.launch {
            val r = safeApiCall { RetrofitClient.driverApi.zona() }
            caja.removeAllViews()
            val h = hoja.en(caja)
            when (r) {
                is ApiResult.Success -> {
                    val z = r.data ?: return@launch
                    zona = z
                    dibujarPasajeros(z)
                    if (z.folio == null) {
                        h.texto("No tienes una línea asignada. Pide a la central que la registre en tu ficha.")
                        return@launch
                    }
                    h.cifras(
                        "Tu pasajero" to z.mis_pasajeros.size.toString(),
                        "Esperando" to z.pendientes.size.toString(),
                        "Colectivos" to z.colectivos_en_servicio.toString()
                    )
                    if (z.mis_pasajeros.isNotEmpty()) {
                        h.seccion("Tu pasajero")
                        z.mis_pasajeros.forEach { v ->
                            h.fila(
                                titulo = v.calle?.let { "Espera en $it" } ?: "Espera en su ubicación",
                                detalle = listOfNotNull(
                                    RutaLogica.textoPersonas(v.personas),
                                    RutaLogica.textoDistancia(v.distancia_m).takeIf { it.isNotEmpty() },
                                    RutaLogica.pasoDelViaje(v)
                                ).joinToString(" · "),
                                derecha = (v.total ?: v.tarifa)?.let { Formato.pesos(it) },
                                icono = R.drawable.ic_person,
                                alTocar = if (v.latitude != null && v.longitude != null) ({
                                    hoja.cerrar()
                                    googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(v.latitude, v.longitude), 16f))
                                }) else null
                            )
                        }
                    }
                    if (z.resumen.isNotEmpty()) {
                        h.seccion("Dónde hay más demanda")
                        z.resumen.forEach { d -> h.fila(d.calle, null, derecha = if (d.pasajeros == 1) "1 pasajero" else "${d.pasajeros} pasajeros", icono = R.drawable.ic_location_pin) }
                    }
                    if (z.pendientes.isNotEmpty()) {
                        h.seccion("Esperando en tu línea")
                        z.pendientes.forEach { p ->
                            h.fila(
                                titulo = p.calle ?: "Pasajero sin ubicación",
                                detalle = listOfNotNull(
                                    RutaLogica.textoDistancia(p.distancia_m).takeIf { it.isNotEmpty() },
                                    RutaLogica.nombreMetodoPago(p.metodo_pago),
                                    Formato.fechaHora(p.creada_en)
                                ).joinToString(" · "),
                                alTocar = if (p.latitude != null && p.longitude != null) ({
                                    hoja.cerrar()
                                    googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.latitude, p.longitude), 16f))
                                }) else null
                            )
                        }
                        h.texto("En el mapa: tu pasajero es la P verde oscuro grande; los que esperan, la P verde.", tamano = 12f)
                    } else if (z.mis_pasajeros.isEmpty()) {
                        h.texto("Nadie está esperando en este momento. Las reservas nuevas te llegan como aviso a pantalla completa.")
                    }
                }
                is ApiResult.Failure -> h.texto(r.message)
            }
        }
    }

    private fun mostrarAvisosACentral() {
        val hoja = Hoja(this).titulo("Avisos a la central", "Un toque y la central lo recibe con tu posición. No escribas mientras manejas.")
        RutaLogica.AVISOS_CENTRAL.forEach { (tipo, texto) ->
            hoja.boton(texto, Hoja.Estilo.SECUNDARIO) { boton ->
                boton.isEnabled = false
                lifecycleScope.launch {
                    when (val r = safeApiCall { RetrofitClient.driverApi.avisarCentral(AvisoCentralRequest(tipo)) }) {
                        is ApiResult.Success -> {
                            toast("Aviso enviado: $texto")
                            hoja.cerrar()
                        }
                        is ApiResult.Failure -> {
                            toast(r.message, largo = true)
                            boton.isEnabled = true
                        }
                    }
                }
            }
        }
        hoja.mostrar()
    }

    private fun mostrarDocumentos() {
        val hoja = Hoja(this).titulo("Documentos", "Tu licencia y tu vehículo según la ficha de la central")
        val caja = hoja.contenedor()
        hoja.en(caja).texto("Cargando...")
        hoja.mostrar()
        lifecycleScope.launch {
            val r = safeApiCall { RetrofitClient.driverApi.me() }
            caja.removeAllViews()
            val h = hoja.en(caja)
            when (r) {
                is ApiResult.Success -> {
                    val f = r.data ?: return@launch
                    ficha = f
                    h.seccion("Licencia de conducir")
                    h.fila("Clase ${f.clase_licencia_a2_a3 ?: "sin informar"}", "Licencia profesional para transporte de pasajeros", icono = R.drawable.ic_person)
                    val dias = f.dias_para_vencer_licencia
                    h.fila(
                        "Vence el ${Formato.fechaCorta(f.fecha_vencimiento_lic)}",
                        when {
                            dias == null -> "Fecha sin informar"
                            dias < 0 -> "VENCIDA: renuévala antes de seguir trabajando"
                            dias <= 30 -> "Vence en $dias días: renuévala pronto"
                            else -> "Vigente ($dias días)"
                        },
                        icono = R.drawable.ic_clock,
                        derecha = if (dias != null && dias <= 30) "Revisar" else "Vigente",
                        colorDerecha = if (dias != null && dias <= 30) ContextCompat.getColor(this@DriverActivity, R.color.conatacoch_panico)
                        else ContextCompat.getColor(this@DriverActivity, R.color.conatacoch_verde_oscuro)
                    )
                    h.seccion("Auto de hoy")
                    val t = turno
                    val patenteHoy = t?.patente
                    when {
                        t != null && patenteHoy != null -> h.fila(
                            "Patente ${AdminFormat.patenteLegible(patenteHoy)}",
                            listOfNotNull(textoAuto(t), t.anio?.toString(), "${t.capacidad ?: 4} asientos").joinToString(" · "),
                            derecha = t.codigo_seguridad?.let { "Código $it" },
                            icono = R.drawable.ic_navigation
                        )
                        t != null -> h.fila("Auto no registrado aún", "Pide a la central que lo agregue a la flota",
                            derecha = t.codigo_seguridad?.let { "Código $it" }, icono = R.drawable.ic_navigation)
                        else -> h.texto("Aún no eliges con qué auto sales hoy.")
                    }
                    f.patente?.takeIf { it != patenteHoy }?.let {
                        h.fila("Auto habitual", "Patente ${AdminFormat.patenteLegible(it)}", icono = R.drawable.ic_navigation)
                    }
                    h.boton(if (t == null) "Elegir auto" else "Cambiar de auto", Hoja.Estilo.SECUNDARIO) {
                        hoja.cerrar()
                        mostrarEleccionAuto()
                    }
                    h.seccion("Datos personales")
                    h.fila(f.nombre, listOfNotNull(f.rut, f.correo).joinToString(" · "), icono = R.drawable.ic_person)
                    f.ruta?.let { h.fila("Línea asignada", "${RutaLogica.etiquetaColectivo(it.nro_linea, it.folio)} · ${it.nombre ?: ""}", icono = R.drawable.ic_location_pin) }
                    h.texto("Si algún dato está mal, pide a la central que lo corrija en tu ficha.", tamano = 12f)
                }
                is ApiResult.Failure -> h.texto(r.message)
            }
        }
    }

    private fun mostrarConfiguracion() {
        val hoja = Hoja(this).titulo("Configuración")
        hoja.interruptor("Mantener la pantalla encendida", "La pantalla no se apaga mientras conduces", prefs.pantallaEncendida) {
            prefs.pantallaEncendida = it
            aplicarPantallaEncendida()
        }
        hoja.interruptor("Vibrar con cada reserva", "Aviso cuando un pasajero reserva en tu línea", prefs.vibrarReservas) {
            prefs.vibrarReservas = it
        }
        hoja.interruptor("Sonido en los avisos", "Tono corto con cada reserva y respuesta del pasajero. Sin sonido queda la vibración", prefs.sonidoAvisos) {
            prefs.sonidoAvisos = it
        }
        hoja.seccion("Cambiar contraseña")
        val tipoClave = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val actual = hoja.campo("Contraseña actual", "", tipoClave, maximo = 72)
        val nueva = hoja.campo("Nueva contraseña (letras y números, mínimo 8)", "", tipoClave, maximo = 72)
        hoja.boton("Guardar contraseña", Hoja.Estilo.SECUNDARIO) { boton ->
            val clave = nueva.text?.toString().orEmpty()
            if (clave.length < 8 || !clave.any { it.isDigit() } || !clave.any { it.isLetter() }) {
                nueva.error = "Mínimo 8 caracteres, con letras y números"
                return@boton
            }
            boton.isEnabled = false
            lifecycleScope.launch {
                when (val r = safeApiCall { RetrofitClient.driverApi.cambiarClave(CambioClaveRequest(actual.text?.toString().orEmpty(), clave)) }) {
                    is ApiResult.Success -> {
                        toast("Contraseña actualizada. Úsala la próxima vez que entres con correo.", largo = true)
                        hoja.cerrar()
                    }
                    is ApiResult.Failure -> {
                        toast(r.message, largo = true)
                        boton.isEnabled = true
                    }
                }
            }
        }
        hoja.seccion("Servidor")
        hoja.texto("Conectado a ${ServerConfig.DIRECCION}", tamano = 13f)
        hoja.mostrar()
    }

    private fun llamar(numero: String) {
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${numero.replace(" ", "")}")))
        } catch (e: Exception) {
            toast("No se pudo abrir el teléfono.")
        }
    }

    // =====================================================================================
    // Alertas de la central (RF003)
    // =====================================================================================

    private suspend fun revisarAlertas() {
        // Si ya hay una alerta en pantalla se espera a que el conductor la confirme.
        if (dialogoAlerta?.isShowing == true) return

        when (val resultado = safeApiCall { RetrofitClient.driverApi.getNotifications() }) {
            is ApiResult.Success -> {
                val pendiente = resultado.data.orEmpty().firstOrNull { it.id_notificacion !in alertasMostradas }
                if (pendiente != null) mostrarAlerta(pendiente)
            }
            is ApiResult.Failure -> {
                if (resultado.code == 401 || resultado.code == 403) {
                    cerrarSesion(resultado.message, avisarAlServidor = false)
                }
            }
        }
    }

    private fun mostrarAlerta(alerta: DriverAlertDto) {
        if (isFinishing || isDestroyed) return
        alertasMostradas.add(alerta.id_notificacion)

        // Un solo botón grande: el conductor no debe escribir ni buscar nada mientras maneja.
        dialogoAlerta = AlertDialog.Builder(this)
            .setTitle(alerta.titulo)
            .setMessage(alerta.mensaje)
            .setCancelable(false)
            .setPositiveButton("Entendido") { _, _ ->
                lifecycleScope.launch {
                    safeApiCall { RetrofitClient.driverApi.markRead(alerta.id_notificacion) }
                }
            }
            .show()
    }

    // =====================================================================================
    // Botón de pánico
    // =====================================================================================

    /** Un toque: cuenta regresiva de 5 segundos con opción de cancelar; al llegar a cero se envía la alerta. */
    private fun confirmarPanicoConCuentaRegresiva() {
        if (isFinishing || isDestroyed || panicoActivo || enviandoPanico) return
        btnPanico.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        dialogoPanico?.dismiss()
        val dialogo = AlertDialog.Builder(this)
            .setTitle("¿Enviar alerta de pánico?")
            .setMessage("Se enviará en $SEGUNDOS_PARA_PANICO segundos con tu ubicación.")
            .setCancelable(false)
            .setPositiveButton("ENVIAR AHORA") { _, _ ->
                jobConteoPanico?.cancel()
                lifecycleScope.launch { enviarPanico() }
            }
            .setNegativeButton("Cancelar") { _, _ ->
                jobConteoPanico?.cancel()
                mostrarBotonPanico(activo = false)
            }
            .show()
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(ContextCompat.getColor(this, R.color.conatacoch_panico))
        dialogoPanico = dialogo
        jobConteoPanico?.cancel()
        jobConteoPanico = lifecycleScope.launch {
            for (segundo in SEGUNDOS_PARA_PANICO downTo 1) {
                dialogo.setMessage("Se enviará en $segundo ${if (segundo == 1) "segundo" else "segundos"} con tu ubicación.")
                tvPanicoTitulo.text = segundo.toString()
                delay(1_000L)
            }
            dialogo.dismiss()
            enviarPanico()
        }
    }

    private suspend fun enviarPanico() {
        if (enviandoPanico) return
        enviandoPanico = true
        tvPanicoTitulo.text = "..."
        tvPanicoSub.text = "enviando"
        val posicion = ultimaPosicion
        var resultado = safeApiCall {
            RetrofitClient.driverApi.sendPanic(PanicRequest(posicion?.latitude, posicion?.longitude))
        }
        // Sin señal: se reintenta unas veces antes de rendirse (una emergencia no espera a que el conductor reintente).
        var reintentos = 0
        while (resultado is ApiResult.Failure && resultado.code == null && reintentos < 3) {
            reintentos++
            tvPanicoSub.text = "reintento $reintentos"
            delay(3_000L)
            resultado = safeApiCall {
                RetrofitClient.driverApi.sendPanic(PanicRequest(ultimaPosicion?.latitude, ultimaPosicion?.longitude))
            }
        }
        enviandoPanico = false
        versionPanico++
        when (resultado) {
            is ApiResult.Success -> {
                panicoActivo = true
                mostrarBotonPanico(activo = true)
                tvSubSeguridad.text = "Alerta ACTIVA"
                toast(resultado.data?.message ?: "Alerta enviada a la central", largo = true)
            }
            is ApiResult.Failure -> {
                mostrarBotonPanico(activo = false)
                if (resultado.code == 401 || resultado.code == 403) {
                    cerrarSesion(resultado.message, avisarAlServidor = false)
                } else {
                    mostrarErrorPanico(resultado.message)
                }
            }
        }
    }

    private fun mostrarErrorPanico(mensaje: String) {
        if (isFinishing || isDestroyed) return
        dialogoPanico?.dismiss()
        dialogoPanico = AlertDialog.Builder(this)
            .setTitle("No se pudo avisar a la central")
            .setMessage("$mensaje\n\nSi es una emergencia llama al 133 (Carabineros) o al 131 (ambulancia).")
            .setCancelable(false)
            .setPositiveButton("Reintentar") { _, _ -> lifecycleScope.launch { enviarPanico() } }
            .setNeutralButton("Llamar 133") { _, _ -> llamar("133") }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    /** Colores y textos del botón según haya o no una alerta activa. */
    private fun mostrarBotonPanico(activo: Boolean) {
        btnPanico.setCardBackgroundColor(
            ContextCompat.getColor(this, if (activo) R.color.conatacoch_panico_oscuro else R.color.conatacoch_panico)
        )
        tvPanicoTitulo.text = "SOS"
        tvPanicoSub.text = if (activo) "ACTIVA" else "pánico"
    }

    private fun preguntarCancelarPanico() {
        if (isFinishing || isDestroyed || dialogoPanico?.isShowing == true) return
        dialogoPanico = AlertDialog.Builder(this)
            .setTitle("Alerta de pánico activa")
            .setMessage("La central ya fue avisada y ve tu posición. ¿Fue una falsa alarma?")
            .setPositiveButton("Cancelar alerta") { _, _ -> cancelarPanico() }
            .setNegativeButton("Mantener activa", null)
            .show()
    }

    private fun cancelarPanico() {
        lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.driverApi.cancelPanic() }) {
                is ApiResult.Success -> {
                    versionPanico++
                    panicoActivo = false
                    mostrarBotonPanico(activo = false)
                    tvSubSeguridad.text = "Pánico y emergencias"
                    toast("Alerta cancelada")
                }
                is ApiResult.Failure -> toast(resultado.message, largo = true)
            }
        }
    }

    /**
     * Pregunta al servidor si la alerta sigue activa. Sirve para recuperar el estado si la app se reinició
     * y para avisar al conductor cuando la central la marca como atendida.
     */
    private suspend fun revisarEstadoPanico() {
        if (enviandoPanico || jobConteoPanico?.isActive == true) return
        val versionAlConsultar = versionPanico
        when (val resultado = safeApiCall { RetrofitClient.driverApi.getPanicStatus() }) {
            is ApiResult.Success -> {
                // Si el conductor envió o canceló mientras se consultaba, esta respuesta ya quedó vieja.
                if (versionAlConsultar != versionPanico || enviandoPanico) return
                val activa = resultado.data?.activa == true
                if (activa && !panicoActivo) {
                    panicoActivo = true
                    mostrarBotonPanico(activo = true)
                } else if (!activa && panicoActivo) {
                    panicoActivo = false
                    mostrarBotonPanico(activo = false)
                    avisarQueLaCentralAtendio()
                }
            }
            is ApiResult.Failure -> {
                if (resultado.code == 401 || resultado.code == 403) {
                    cerrarSesion(resultado.message, avisarAlServidor = false)
                }
            }
        }
    }

    private fun avisarQueLaCentralAtendio() {
        if (isFinishing || isDestroyed) return
        dialogoPanico?.dismiss()
        dialogoPanico = AlertDialog.Builder(this)
            .setTitle("La central atendió tu alerta")
            .setMessage("Tu alerta de pánico fue marcada como atendida.")
            .setPositiveButton("Entendido", null)
            .show()
    }

    // =====================================================================================
    // Reservas de pasajeros
    // =====================================================================================

    private fun hayDialogoAbierto(): Boolean =
        dialogoAlerta?.isShowing == true || dialogoPanico?.isShowing == true ||
            hojaAuto?.dialogo?.isShowing == true || (::aviso.isInitialized && aviso.abierto())

    private suspend fun revisarReservas() {
        if (hayDialogoAbierto() || isFinishing) return
        when (val resultado = safeApiCall { RetrofitClient.driverApi.getReservations() }) {
            is ApiResult.Success -> {
                val nuevas = resultado.data.orEmpty().filter { it.id_reserva !in reservasMostradas }
                val siguiente = nuevas.firstOrNull() ?: return
                reservasMostradas.add(siguiente.id_reserva)
                aviso.mostrar(siguiente, posicion = 1, total = nuevas.size)
            }
            is ApiResult.Failure -> {
                if (resultado.code == 401 || resultado.code == 403) {
                    cerrarSesion(resultado.message, avisarAlServidor = false)
                }
            }
        }
    }

    /** Respuesta al aviso: aceptar, rechazar o se acabó el tiempo (cuenta como sin respuesta). Luego, la siguiente. */
    private fun responderAviso(reserva: ReservaConductorDto, aceptar: Boolean?) {
        lifecycleScope.launch {
            if (aceptar == true) {
                when (val r = safeApiCall { RetrofitClient.driverApi.acceptReservation(reserva.id_reserva) }) {
                    is ApiResult.Success -> {
                        ponerAsientos(r.data?.asientos_disponibles)
                        val codigo = r.data?.viaje?.codigo_seguridad ?: turno?.codigo_seguridad
                        toast(
                            if (codigo != null) "Reserva aceptada. Al llegar, dile al pasajero tu código de seguridad: $codigo."
                            else "Reserva aceptada. El pasajero ya fue avisado.",
                            largo = true
                        )
                        actualizarViajes()
                        actualizarTarjetas()
                    }
                    is ApiResult.Failure -> toast(r.message, largo = true)
                }
            } else {
                val motivo = if (aceptar == null) "sin_respuesta" else null
                safeApiCall { RetrofitClient.driverApi.rejectReservation(reserva.id_reserva, RechazoRequest(motivo)) }
                if (aceptar == null) toast("Reserva sin respuesta: se le ofrece a otro conductor.")
            }
            revisarReservas()
        }
    }

    // =====================================================================================
    // Tu pasajero: Llegué, Cómo llegar, Subió, No se presentó y Terminar
    // =====================================================================================

    private suspend fun actualizarViajes() {
        when (val r = safeApiCall { RetrofitClient.driverApi.viajes() }) {
            is ApiResult.Success -> {
                viajes = r.data.orEmpty()
                mostrarTuPasajero()
                dibujarTusPasajeros()
            }
            is ApiResult.Failure -> if (r.code == 401) cerrarSesion(r.message, avisarAlServidor = false)
        }
    }

    private fun mostrarTuPasajero() {
        val card = findViewById<MaterialCardView>(R.id.cardTuPasajero) ?: return
        val v = viajes.firstOrNull()
        if (v == null) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        val total = v.total ?: v.tarifa
        findViewById<TextView>(R.id.tvTuPasajeroTitulo).text = listOfNotNull(
            "TU PASAJERO",
            RutaLogica.textoPersonas(v.personas),
            RutaLogica.nombreMetodoPago(v.metodo_pago) + (total?.let { " ${Formato.pesos(it)}" } ?: "")
        ).joinToString(" · ")
        findViewById<TextView>(R.id.tvTuPasajeroCuantos).text = if (viajes.size > 1) "1 de ${viajes.size}" else ""
        findViewById<TextView>(R.id.tvTuPasajeroCalle).text = v.calle?.let { "Espera en $it" } ?: "Espera en su ubicación"
        findViewById<TextView>(R.id.tvTuPasajeroDetalle).text = listOfNotNull(
            RutaLogica.textoDistancia(v.distancia_m).takeIf { it.isNotEmpty() },
            v.codigo_seguridad?.let { "tu código: $it" },
            RutaLogica.pasoDelViaje(v)
        ).joinToString(" · ")

        val tvRespuesta = findViewById<TextView>(R.id.tvTuPasajeroRespuesta)
        if (v.respuesta != null && v.subio_en == null) {
            tvRespuesta.visibility = View.VISIBLE
            tvRespuesta.text = RutaLogica.textoRespuestaConductor(v.respuesta)
            val noVa = v.respuesta == "no_voy"
            tvRespuesta.backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (noVa) Color.parseColor("#E2E8F0") else ContextCompat.getColor(this, R.color.conatacoch_verde_claro)
            )
            tvRespuesta.setTextColor(if (noVa) ContextCompat.getColor(this, R.color.conatacoch_negro) else ContextCompat.getColor(this, R.color.conatacoch_verde_oscuro))
        } else {
            tvRespuesta.visibility = View.GONE
        }
        // La respuesta nueva se anuncia con vibración (el conductor no tiene que mirar el teléfono para saber que llegó).
        if (respuestasVistas.containsKey(v.id_reserva) && respuestasVistas[v.id_reserva] != v.respuesta && v.respuesta != null) {
            Alerta.sonarYVibrar(this, prefs.vibrarReservas, larga = false)
        }
        respuestasVistas[v.id_reserva] = v.respuesta

        val primario = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnTuPasajeroPrimario)
        val secundario = findViewById<com.google.android.material.button.MaterialButton>(R.id.btnTuPasajeroSecundario)
        secundario.visibility = View.VISIBLE
        secundario.alpha = 1f
        when {
            v.subio_en != null -> {
                primario.text = "Terminar viaje"
                primario.setOnClickListener { confirmarTermino(v) }
                secundario.visibility = View.GONE
            }
            v.llegada_en != null -> {
                primario.text = "Subió"
                primario.setOnClickListener { accionViaje { RetrofitClient.driverApi.subio(v.id_reserva) } }
                secundario.text = "No se presentó"
                secundario.alpha = if (v.puede_no_presento) 1f else 0.45f
                secundario.setOnClickListener {
                    if (v.puede_no_presento) confirmarNoSePresento(v)
                    else toast("Se habilita a los 3 minutos de avisar que llegaste (5 si pidió 2 minutos), o si responde que ya no va.", largo = true)
                }
            }
            else -> {
                primario.text = "Llegué"
                primario.setOnClickListener { accionViaje { RetrofitClient.driverApi.llegue(v.id_reserva) } }
                secundario.text = "Cómo llegar"
                secundario.setOnClickListener { comoLlegar(v) }
            }
        }
    }

    private fun accionViaje(llamada: suspend () -> retrofit2.Response<ViajeAccionResponse>) {
        if (accionEnCurso) return
        accionEnCurso = true
        lifecycleScope.launch {
            when (val r = safeApiCall { llamada() }) {
                is ApiResult.Success -> {
                    ponerAsientos(r.data?.asientos_disponibles)
                    r.data?.message?.let { toast(it) }
                }
                is ApiResult.Failure -> toast(r.message, largo = true)
            }
            accionEnCurso = false
            actualizarViajes()
        }
    }

    private fun confirmarNoSePresento(v: ViajeActivoDto) {
        AlertDialog.Builder(this)
            .setTitle("¿El pasajero no se presentó?")
            .setMessage("Se cierra la reserva y se liberan ${RutaLogica.textoPersonas(v.personas).replace("persona", "asiento")}.")
            .setPositiveButton("Sí, no se presentó") { _, _ -> accionViaje { RetrofitClient.driverApi.noSePresento(v.id_reserva) } }
            .setNegativeButton("Seguir esperando", null)
            .show()
    }

    /** Al terminar: con efectivo confirma si lo recibió; con RutPay el pago queda registrado solo. */
    private fun confirmarTermino(v: ViajeActivoDto) {
        val monto = (v.total ?: v.tarifa)?.let { Formato.pesos(it) } ?: "la tarifa"
        if (v.metodo_pago == "efectivo") {
            AlertDialog.Builder(this)
                .setTitle("Terminar viaje")
                .setMessage("¿Recibiste $monto en efectivo?")
                .setPositiveButton("Sí, lo recibí") { _, _ -> terminar(v, true) }
                .setNegativeButton("No lo recibí") { _, _ -> terminar(v, false) }
                .setNeutralButton("Volver", null)
                .show()
        } else {
            terminar(v, null)
        }
    }

    private fun terminar(v: ViajeActivoDto, efectivo: Boolean?) {
        if (accionEnCurso) return
        accionEnCurso = true
        lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.driverApi.terminarViaje(v.id_reserva, FinViajeRequest(efectivo)) }) {
                is ApiResult.Success -> {
                    ponerAsientos(r.data?.asientos_disponibles)
                    val monto = r.data?.total?.let { Formato.pesos(it) }
                    toast(
                        when {
                            r.data?.pago_registrado == true -> "Viaje terminado. Pago RutPay registrado: $monto."
                            efectivo == true -> "Viaje terminado. Efectivo recibido: $monto."
                            else -> "Viaje terminado."
                        },
                        largo = true
                    )
                    actualizarTarjetas()
                }
                is ApiResult.Failure -> toast(r.message, largo = true)
            }
            accionEnCurso = false
            actualizarViajes()
        }
    }

    /** Abre Google Maps (o la app de mapas que tenga) con el camino hasta el pasajero. */
    private fun comoLlegar(v: ViajeActivoDto) {
        val lat = v.latitude
        val lng = v.longitude
        if (lat == null || lng == null) {
            toast("El pasajero no compartió su ubicación. Búscalo en ${v.calle ?: "tu recorrido"}.", largo = true)
            return
        }
        val navegar = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lng"))
        val mapa = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(Pasajero)"))
        try {
            startActivity(navegar)
        } catch (e: android.content.ActivityNotFoundException) {
            try {
                startActivity(mapa)
            } catch (e2: android.content.ActivityNotFoundException) {
                googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 16f))
            }
        }
    }

    private fun dibujarTusPasajeros() {
        val map = googleMap ?: return
        marcadoresTusPasajeros.forEach { it.remove() }
        marcadoresTusPasajeros.clear()
        viajes.forEach { v ->
            val lat = v.latitude ?: return@forEach
            val lng = v.longitude ?: return@forEach
            map.addMarker(
                MarkerOptions().position(LatLng(lat, lng)).title("Tu pasajero")
                    .snippet(listOfNotNull(v.calle, RutaLogica.textoPersonas(v.personas)).joinToString(" · "))
                    .icon(Marcadores.tuPasajero(this)).anchor(0.5f, 0.5f).zIndex(6f)
            )?.let { marcadoresTusPasajeros.add(it) }
        }
    }

    // =====================================================================================
    // Sesión
    // =====================================================================================

    /** Termina la sesión del conductor y vuelve al login. */
    private fun cerrarSesion(mensaje: String?, avisarAlServidor: Boolean) {
        if (::tracker.isInitialized) tracker.detener()
        val token = DriverSession.token
        if (avisarAlServidor && token != null) DriverTracker.terminarTurno(token)

        DriverSession.clear()
        SecureTokenStore.borrar(applicationContext)
        volverAlLogin(mensaje)
    }

    private fun volverAlLogin(mensaje: String?) {
        if (mensaje != null) Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    private fun toast(texto: String, largo: Boolean = false) {
        Toast.makeText(this, texto, if (largo) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        super.onDestroy()
        dialogoAlerta?.dismiss()
        dialogoPanico?.dismiss()
        if (::aviso.isInitialized) aviso.cerrar()
        if (::tracker.isInitialized) tracker.detener()
    }

    companion object {
        private val SANTIAGO = LatLng(-33.4489, -70.6693)
        private const val INTERVALO_ALERTAS_MS = 10_000L
        private const val INTERVALO_VIAJES_MS = 4_000L
        private const val INTERVALO_TARJETAS_MS = 30_000L
        private const val SEGUNDOS_PARA_PANICO = 5
    }
}
