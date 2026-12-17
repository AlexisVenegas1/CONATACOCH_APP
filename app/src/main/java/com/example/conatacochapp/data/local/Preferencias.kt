package com.example.conatacochapp.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Preferencias de la app en el teléfono (no son datos sensibles: el token del conductor va cifrado aparte,
 * en SecureTokenStore). El token del pasajero anónimo se guarda aquí para que "Mis viajes" se conserve
 * aunque se cierre la app.
 */
class Preferencias(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("conatacoch_preferencias", Context.MODE_PRIVATE)

    var tokenPasajero: String?
        get() = prefs.getString("token_pasajero", null)
        set(valor) = prefs.edit().putString("token_pasajero", valor).apply()

    /** "rutpay" o "efectivo": se marca primero al reservar. */
    var metodoPagoPreferido: String
        get() = prefs.getString("metodo_pago", "efectivo") ?: "efectivo"
        set(valor) = prefs.edit().putString("metodo_pago", valor).apply()

    /** Correo o número de tu cuenta RutPay (solo para mostrarlo; el pago lo confirma el conductor). */
    var cuentaRutPay: String
        get() = prefs.getString("cuenta_rutpay", "") ?: ""
        set(valor) = prefs.edit().putString("cuenta_rutpay", valor).apply()

    var contactoEmergenciaNombre: String
        get() = prefs.getString("contacto_nombre", "") ?: ""
        set(valor) = prefs.edit().putString("contacto_nombre", valor).apply()

    var contactoEmergenciaTelefono: String
        get() = prefs.getString("contacto_telefono", "") ?: ""
        set(valor) = prefs.edit().putString("contacto_telefono", valor).apply()

    /** Último aviso de la campana que el pasajero ya vio (para el punto verde de "nuevo"). */
    var ultimoAvisoVisto: String
        get() = prefs.getString("ultimo_aviso", "") ?: ""
        set(valor) = prefs.edit().putString("ultimo_aviso", valor).apply()

    /** Pasajero: al abrir la app el mapa se centra en tu ubicación. */
    var centrarAlAbrir: Boolean
        get() = prefs.getBoolean("centrar_al_abrir", true)
        set(valor) = prefs.edit().putBoolean("centrar_al_abrir", valor).apply()

    /** Pasajero: mostrar también el recorrido de regreso en el mapa. */
    var mostrarRegreso: Boolean
        get() = prefs.getBoolean("mostrar_regreso", true)
        set(valor) = prefs.edit().putBoolean("mostrar_regreso", valor).apply()

    /** Conductor: la pantalla no se apaga mientras el panel está abierto. */
    var pantallaEncendida: Boolean
        get() = prefs.getBoolean("pantalla_encendida", true)
        set(valor) = prefs.edit().putBoolean("pantalla_encendida", valor).apply()

    /** Conductor y pasajero: tono corto en los avisos (reserva, colectivo llegó). Se puede apagar; la vibración sigue. */
    var sonidoAvisos: Boolean
        get() = prefs.getBoolean("sonido_avisos", true)
        set(valor) = prefs.edit().putBoolean("sonido_avisos", valor).apply()

    /** Conductor: vibrar cuando llega una reserva. */
    var vibrarReservas: Boolean
        get() = prefs.getBoolean("vibrar_reservas", true)
        set(valor) = prefs.edit().putBoolean("vibrar_reservas", valor).apply()
}
