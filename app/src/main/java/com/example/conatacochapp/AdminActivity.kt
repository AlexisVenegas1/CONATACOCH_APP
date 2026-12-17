package com.example.conatacochapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.conatacochapp.data.network.AdminSession
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.PanicAlertDto
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.admin.RegistroFragment
import com.example.conatacochapp.ui.admin.FlotaFragment
import com.example.conatacochapp.ui.admin.NotificacionesFragment
import com.example.conatacochapp.ui.admin.ReportesFragment
import com.example.conatacochapp.ui.admin.ResumenFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Panel de administración de CONATACOCH.
 *
 * Reúne los requerimientos del administrador del informe:
 *  - Resumen general de la operación
 *  - RF001: gestión (CRUD) de conductores
 *  - RF002 / HU-10: flota en el mapa en tiempo real
 *  - RF003 / HU-13: alertas masivas o individuales a conductores
 *  - RF004 / HU-12: reportes de recaudación exportables
 */
class AdminActivity : AppCompatActivity() {

    // Alertas de pánico de los conductores
    private var alertasPanico: List<PanicAlertDto> = emptyList()
    private val alertasAvisadas = mutableSetOf<Int>()
    private var dialogoPanico: AlertDialog? = null
    private lateinit var bannerPanico: View
    private lateinit var tvBannerPanico: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sin token no hay panel: se vuelve al login.
        if (!AdminSession.isLoggedIn) {
            volverAlLogin()
            return
        }

        setContentView(R.layout.activity_admin)

        findViewById<TextView>(R.id.tvAdminNombre).text = AdminSession.nombre ?: "Administrador"
        findViewById<MaterialCardView>(R.id.btnAdminSalir).setOnClickListener {
            cerrarSesion()
        }

        bannerPanico = findViewById(R.id.bannerPanico)
        tvBannerPanico = findViewById(R.id.tvBannerPanico)
        bannerPanico.setOnClickListener { alertasPanico.firstOrNull()?.let { mostrarAlertaPanico(it) } }

        // Alertas de pánico: se consultan cada 8 segundos mientras el panel está visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    revisarAlertasPanico()
                    delay(INTERVALO_PANICO_MS)
                }
            }
        }

        val navegacion = findViewById<BottomNavigationView>(R.id.bottomNavAdmin)
        navegacion.setOnItemSelectedListener { item ->
            val fragmento: Fragment = when (item.itemId) {
                R.id.nav_resumen -> ResumenFragment()
                R.id.nav_conductores -> RegistroFragment()
                R.id.nav_flota -> FlotaFragment()
                R.id.nav_alertas -> NotificacionesFragment()
                R.id.nav_reportes -> ReportesFragment()
                else -> return@setOnItemSelectedListener false
            }
            mostrar(fragmento)
            true
        }

        // Al rotar la pantalla, el FragmentManager ya restaura el fragmento visible.
        if (savedInstanceState == null) {
            navegacion.selectedItemId = R.id.nav_resumen
        }
    }

    // ---------- Botón de pánico de los conductores ----------

    private suspend fun revisarAlertasPanico() {
        when (val resultado = safeApiCall { RetrofitClient.adminApi.getPanicAlerts() }) {
            is ApiResult.Success -> {
                alertasPanico = resultado.data.orEmpty()
                actualizarBannerPanico()
                // Una alerta que aún no se mostró aparece sola; el aviso rojo queda mientras siga activa.
                val nueva = alertasPanico.firstOrNull { it.id_alerta !in alertasAvisadas }
                if (nueva != null && dialogoPanico?.isShowing != true) mostrarAlertaPanico(nueva)
            }
            is ApiResult.Failure -> {
                if (resultado.code == 401 || resultado.code == 403) cerrarSesion(resultado.message)
            }
        }
    }

    private fun actualizarBannerPanico() {
        if (alertasPanico.isEmpty()) {
            bannerPanico.visibility = View.GONE
            return
        }
        bannerPanico.visibility = View.VISIBLE
        val primera = alertasPanico.first()
        tvBannerPanico.text = if (alertasPanico.size == 1) {
            "ALERTA DE PÁNICO · ${primera.nombre}"
        } else {
            "${alertasPanico.size} ALERTAS DE PÁNICO ACTIVAS"
        }
    }

    private fun mostrarAlertaPanico(alerta: PanicAlertDto) {
        if (isFinishing || isDestroyed) return
        alertasAvisadas.add(alerta.id_alerta)
        dialogoPanico?.dismiss()

        val detalle = listOfNotNull(
            "Conductor: ${alerta.nombre}",
            alerta.patente?.takeIf { it.isNotBlank() }?.let { "Patente: $it" },
            alerta.linea?.takeIf { it.isNotBlank() }?.let { "Línea: $it" },
            alerta.fono_celular?.takeIf { it.isNotBlank() }?.let { "Celular: $it" },
            alerta.fono_emergencia?.takeIf { it.isNotBlank() }?.let { "Contacto de emergencia: $it" },
            if (alerta.latitude == null || alerta.longitude == null) "Sin ubicación disponible" else null,
            if (alertasPanico.size > 1) "Hay ${alertasPanico.size - 1} alerta(s) más activa(s)." else null
        ).joinToString("\n")

        val telefono = (alerta.fono_celular ?: alerta.fono_emergencia)?.takeIf { it.isNotBlank() }
        val tieneUbicacion = alerta.latitude != null && alerta.longitude != null
        val constructor = AlertDialog.Builder(this)
            .setTitle("ALERTA DE PÁNICO")
            .setMessage(detalle)
            .setPositiveButton("Atendida") { _, _ -> marcarAtendida(alerta) }
        if (tieneUbicacion) {
            constructor.setNegativeButton("Ver en mapa") { _, _ -> abrirMapa(alerta) }
        } else {
            constructor.setNegativeButton("Cerrar", null)
        }
        if (telefono != null) {
            val numero = telefono.filter { it.isDigit() || it == '+' }
            constructor.setNeutralButton("Llamar") { _, _ -> abrir(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$numero"))) }
        }
        dialogoPanico = constructor.show()
    }

    private fun abrirMapa(alerta: PanicAlertDto) {
        val lat = alerta.latitude ?: return
        val lng = alerta.longitude ?: return
        abrir(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(alerta.nombre)})")))
    }

    private fun abrir(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "No hay una aplicación para abrir esto.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun marcarAtendida(alerta: PanicAlertDto) {
        lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.attendPanic(alerta.id_alerta) }) {
                is ApiResult.Success -> {
                    Toast.makeText(this@AdminActivity, "Alerta marcada como atendida", Toast.LENGTH_SHORT).show()
                    revisarAlertasPanico()
                }
                is ApiResult.Failure -> {
                    Toast.makeText(this@AdminActivity, resultado.message, Toast.LENGTH_LONG).show()
                    revisarAlertasPanico()
                }
            }
        }
    }

    private fun mostrar(fragmento: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedorAdmin, fragmento)
            .commit()
    }

    /** Cierra la sesión del administrador y vuelve al login. */
    fun cerrarSesion(mensaje: String? = null) {
        AdminSession.clear()
        if (mensaje != null) {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
        }
        volverAlLogin()
    }

    override fun onDestroy() {
        super.onDestroy()
        dialogoPanico?.dismiss()
    }

    private fun volverAlLogin() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    companion object {
        private const val INTERVALO_PANICO_MS = 8_000L
    }
}
