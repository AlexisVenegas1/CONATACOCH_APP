package com.example.conatacochapp.data.network

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    // La dirección del servidor se cambia en ServerConfig.

    // Rutas públicas: login y trazado de la ruta.
    val apiService: AuthApiService by lazy {
        Retrofit.Builder()
            .baseUrl(ServerConfig.BASE_URL)
            .client(
                OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AuthApiService::class.java)
    }

    // Panel de administrador: agrega el token del administrador a cada petición.
    val adminApi: AdminApiService by lazy {
        crear(AdminApiService::class.java, clienteConToken { AdminSession.token })
    }

    // Panel del conductor: agrega el token del conductor a cada petición.
    val driverApi: DriverApiService by lazy {
        crear(DriverApiService::class.java, clienteConToken { DriverSession.token })
    }

    // Reservas del pasajero: agrega el token del pasajero anónimo a cada petición.
    val passengerApi: PassengerApiService by lazy {
        crear(PassengerApiService::class.java, clienteConToken { PassengerSession.token })
    }

    private fun clienteConToken(token: () -> String?): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val peticion = chain.request().newBuilder()
                token()?.let { peticion.header("Authorization", "Bearer $it") }
                chain.proceed(peticion.build())
            }
            .build()

    private fun <T> crear(servicio: Class<T>, cliente: OkHttpClient): T =
        Retrofit.Builder()
            .baseUrl(ServerConfig.BASE_URL)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(servicio)
}
