package com.example.conatacochapp.data.network

import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Recibe la posición del colectivo en tiempo real. Si se corta la conexión,
 * reintenta cada 3 segundos hasta que se llame a [disconnect].
 */
class TrackingWebSocketManager(private val onLocationReceived: (Double, Double) -> Unit) {

    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
    private val handler = Handler(Looper.getMainLooper())
    private var webSocket: WebSocket? = null
    private var tripId: String? = null

    @Volatile
    private var cerrado = false

    fun connectToTrip(tripId: String) {
        this.tripId = tripId
        cerrado = false
        abrir()
    }

    private fun abrir() {
        val id = tripId ?: return
        val request = Request.Builder()
            .url("${ServerConfig.WS_URL}tracking/$id")
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val json = JSONObject(text)
                    // Se envían las coordenadas recibidas de vuelta a la pantalla
                    onLocationReceived(json.getDouble("latitude"), json.getDouble("longitude"))
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                reconectar()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!cerrado) reconectar()
            }
        })
    }

    private fun reconectar() {
        if (cerrado) return
        handler.postDelayed({ if (!cerrado) abrir() }, 3000L)
    }

    fun disconnect() {
        cerrado = true
        handler.removeCallbacksAndMessages(null)
        webSocket?.close(1000, "Viaje Finalizado")
        webSocket = null
    }
}
