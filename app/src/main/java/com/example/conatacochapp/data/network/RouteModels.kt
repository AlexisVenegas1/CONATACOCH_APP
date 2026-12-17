package com.example.conatacochapp.data.network

/** Punto del trazado tal como lo guarda el servidor. */
data class RoutePoint(
    val lat: Double = 0.0,
    val lng: Double = 0.0
)

data class RouteDto(
    val nombre: String = "",
    val puntos: List<RoutePoint> = emptyList()
)
