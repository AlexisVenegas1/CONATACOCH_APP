package com.example.conatacochapp.data.network

/**
 * Sesión del administrador en memoria.
 *
 * El token JWT se guarda solo mientras la app está abierta (no se persiste en disco),
 * así un teléfono perdido no deja una sesión de administrador activa.
 */
object AdminSession {
    @Volatile
    var token: String? = null

    @Volatile
    var nombre: String? = null

    val isLoggedIn: Boolean
        get() = !token.isNullOrBlank()

    fun clear() {
        token = null
        nombre = null
    }
}
