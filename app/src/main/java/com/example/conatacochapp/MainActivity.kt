package com.example.conatacochapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.data.local.SecureTokenStore
import com.example.conatacochapp.data.network.AdminSession
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.DriverSession
import com.example.conatacochapp.data.network.LoginRequest
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvError: TextView
    private lateinit var btnLogin: Button
    private lateinit var btnHuella: Button
    private lateinit var btnAdmin: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        tvError = findViewById(R.id.tvError)
        btnLogin = findViewById(R.id.btnLogin)
        btnHuella = findViewById(R.id.btnHuella)
        btnAdmin = findViewById(R.id.btnAdmin)
        val btnPasajeroAnonimo = findViewById<Button>(R.id.btnPasajeroAnonimo)

        // 1. INICIO DE SESIÓN DE CONDUCTORES (server.js + PostgreSQL)
        btnLogin.setOnClickListener {
            val correo = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (correo.isEmpty() || password.isEmpty()) {
                mostrarError("Ingresa tu correo y contraseña.")
                return@setOnClickListener
            }
            iniciarSesionConductor(correo, password)
        }

        // 2. ACCESO CON HUELLA: solo desbloquea una sesión que ya se inició con correo y contraseña
        btnHuella.setOnClickListener {
            comprobarEIniciarBiometria()
        }

        // 3. PASAJERO ANÓNIMO (no necesita cuenta: si el servidor no responde, igual puede ver el mapa)
        btnPasajeroAnonimo.setOnClickListener {
            ocultarError()
            lifecycleScope.launch {
                val resultado = safeApiCall { RetrofitClient.apiService.createAnonymousPassenger() }
                val mensaje = if (resultado is ApiResult.Success) "Acceso Pasajero. Abriendo Mapa..." else "Abriendo Mapa..."
                Toast.makeText(this@MainActivity, mensaje, Toast.LENGTH_SHORT).show()
                abrirMapaPasajero()
            }
        }

        // 4. INICIO DE SESIÓN DE ADMINISTRADOR (HU-11)
        btnAdmin.setOnClickListener {
            val correo = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (correo.isEmpty() || password.isEmpty()) {
                mostrarError("Ingresa tu correo y contraseña.")
                return@setOnClickListener
            }
            iniciarSesionAdmin(correo, password)
        }
    }

    /**
     * El panel del conductor solo se abre si el servidor valida las credenciales y entrega un token.
     * Si el servidor falla o no hay conexión se muestra el error: no existe modo "directo" ni offline.
     */
    private fun iniciarSesionConductor(correo: String, password: String) {
        ocultarError()
        bloquearBotones(true)

        lifecycleScope.launch {
            val resultado = safeApiCall { RetrofitClient.apiService.loginDriver(LoginRequest(correo, password)) }
            bloquearBotones(false)

            when (resultado) {
                is ApiResult.Success -> {
                    val token = resultado.data?.token
                    if (token.isNullOrBlank()) {
                        mostrarError("El servidor no entregó un token de acceso.")
                    } else {
                        val nombre = resultado.data?.user?.displayName ?: "Conductor"
                        DriverSession.token = token
                        DriverSession.nombre = nombre
                        // Queda guardado (cifrado) para poder entrar después con la huella
                        SecureTokenStore.guardarSesionConductor(applicationContext, token, nombre)
                        Toast.makeText(this@MainActivity, "¡Bienvenido $nombre!", Toast.LENGTH_SHORT).show()
                        abrirPanelConductor(nombre)
                    }
                }
                is ApiResult.Failure -> mostrarError(resultado.message)
            }
        }
    }

    /** A diferencia del conductor, el administrador no guarda sesión en el teléfono. */
    private fun iniciarSesionAdmin(correo: String, password: String) {
        ocultarError()
        bloquearBotones(true)

        lifecycleScope.launch {
            val resultado = safeApiCall { RetrofitClient.apiService.loginAdmin(LoginRequest(correo, password)) }
            bloquearBotones(false)

            when (resultado) {
                is ApiResult.Success -> {
                    val token = resultado.data?.token
                    if (token.isNullOrBlank()) {
                        mostrarError("El servidor no entregó un token de acceso.")
                    } else {
                        AdminSession.token = token
                        AdminSession.nombre = resultado.data?.user?.displayName ?: "Administrador"
                        startActivity(Intent(this@MainActivity, AdminActivity::class.java))
                        finish()
                    }
                }
                is ApiResult.Failure -> {
                    mostrarError(
                        if (resultado.code == 404) "Credenciales incorrectas o sin permisos de administrador."
                        else resultado.message
                    )
                }
            }
        }
    }

    private fun comprobarEIniciarBiometria() {
        ocultarError()

        // Sin una sesión previa no hay nada que desbloquear: la huella sola nunca da acceso.
        if (SecureTokenStore.leerSesionConductor(this) == null) {
            mostrarError("Para usar la huella, primero inicia sesión una vez con tu correo y contraseña.")
            return
        }

        val biometricManager = BiometricManager.from(this)
        val autenticadores = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        when (biometricManager.canAuthenticate(autenticadores)) {
            BiometricManager.BIOMETRIC_SUCCESS -> mostrarPromptBiometrico()
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                Toast.makeText(this, "Este dispositivo no cuenta con sensor de huella dactilar.", Toast.LENGTH_LONG).show()
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                Toast.makeText(this, "El sensor de huella dactilar no está disponible temporalmente.", Toast.LENGTH_LONG).show()
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                Toast.makeText(this, "No hay huellas dactilares registradas en el dispositivo.", Toast.LENGTH_LONG).show()
            }
            else -> {
                Toast.makeText(this, "Autenticación por huella no disponible.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun mostrarPromptBiometrico() {
        val executor = ContextCompat.getMainExecutor(this)

        val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                validarSesionGuardada()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                Toast.makeText(this@MainActivity, "Cancelado o Error: $errString", Toast.LENGTH_SHORT).show()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                Toast.makeText(this@MainActivity, "Huella dactilar no reconocida. Intenta de nuevo.", Toast.LENGTH_SHORT).show()
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Autenticación Biométrica")
            .setSubtitle("Escanea tu huella dactilar para ingresar al panel de conductor")
            .setNegativeButtonText("Usar Contraseña")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    /**
     * Con la huella verificada, se confirma con el servidor que el token guardado sigue vigente
     * y que la cuenta sigue activa. Sin esa confirmación no se abre el panel.
     */
    private fun validarSesionGuardada() {
        val guardada = SecureTokenStore.leerSesionConductor(this)
        if (guardada == null) {
            mostrarError("No hay una sesión guardada. Inicia sesión con tu correo y contraseña.")
            return
        }

        bloquearBotones(true)
        DriverSession.token = guardada.token
        DriverSession.nombre = guardada.nombre

        lifecycleScope.launch {
            val resultado = safeApiCall { RetrofitClient.driverApi.me() }
            bloquearBotones(false)

            when (resultado) {
                is ApiResult.Success -> {
                    val nombre = resultado.data?.nombre?.takeIf { it.isNotBlank() } ?: guardada.nombre
                    DriverSession.nombre = nombre
                    Toast.makeText(this@MainActivity, "¡Huella verificada! Bienvenido $nombre.", Toast.LENGTH_SHORT).show()
                    abrirPanelConductor(nombre)
                }
                is ApiResult.Failure -> {
                    DriverSession.clear()
                    if (resultado.code == 401 || resultado.code == 403) {
                        SecureTokenStore.borrar(applicationContext)
                        mostrarError("Tu sesión venció o la cuenta ya no está activa. Ingresa con tu correo y contraseña.")
                    } else {
                        mostrarError("No se pudo verificar tu sesión: ${resultado.message}")
                    }
                }
            }
        }
    }

    private fun bloquearBotones(bloqueado: Boolean) {
        btnLogin.isEnabled = !bloqueado
        btnHuella.isEnabled = !bloqueado
        btnAdmin.isEnabled = !bloqueado
    }

    private fun mostrarError(mensaje: String) {
        tvError.text = mensaje
        tvError.visibility = View.VISIBLE
    }

    private fun ocultarError() {
        tvError.visibility = View.GONE
    }

    private fun abrirPanelConductor(nombreConductor: String) {
        try {
            val intent = Intent(this, DriverActivity::class.java)
            intent.putExtra("NOMBRE_CONDUCTOR", nombreConductor)
            startActivity(intent)
            finish()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error abriendo pantalla conductor: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun abrirMapaPasajero() {
        try {
            val intent = Intent(this, MapActivity::class.java)
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error abriendo mapa: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
