package com.example.conatacochapp.data.network

import android.content.Context
import com.example.conatacochapp.data.local.Preferencias

/**
 * Sesión del pasajero anónimo. El token se guarda en el teléfono para que el historial ("Mis viajes")
 * y la reserva en curso se conserven al cerrar y abrir la app. Dura 7 días; después se crea otro.
 */
object PassengerSession {
    @Volatile
    var token: String? = null

    val isLoggedIn: Boolean
        get() = !token.isNullOrBlank()

    fun cargar(context: Context) {
        if (token.isNullOrBlank()) token = Preferencias(context).tokenPasajero
    }

    fun guardar(context: Context, nuevo: String?) {
        token = nuevo
        Preferencias(context).tokenPasajero = nuevo
    }

    fun borrar(context: Context) = guardar(context, null)
}
