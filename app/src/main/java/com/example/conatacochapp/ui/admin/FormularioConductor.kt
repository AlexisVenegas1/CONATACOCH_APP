package com.example.conatacochapp.ui.admin

import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.R
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.DriverDto
import com.example.conatacochapp.data.network.DriverRequest
import com.example.conatacochapp.data.network.RegistroConductorDto
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.comun.Comunas
import com.example.conatacochapp.ui.comun.Hoja
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ficha del conductor (RF001) con los datos mínimos del protocolo de la Evaluación Parcial 3 y de la ficha
 * de registro: datos personales, incorporación a CONATACOCH, licencia y, opcional, su auto habitual.
 * Valida lo mismo que el servidor, para avisar el error antes de enviar.
 */
class FormularioConductor(
    private val fragmento: Fragment,
    private val existente: DriverDto?,
    private val alGuardar: () -> Unit
) {
    private val actividad = fragmento.requireActivity()
    private var idRegistro: Int? = existente?.id_registro

    private lateinit var etNombre: TextInputEditText
    private lateinit var etRut: TextInputEditText
    private lateinit var etDireccion: TextInputEditText
    private lateinit var etComuna: TextInputEditText
    private lateinit var etCelular: TextInputEditText
    private lateinit var etDomicilio: TextInputEditText
    private lateinit var etEmergencia: TextInputEditText
    private lateinit var etCorreo: TextInputEditText
    private lateinit var etClave: TextInputEditText
    private lateinit var etIncorporacion: TextInputEditText
    private lateinit var etLinea: TextInputEditText
    private lateinit var etMunicipio: TextInputEditText
    private lateinit var etObtencion: TextInputEditText
    private lateinit var etDuracion: TextInputEditText
    private lateinit var etVencimiento: TextInputEditText
    private lateinit var etPatente: TextInputEditText
    private lateinit var tvVinculo: TextView
    private var vencimientoEditadoAMano = false

    fun mostrar() {
        val hoja = Hoja(actividad).titulo(
            if (existente == null) "Nuevo conductor" else "Editar conductor",
            "Ficha del conductor según el protocolo de CONATACOCH"
        )

        hoja.seccion("Datos personales")
        etNombre = hoja.campo("Nombre completo", existente?.nombre.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME or InputType.TYPE_TEXT_FLAG_CAP_WORDS, maximo = 100)
        tvVinculo = hoja.texto(textoVinculo(existente?.nombre_registro), tamano = 12.5f)
        hoja.boton("Buscar en el registro del Ministerio", Hoja.Estilo.SECUNDARIO) { buscarEnRegistro() }
        etRut = hoja.campo("RUT (ej: 12.345.678-5)", existente?.rut.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, maximo = 12)
        etDireccion = hoja.campo("Dirección", existente?.direccion.orEmpty(), maximo = 150)
        etComuna = hoja.campoLista("Comuna", Comunas.oficial(existente?.comuna) ?: existente?.comuna, Comunas.REGION_METROPOLITANA)
        etCelular = hoja.campo("Fono celular (ej: +56 9 1234 5678)", AdminFormat.telefonoLegible(existente?.fono_celular),
            InputType.TYPE_CLASS_PHONE, maximo = 20)
        etDomicilio = hoja.campo("Fono domicilio (opcional)", AdminFormat.telefonoLegible(existente?.fono_domicilio),
            InputType.TYPE_CLASS_PHONE, maximo = 20)
        etEmergencia = hoja.campo("Fono de emergencia (opcional)", AdminFormat.telefonoLegible(existente?.fono_emergencia),
            InputType.TYPE_CLASS_PHONE, maximo = 20)
        etCorreo = hoja.campo("Correo electrónico", existente?.correo.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, maximo = 100)
        etClave = hoja.campo(
            if (existente == null) "Contraseña (mínimo 8 caracteres)" else "Nueva contraseña (vacío = no cambiarla)",
            "", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, maximo = 72
        )
        hoja.texto("Con su contraseña el conductor activa después el acceso con huella en su teléfono.", tamano = 12f)

        hoja.seccion("CONATACOCH")
        etIncorporacion = hoja.campoFecha("Fecha de incorporación a CONATACOCH", existente?.fecha_incorporacion)
        etLinea = hoja.campo("N° de línea o folio de su ruta (ej: 6001)", existente?.linea.orEmpty(), maximo = 60)
        val estados = listOf("activo", "inactivo", "suspendido")
        val grupoEstado = hoja.opciones("Estado de la cuenta", estados, (existente?.estado ?: "activo").lowercase())

        hoja.seccion("Licencia de conducir")
        val grupoLicencia = hoja.opciones("Clase", listOf("A2", "A3"), existente?.clase_licencia_a2_a3 ?: "A2")
        etMunicipio = hoja.campoLista("Municipio que otorgó la licencia",
            Comunas.oficial(existente?.municipio_licencia) ?: existente?.municipio_licencia, Comunas.REGION_METROPOLITANA)
        etObtencion = hoja.campoFecha("Fecha de obtención", existente?.fecha_obtencion_lic) { recalcularVencimiento() }
        etDuracion = hoja.campo("Duración (años)", existente?.duracion_lic_anios?.toString().orEmpty(),
            InputType.TYPE_CLASS_NUMBER, maximo = 2)
        etDuracion.doAfterTextChanged { recalcularVencimiento() }
        etVencimiento = hoja.campoFecha("Fecha de vencimiento", existente?.fecha_vencimiento_lic) { vencimientoEditadoAMano = true }
        hoja.texto("El vencimiento se calcula solo con la obtención más la duración; puedes corregirlo si es distinto.", tamano = 12f)

        hoja.seccion("Auto habitual (opcional)")
        etPatente = hoja.campo("Patente (ej: BXPS99)", existente?.patente.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, maximo = 8)
        hoja.texto("Cada día el conductor elige con qué auto de su línea sale; este es el que se le propone primero.", tamano = 12f)

        val error = hoja.error()
        hoja.boton("Guardar") { boton -> guardar(hoja, boton, error, Hoja.seleccion(grupoEstado), Hoja.seleccion(grupoLicencia)) }
        hoja.boton("Cancelar", Hoja.Estilo.SECUNDARIO) { hoja.cerrar() }
        hoja.mostrar()
    }

    private fun textoVinculo(nombre: String?): String =
        if (nombre.isNullOrBlank()) "Sin vincular al registro del Ministerio." else "Vinculado al registro: $nombre"

    private fun recalcularVencimiento() {
        if (vencimientoEditadoAMano) return
        val obtencion = etObtencion.text?.toString().orEmpty()
        val anios = etDuracion.text?.toString()?.toIntOrNull() ?: return
        if (obtencion.length == 10 && anios in 1..10) {
            AdminFormat.sumarAnios(obtencion, anios)?.let { etVencimiento.setText(it) }
        }
    }

    /** Busca al conductor en el padrón del registro (por nombre o por línea) y vincula la ficha. */
    private fun buscarEnRegistro() {
        val hoja = Hoja(actividad).titulo("Registro del Ministerio", "Conductores de taxi colectivo inscritos en el registro")
        val etBuscar = hoja.campo("Nombre (mínimo 3 letras) o N° de línea", etNombre.text?.toString().orEmpty())
        val caja = hoja.contenedor()
        hoja.boton("Buscar") {
            val texto = etBuscar.text?.toString()?.trim().orEmpty()
            caja.removeAllViews()
            val h = hoja.en(caja)
            if (texto.length < 3 && texto.none { it.isDigit() }) {
                h.texto("Escribe al menos 3 letras del nombre o el número de la línea.")
                return@boton
            }
            h.texto("Buscando...")
            fragmento.viewLifecycleOwner.lifecycleScope.launch {
                val esLinea = texto.all { it.isDigit() }
                val r = safeApiCall {
                    RetrofitClient.adminApi.getRegistry(if (esLinea) null else texto, if (esLinea) texto else null)
                }
                caja.removeAllViews()
                val res = hoja.en(caja)
                when (r) {
                    is ApiResult.Success -> {
                        val lista = r.data.orEmpty()
                        if (lista.isEmpty()) res.texto("No hay conductores con ese nombre o línea en el registro.")
                        lista.forEach { c -> filaRegistro(res, c, hoja) }
                    }
                    is ApiResult.Failure -> res.texto(r.message)
                }
            }
        }
        hoja.mostrar()
    }

    private fun filaRegistro(h: Hoja, c: RegistroConductorDto, hojaBusqueda: Hoja) {
        val linea = c.nro_linea?.let { "Línea $it" } ?: "Folio ${c.folio}"
        val yaVinculado = c.vinculado_a != null && c.vinculado_a != existente?.id_conductor
        h.fila(
            c.nombre,
            listOfNotNull(linea, c.ruta, c.patente?.let { "auto ${AdminFormat.patenteLegible(it)}" }).joinToString(" · "),
            derecha = if (yaVinculado) "Ya tiene cuenta" else null,
            icono = R.drawable.ic_person,
            colorDerecha = ContextCompat.getColor(actividad, R.color.conatacoch_panico),
            alTocar = if (yaVinculado) null else ({
                idRegistro = c.id_registro
                etNombre.setText(c.nombre)
                if (etLinea.text.isNullOrBlank()) etLinea.setText(c.nro_linea ?: c.folio)
                if (etPatente.text.isNullOrBlank() && c.patente != null) etPatente.setText(c.patente)
                tvVinculo.text = textoVinculo(c.nombre)
                hojaBusqueda.cerrar()
            })
        )
    }

    private fun guardar(hoja: Hoja, boton: View, error: TextView, estado: String?, licencia: String?) {
        val campos = listOf(etNombre, etRut, etDireccion, etComuna, etCelular, etDomicilio, etEmergencia, etCorreo, etClave,
            etIncorporacion, etMunicipio, etObtencion, etDuracion, etVencimiento, etPatente)
        campos.forEach { Hoja.capaDe(it)?.error = null }
        error.visibility = View.GONE

        fun texto(et: TextInputEditText) = et.text?.toString()?.trim().orEmpty()
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        val problemas = mutableListOf<Pair<TextInputEditText, String>>()
        fun exigir(et: TextInputEditText, ok: Boolean, mensaje: String) { if (!ok) problemas.add(et to mensaje) }

        val nombre = texto(etNombre)
        val rut = texto(etRut)
        val celular = AdminFormat.normalizarTelefono(texto(etCelular), movil = true)
        val domicilio = texto(etDomicilio).takeIf { it.isNotEmpty() }
        val emergencia = texto(etEmergencia).takeIf { it.isNotEmpty() }
        val correo = texto(etCorreo)
        val clave = etClave.text?.toString().orEmpty()
        val incorporacion = texto(etIncorporacion)
        val obtencion = texto(etObtencion)
        val duracion = texto(etDuracion).toIntOrNull()
        val vencimiento = texto(etVencimiento)
        val patenteCruda = texto(etPatente)
        val patente = if (patenteCruda.isEmpty()) null else AdminFormat.normalizarPatente(patenteCruda)

        exigir(etNombre, nombre.length in 3..100, "Ingresa el nombre completo")
        // Un RUT guardado que no cambia no se vuelve a validar (cuentas antiguas con dígito verificador incorrecto).
        val rutSinCambios = existente != null && AdminFormat.normalizarRut(rut) == AdminFormat.normalizarRut(existente.rut)
        exigir(etRut, rutSinCambios || AdminFormat.rutValido(rut), "RUT inválido (revisa el dígito verificador)")
        exigir(etDireccion, texto(etDireccion).isNotEmpty(), "Ingresa la dirección")
        exigir(etComuna, Comunas.oficial(texto(etComuna)) != null, "Elige la comuna de la lista")
        exigir(etCelular, celular != null, "Celular chileno de 9 dígitos que empiece con 9")
        exigir(etDomicilio, domicilio == null || AdminFormat.normalizarTelefono(domicilio) != null, "Teléfono de 9 dígitos")
        exigir(etEmergencia, emergencia == null || AdminFormat.normalizarTelefono(emergencia) != null, "Teléfono de 9 dígitos")
        exigir(etCorreo, Patterns.EMAIL_ADDRESS.matcher(correo).matches(), "Correo inválido")
        exigir(etClave, (existente != null && clave.isEmpty()) || clave.length in 8..72, "Mínimo 8 caracteres")
        exigir(etIncorporacion, incorporacion.isNotEmpty() && incorporacion <= hoy, "Elige la fecha (no puede ser futura)")
        exigir(etMunicipio, Comunas.oficial(texto(etMunicipio)) != null, "Elige el municipio de la lista")
        exigir(etObtencion, obtencion.isNotEmpty() && obtencion <= hoy, "Elige la fecha (no puede ser futura)")
        exigir(etDuracion, duracion != null && duracion in 1..10, "Entre 1 y 10 años")
        exigir(etVencimiento, vencimiento.isEmpty() || vencimiento > obtencion, "Debe ser posterior a la obtención")
        exigir(etPatente, patenteCruda.isEmpty() || patente != null, "Formato BBBB10 o BB1000")

        if (problemas.isNotEmpty()) {
            problemas.forEach { (et, mensaje) -> Hoja.capaDe(et)?.error = mensaje }
            error.text = "Revisa los campos marcados (${problemas.size})."
            error.visibility = View.VISIBLE
            return
        }

        val peticion = DriverRequest(
            nombre = nombre,
            rut = AdminFormat.normalizarRut(rut),
            correo = correo,
            password = clave.ifEmpty { null },
            clase_licencia_a2_a3 = licencia ?: "A2",
            patente = patente,
            linea = texto(etLinea).ifEmpty { null },
            estado = estado ?: "activo",
            direccion = texto(etDireccion),
            comuna = texto(etComuna),
            fono_celular = celular,
            fono_domicilio = domicilio,
            fono_emergencia = emergencia,
            fecha_incorporacion = incorporacion,
            municipio_licencia = texto(etMunicipio),
            fecha_obtencion_lic = obtencion,
            duracion_lic_anios = duracion,
            fecha_vencimiento_lic = vencimiento.ifEmpty { null },
            id_registro = idRegistro
        )

        boton.isEnabled = false
        fragmento.viewLifecycleOwner.lifecycleScope.launch {
            val id = existente?.id_conductor
            val r = if (id != null) safeApiCall { RetrofitClient.adminApi.updateDriver(id, peticion) }
            else safeApiCall { RetrofitClient.adminApi.createDriver(peticion) }
            boton.isEnabled = true
            when (r) {
                is ApiResult.Success -> {
                    hoja.cerrar()
                    fragmento.toast(if (id != null) "Conductor actualizado" else "Conductor creado")
                    alGuardar()
                }
                is ApiResult.Failure -> {
                    if (r.code == 401) fragmento.manejarError(r)
                    // Ej: 409 si el RUT o el correo ya existen. La hoja queda abierta para corregir.
                    error.text = r.message
                    error.visibility = View.VISIBLE
                }
            }
        }
    }
}
