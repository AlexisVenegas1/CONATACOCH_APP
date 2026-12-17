package com.example.conatacochapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.LocationUpdate
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.ServerConfig
import com.example.conatacochapp.data.network.TurnoRequest
import com.example.conatacochapp.data.network.safeApiCall
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Obtiene la ubicación del conductor y la envía al servidor cada pocos segundos
 * junto con los asientos libres (RF002, RNF001: latencia de 3 a 5 segundos).
 * Solo transmite mientras el panel del conductor está visible.
 */
class DriverTracker(
    private val context: Context,
    private val scope: CoroutineScope,
    /** El servidor rechazó el token: hay que volver al login. */
    private val alSesionInvalida: (String) -> Unit,
    /** Asientos libres del turno según el servidor (las reservas aceptadas los descuentan allá). */
    private val alAsientosDelServidor: (Int) -> Unit,
    /** El servidor no pudo abrir o mantener el turno (409): hay que elegir otro auto. Deja de transmitir. */
    private val alSinTurno: (String) -> Unit,
    /** Texto de estado para mostrar al conductor. */
    private val alCambiarEstado: (String) -> Unit,
    /** Cada nueva posición, para mover el marcador propio en el mapa. */
    private val alNuevaPosicion: (Double, Double) -> Unit
) {

    private val cliente = LocationServices.getFusedLocationProviderClient(context)
    private var activo = false
    private var enviando = false

    /**
     * Asientos que el conductor cambió a mano y aún no se envían. Solo esos se mandan: si no, el servidor manda
     * (aceptar una reserva descuenta asientos allá y la app no debe pisarlos con un número viejo).
     */
    @Volatile
    var asientosPorEnviar: Int? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(resultado: LocationResult) {
            val ubicacion = resultado.lastLocation ?: return
            alNuevaPosicion(ubicacion.latitude, ubicacion.longitude)
            enviar(ubicacion.latitude, ubicacion.longitude)
        }
    }

    fun tienePermiso(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun iniciar() {
        if (activo) return
        if (!tienePermiso()) {
            alCambiarEstado("Sin permiso de ubicación")
            return
        }
        val peticion = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVALO_MS)
            .setMinUpdateIntervalMillis(INTERVALO_MIN_MS)
            .build()
        cliente.requestLocationUpdates(peticion, callback, Looper.getMainLooper())
        activo = true
        alCambiarEstado("Buscando señal GPS...")
    }

    fun detener() {
        if (!activo) return
        cliente.removeLocationUpdates(callback)
        activo = false
    }

    private fun enviar(latitud: Double, longitud: Double) {
        // Si el envío anterior sigue en curso (red lenta) se omite este, para no acumular peticiones.
        if (enviando) return
        enviando = true

        scope.launch {
            val manual = asientosPorEnviar
            val datos = LocationUpdate(latitud, longitud, manual, ServerConfig.TRIP_ID)
            when (val resultado = safeApiCall { RetrofitClient.driverApi.sendLocation(datos) }) {
                is ApiResult.Success -> {
                    if (manual != null && asientosPorEnviar == manual) asientosPorEnviar = null
                    val delServidor = resultado.data?.asientos_disponibles
                    if (delServidor != null && asientosPorEnviar == null) alAsientosDelServidor(delServidor)
                    alCambiarEstado("En turno · transmitiendo")
                }
                is ApiResult.Failure -> {
                    if (resultado.code == 401 || resultado.code == 403) {
                        alSesionInvalida(resultado.message)
                    } else if (resultado.code == 409) {
                        detener()
                        alSinTurno(resultado.message)
                    } else {
                        alCambiarEstado("Sin conexión con la central")
                    }
                }
            }
            enviando = false
        }
    }

    companion object {
        private const val INTERVALO_MS = 4_000L
        private const val INTERVALO_MIN_MS = 2_000L

        // Se usa solo para avisar el fin del turno al cerrar sesión, aunque la pantalla ya se haya destruido.
        private val ambitoApp = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /**
         * Avisa al servidor que el conductor terminó el turno (el vehículo sale del mapa de la flota).
         * Recibe el token porque la sesión se borra justo después.
         */
        fun terminarTurno(token: String) {
            ambitoApp.launch {
                safeApiCall { RetrofitClient.driverApi.setTurnoConToken("Bearer $token", TurnoRequest(false)) }
            }
        }
    }
}
