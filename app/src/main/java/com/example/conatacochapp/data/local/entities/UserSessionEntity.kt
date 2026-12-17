package com.example.conatacochapp.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_session")
data class UserSessionEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val email: String,
    val tokenAuth: String, // El JWT que te da tu backend para las peticiones HTTP
    val isDriver: Boolean
)
