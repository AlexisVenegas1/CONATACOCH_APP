package com.example.conatacochapp.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda el token del conductor cifrado con AES-GCM. La llave vive en el Android Keystore
 * y no se puede extraer del teléfono, así que el archivo de preferencias solo no sirve de nada.
 *
 * Se usa para el acceso con huella: la huella desbloquea el token que quedó guardado
 * después de un inicio de sesión con correo y contraseña.
 */
object SecureTokenStore {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "conatacoch_driver_token_key"
    private const val PREFS = "conatacoch_secure"
    private const val KEY_TOKEN = "driver_token"
    private const val KEY_NOMBRE = "driver_nombre"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12

    class SesionGuardada(val token: String, val nombre: String)

    fun guardarSesionConductor(context: Context, token: String, nombre: String) {
        val cifrado = try {
            cifrar(token)
        } catch (e: Exception) {
            // Si el teléfono no permite cifrar, no se guarda nada: la huella quedará desactivada.
            borrar(context)
            return
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TOKEN, cifrado)
            .putString(KEY_NOMBRE, nombre)
            .apply()
    }

    /** Devuelve la sesión guardada, o null si no hay o no se puede descifrar. */
    fun leerSesionConductor(context: Context): SesionGuardada? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cifrado = prefs.getString(KEY_TOKEN, null) ?: return null
        val nombre = prefs.getString(KEY_NOMBRE, null) ?: "Conductor"
        return try {
            SesionGuardada(descifrar(cifrado), nombre)
        } catch (e: Exception) {
            // La llave cambió o el dato se dañó: se descarta.
            borrar(context)
            null
        }
    }

    fun borrar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun obtenerLlave(): SecretKey {
        val almacen = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        val existente = almacen.getKey(ALIAS, null) as? SecretKey
        if (existente != null) return existente

        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generador.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generador.generateKey()
    }

    private fun cifrar(texto: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtenerLlave())
        val cifrado = cipher.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + cifrado, Base64.NO_WRAP)
    }

    private fun descifrar(codificado: String): String {
        val bytes = Base64.decode(codificado, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, IV_BYTES)
        val cifrado = bytes.copyOfRange(IV_BYTES, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, obtenerLlave(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cifrado), Charsets.UTF_8)
    }
}
