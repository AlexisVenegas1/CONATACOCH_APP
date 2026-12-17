package com.example.conatacochapp.data.network

/**
 * Dirección del servidor. Es el único lugar donde hay que cambiarla.
 *
 *  - Servidor en AWS (EC2 con IP elástica): "3.224.140.127:3000".
 *  - Emulador con el backend en tu PC: "10.0.2.2:3000".
 *  - Celular real en la misma Wi-Fi que tu PC: la IP local del PC, por ejemplo "192.168.1.15:3000".
 */
object ServerConfig {
    private const val HOST = "3.224.140.127:3000"

    // Retrofit exige que la URL base termine en "/"
    const val BASE_URL = "http://$HOST/"
    const val WS_URL = "ws://$HOST/"

    /** Se muestra en Configuración para saber a qué servidor está conectada la app. */
    const val DIRECCION = HOST

    /** Viaje al que se conectan los pasajeros y al que transmite el conductor. */
    const val TRIP_ID = "viaje_test_123"
}
