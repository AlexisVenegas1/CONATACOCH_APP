package com.example.conatacochapp.ui.admin

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.DriverDto
import com.example.conatacochapp.data.network.MensajeCentralDto
import com.example.conatacochapp.data.network.NotificationRequest
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ruta.RutaLogica
import com.example.conatacochapp.ui.comun.Formato
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

/**
 * RF003 / HU-13: el administrador envía alertas (tráfico, accidentes, desvíos)
 * a todos los conductores en ruta, a uno en particular o un aviso a los pasajeros (campana de la app).
 * Abajo ve los mensajes que llegan a la central: soporte de pasajeros y avisos rápidos de conductores.
 */
class NotificacionesFragment : Fragment(R.layout.fragment_admin_notificaciones) {

    private var conductores: List<DriverDto> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val spDestino = view.findViewById<Spinner>(R.id.spDestino)
        val spConductor = view.findViewById<Spinner>(R.id.spConductorDestino)
        val tilTitulo = view.findViewById<TextInputLayout>(R.id.tilTituloAlerta)
        val tilMensaje = view.findViewById<TextInputLayout>(R.id.tilMensajeAlerta)
        val etTitulo = view.findViewById<TextInputEditText>(R.id.etTituloAlerta)
        val etMensaje = view.findViewById<TextInputEditText>(R.id.etMensajeAlerta)
        val btnEnviar = view.findViewById<Button>(R.id.btnEnviarAlerta)

