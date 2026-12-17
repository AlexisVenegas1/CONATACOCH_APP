package com.example.conatacochapp.data.network

import com.example.conatacochapp.data.local.entities.AuthResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class LoginRequest(
    val correo: String,
    val password: String
)

interface AuthApiService {

    // Ruta para pasajero anónimo
    @POST("api/auth/anonymous-passenger")
    suspend fun createAnonymousPassenger(): Response<AuthResponse>

    // Pasajero con cuenta (opcional): entra con su correo para ver sus viajes en cualquier teléfono
    @POST("api/auth/login-passenger")
    suspend fun loginPassenger(@Body request: LoginRequest): Response<AuthResponse>

    // Ruta para login de conductor en PostgreSQL
    @POST("api/auth/login-driver")
    suspend fun loginDriver(@Body request: LoginRequest): Response<AuthResponse>

    // Ruta para login de administrador (HU-11). Responde con un token JWT.
    @POST("api/auth/login-admin")
    suspend fun loginAdmin(@Body request: LoginRequest): Response<AuthResponse>

    // Trazado vigente de la ruta (público, solo lectura)
    @GET("api/route")
    suspend fun getRoute(): Response<RouteDto>

    // Buscador de rutas de colectivo (público): por número de línea, nombre, calle o comuna
    @GET("api/routes/search")
    suspend fun searchRoutes(@Query("q") consulta: String, @Query("limit") limite: Int): Response<List<RutaBusquedaDto>>

    // Número de colectivo y calles del recorrido
    @GET("api/routes/{folio}")
    suspend fun getRouteDetail(@Path("folio") folio: String): Response<RutaDetalleDto>

    // Colectivos en servicio ahora mismo en esa ruta
    @GET("api/routes/{folio}/colectivos")
    suspend fun getRouteColectivos(@Path("folio") folio: String): Response<List<ColectivoVivoDto>>

    // Rutas que pasan cerca de un punto (usa la latitud y longitud real de los recorridos)
    @GET("api/routes/nearby")
    suspend fun rutasCercanas(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radio") radio: Int,
        @Query("limit") limite: Int
    ): Response<List<RutaBusquedaDto>>

    // Rutas que llevan del origen al destino (pasan primero cerca del origen y después cerca del destino)
    @GET("api/routes/plan")
    suspend fun planDeViaje(
        @Query("olat") origenLat: Double,
        @Query("olng") origenLng: Double,
        @Query("dlat") destinoLat: Double,
        @Query("dlng") destinoLng: Double,
        @Query("radio") radio: Int,
        @Query("limit") limite: Int
    ): Response<List<RutaBusquedaDto>>

    // Versión del servidor
    @GET("api/status")
    suspend fun estadoServidor(): Response<EstadoServidorDto>
}
