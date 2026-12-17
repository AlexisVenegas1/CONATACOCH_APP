package com.example.conatacochapp.data.network

/**
 * Sesión del conductor mientras la app está abierta.
 * Para el acceso con huella, el token también se guarda cifrado (ver SecureTokenStore).
 */
object DriverSession {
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