        spDestino.adapter = crearAdaptador(listOf("Todos los conductores en ruta", "Un conductor específico", "Pasajeros (aviso en la app)"))
        spDestino.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, vista: View?, posicion: Int, id: Long) {
                spConductor.visibility = if (posicion == 1) View.VISIBLE else View.GONE
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // Plantillas para los casos que menciona la HU-13 (cortes de calle, desvíos, tráfico, accidentes).
        fun usarPlantilla(titulo: String, mensaje: String) {
            etTitulo.setText(titulo)
            etMensaje.setText(mensaje)
        }
        view.findViewById<View>(R.id.btnPlantillaCorte).setOnClickListener {
            usarPlantilla(
                "Corte de calle en el recorrido",
                "Hay un corte de calle en el recorrido habitual. Toma una ruta alternativa y avisa a la central si necesitas apoyo."
            )
        }
        view.findViewById<View>(R.id.btnPlantillaDesvio).setOnClickListener {
            usarPlantilla(
                "Desvío temporal",
                "Se habilitó un desvío temporal en la ruta. Sigue las indicaciones de la central."
            )
        }
        view.findViewById<View>(R.id.btnPlantillaTrafico).setOnClickListener {
            usarPlantilla(
                "Alerta de tráfico",
                "Hay congestión en el recorrido. Considera tomar una ruta alternativa."
            )
        }
        view.findViewById<View>(R.id.btnPlantillaAccidente).setOnClickListener {
            usarPlantilla(
                "Accidente en la ruta",
                "Se reportó un accidente en el recorrido. Conduce con precaución y evita la zona."
            )
        }

        cargarConductores(spConductor)

        val contenedor = view.findViewById<LinearLayout>(R.id.contenedorMensajes)
        val titulo = view.findViewById<TextView>(R.id.tvTituloMensajes)
        view.findViewById<View>(R.id.btnActualizarMensajes).setOnClickListener { cargarMensajes(contenedor, titulo) }
        cargarMensajes(contenedor, titulo)

        btnEnviar.setOnClickListener {
            tilTitulo.error = null
            tilMensaje.error = null

            val titulo = etTitulo.text?.toString()?.trim().orEmpty()
            val mensaje = etMensaje.text?.toString()?.trim().orEmpty()
            val opcion = spDestino.selectedItemPosition
            val paraTodos = opcion == 0
            val paraPasajeros = opcion == 2
            val idDestino = if (opcion == 1) conductores.getOrNull(spConductor.selectedItemPosition)?.id_conductor else null

            var valido = true
            if (titulo.length < 3) {
                tilTitulo.error = "Ingresa un título"
                valido = false
            }
            if (mensaje.length < 5) {
                tilMensaje.error = "Escribe el mensaje de la alerta"
                valido = false
            }
            if (opcion == 1 && idDestino == null) {
                toast("Selecciona un conductor")
                valido = false
            }
            if (!valido) return@setOnClickListener

            val peticion = NotificationRequest(
                titulo = titulo,
                mensaje = mensaje,
                destino = when {
                    paraTodos -> "todos"
                    paraPasajeros -> "pasajeros"
                    else -> "conductor"
                },
                id_conductor = idDestino
            )

            if (paraTodos || paraPasajeros) {
                // Un envío masivo no se puede deshacer, por eso se pide confirmación.
                AlertDialog.Builder(requireContext())
                    .setTitle(if (paraPasajeros) "Aviso para los pasajeros" else "Enviar a todos")
                    .setMessage(
                        if (paraPasajeros) "Todos los pasajeros lo verán en la campana de la app durante 7 días. ¿Continuar?"
                        else "La alerta llegará a todos los conductores en ruta. ¿Continuar?"
                    )
                    .setPositiveButton("Enviar") { _, _ -> enviar(peticion, btnEnviar, etTitulo, etMensaje) }
                    .setNegativeButton("Cancelar", null)
                    .show()
            } else {
                enviar(peticion, btnEnviar, etTitulo, etMensaje)
            }
        }
    }

    private fun crearAdaptador(opciones: List<String>): ArrayAdapter<String> =
        ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, opciones).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun cargarConductores(spinner: Spinner) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.getDrivers(null) }) {
                is ApiResult.Success -> {
                    conductores = resultado.data.orEmpty()
                    spinner.adapter = crearAdaptador(conductores.map { "${it.nombre} (${it.rut})" })
                }
                is ApiResult.Failure -> {
                    if (resultado.code == 401) manejarError(resultado)
                }
            }
        }
    }

    private fun enviar(
        peticion: NotificationRequest,
        boton: Button,
        etTitulo: TextInputEditText,
        etMensaje: TextInputEditText
    ) {
        boton.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            when (val resultado = safeApiCall { RetrofitClient.adminApi.sendNotification(peticion) }) {
                is ApiResult.Success -> {
                    // El servidor informa a cuántos conductores en turno llegó la alerta
                    toastLargo(resultado.data?.message ?: "Alerta enviada")
                    etTitulo.setText("")
                    etMensaje.setText("")
                }
                is ApiResult.Failure -> manejarError(resultado)
            }
            boton.isEnabled = true
        }
    }

    // ---------- Mensajes recibidos ----------

    private fun cargarMensajes(contenedor: LinearLayout, titulo: TextView) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.getMessages(null) }) {
                is ApiResult.Success -> {
                    val mensajes = r.data.orEmpty()
                    val sinLeer = mensajes.count { it.leido_en == null }
                    titulo.text = if (sinLeer > 0) "Mensajes recibidos ($sinLeer nuevos)" else "Mensajes recibidos"
                    contenedor.removeAllViews()
                    if (mensajes.isEmpty()) {
                        contenedor.addView(textoSimple("No hay mensajes todavía."))
                    }
                    mensajes.forEach { contenedor.addView(tarjetaMensaje(it, contenedor, titulo)) }
                }
                is ApiResult.Failure -> {
                    contenedor.removeAllViews()
                    contenedor.addView(textoSimple(r.message))
                    if (r.code == 401) manejarError(r)
                }
            }
        }
    }

    private fun tarjetaMensaje(m: MensajeCentralDto, contenedor: LinearLayout, titulo: TextView): View {
        val ctx = requireContext()
        val densidad = resources.displayMetrics.density
        val nuevo = m.leido_en == null
        val tarjeta = MaterialCardView(ctx).apply {
            radius = 14 * densidad
            cardElevation = 0f
            strokeWidth = (1 * densidad).toInt()
            strokeColor = if (nuevo) ContextCompat.getColor(ctx, R.color.conatacoch_verde) else Color.parseColor("#E2E8F0")
            setCardBackgroundColor(if (nuevo) ContextCompat.getColor(ctx, R.color.conatacoch_verde_claro) else Color.parseColor("#F8FAFC"))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (8 * densidad).toInt()
            }
        }
        val caja = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (12 * densidad).toInt()
            setPadding(p, p, p, p)
        }
        val quien = if (m.origen == "conductor") {
            listOfNotNull(m.conductor, m.patente?.let { "patente $it" }, m.linea?.let { "línea $it" }).joinToString(" · ")
        } else {
            "Pasajero" + (m.contacto?.let { " · $it" } ?: "")
        }
        caja.addView(TextView(ctx).apply {
            text = (if (m.origen == "conductor") "AVISO DE CONDUCTOR" else "SOPORTE PASAJERO") + (if (nuevo) " · NUEVO" else "")
            setTextColor(ContextCompat.getColor(ctx, R.color.conatacoch_verde_oscuro))
            textSize = 11f
            setTypeface(typeface, Typeface.BOLD)
        })
        caja.addView(TextView(ctx).apply {
            text = m.mensaje
            setTextColor(ContextCompat.getColor(ctx, R.color.conatacoch_negro))
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        caja.addView(TextView(ctx).apply {
            text = "$quien\n${Formato.fechaHora(m.creado_en)}"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 12f
        })
        tarjeta.addView(caja)
        tarjeta.setOnClickListener { accionesDeMensaje(m, contenedor, titulo) }
        return tarjeta
    }

    private fun accionesDeMensaje(m: MensajeCentralDto, contenedor: LinearLayout, titulo: TextView) {
        val opciones = mutableListOf<Pair<String, () -> Unit>>()
        if (m.leido_en == null) opciones.add("Marcar como leído" to { marcarLeido(m.id_mensaje, contenedor, titulo) })
        if (m.latitude != null && m.longitude != null) {
            opciones.add("Ver ubicación en Google Maps" to {
                abrir(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${m.latitude},${m.longitude}?q=${m.latitude},${m.longitude}")))
            })
        }
        m.contacto?.takeIf { it.any { c -> c.isDigit() } && !it.contains("@") }?.let { tel ->
            opciones.add("Llamar a $tel" to { abrir(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${tel.replace(" ", "")}"))) })
        }
        if (opciones.isEmpty()) return
        AlertDialog.Builder(requireContext())
            .setTitle(if (m.origen == "conductor") RutaLogica.AVISOS_CENTRAL.firstOrNull { it.first == m.tipo }?.second ?: "Aviso" else "Mensaje de soporte")
            .setItems(opciones.map { it.first }.toTypedArray()) { _, i -> opciones[i].second() }
            .show()
    }

    private fun marcarLeido(id: Int, contenedor: LinearLayout, titulo: TextView) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val r = safeApiCall { RetrofitClient.adminApi.markMessageRead(id) }) {
                is ApiResult.Success -> cargarMensajes(contenedor, titulo)
                is ApiResult.Failure -> manejarError(r)
            }
        }
    }

    private fun abrir(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            toast("No hay una app en este teléfono para abrir eso.")
        }
    }

    private fun textoSimple(texto: String) = TextView(requireContext()).apply {
        text = texto
        setTextColor(Color.parseColor("#64748B"))
        textSize = 13f
    }
}
