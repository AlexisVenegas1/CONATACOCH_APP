package com.example.conatacochapp.data.local.entities

// El molde para el objeto "user" que viene dentro del JSON desde server.js
data class UserResponse(
    val id_conductor: Int? = null,
    val id_pasajero: Int? = null,
    val id: Int? = null,
    val nombre: String? = null,
    val name: String? = null,
    val rut: String? = null,
    val correo: String? = null,
    val email: String? = null,
    val clase_licencia_a2_a3: String? = null,
    val is_driver: Boolean? = null
) {
    val displayId: Int
        get() = id_conductor ?: id_pasajero ?: id ?: 0

    val displayName: String
        get() = nombre ?: name ?: "Usuario"
}

// El molde principal de la respuesta del servidor Node.js
data class AuthResponse(
    val message: String? = null,
    val token: String? = null,
    val user: UserResponse? = null
)
