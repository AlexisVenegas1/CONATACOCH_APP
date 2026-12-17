package com.example.conatacochapp.ui.admin

import android.text.InputType
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.VehiculoDto
import com.example.conatacochapp.data.network.VehiculoRequest
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.comun.Comunas
import com.example.conatacochapp.ui.comun.Hoja
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Ficha del auto (CRUD de automóviles) con los campos mínimos del protocolo: patente, marca, modelo, año,
 * combustible y capacidad, más el permiso de circulación, la revisión técnica y el SOAP con sus vencimientos.
 * Valida lo mismo que el servidor.
 */
class FormularioAuto(
    private val fragmento: Fragment,
    private val existente: VehiculoDto?,
    private val lineaSugerida: String? = null,
    private val alGuardar: () -> Unit
) {
    constructor(fragmento: Fragment, existente: VehiculoDto?, alGuardar: () -> Unit) :
        this(fragmento, existente, null, alGuardar)

    private val actividad = fragmento.requireActivity()

    private lateinit var etPatente: TextInputEditText
    private lateinit var etMarca: TextInputEditText
    private lateinit var etModelo: TextInputEditText
    private lateinit var etAnio: TextInputEditText
    private lateinit var etCapacidad: TextInputEditText
    private lateinit var etFolio: TextInputEditText
    private lateinit var etPermisoComuna: TextInputEditText
    private lateinit var etPermisoFecha: TextInputEditText
    private lateinit var etPermisoVenc: TextInputEditText
    private lateinit var etRevisionPlanta: TextInputEditText
    private lateinit var etRevisionComuna: TextInputEditText
    private lateinit var etRevisionVenc: TextInputEditText
    private lateinit var etSoapCompania: TextInputEditText
    private lateinit var etSoapPrima: TextInputEditText
    private lateinit var etSoapVenc: TextInputEditText

    fun mostrar() {
        val e = existente
        val hoja = Hoja(actividad).titulo(
            if (e == null) "Nuevo auto" else "Auto ${AdminFormat.patenteLegible(e.patente)}",
            if (e?.origen == "rnt") "Inscrito en el registro del Ministerio" + (e?.fecha_ingreso_rnt?.let { " desde el ${AdminFormat.fechaChilena(it)}" } ?: "")
            else "Ficha del automóvil según el protocolo de CONATACOCH"
        )

        hoja.seccion("Datos del auto")
        etPatente = hoja.campo("Patente (ej: BXPS99)", e?.patente.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, maximo = 8)
        etMarca = hoja.campo("Marca", e?.marca.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, maximo = 40)
        etModelo = hoja.campo("Modelo", e?.modelo.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, maximo = 60)
        etAnio = hoja.campo("Año", e?.anio?.toString().orEmpty(), InputType.TYPE_CLASS_NUMBER, maximo = 4)
        val grupoCombustible = hoja.opciones("Combustible", COMBUSTIBLES, e?.combustible ?: "Gasolina")
        etCapacidad = hoja.campo("Capacidad (pasajeros)", (e?.capacidad ?: 4).toString(), InputType.TYPE_CLASS_NUMBER, maximo = 1)
        etFolio = hoja.campo("Folio de la ruta (ej: 236001 para la línea 6001)", e?.folio ?: lineaSugerida.orEmpty(), maximo = 20)
        hoja.texto("En la app se reservan hasta 4 asientos aunque el auto tenga más capacidad.", tamano = 12f)

        hoja.seccion("Permiso de circulación")
        etPermisoComuna = hoja.campoLista("Comuna que lo otorgó", Comunas.oficial(e?.permiso_comuna) ?: e?.permiso_comuna,
            Comunas.REGION_METROPOLITANA)
        etPermisoFecha = hoja.campoFecha("Fecha de otorgamiento", e?.permiso_fecha)
        etPermisoVenc = hoja.campoFecha("Vencimiento", e?.permiso_vencimiento)

        hoja.seccion("Revisión técnica")
        etRevisionPlanta = hoja.campo("Planta de revisión", e?.revision_planta.orEmpty(), maximo = 100)
        etRevisionComuna = hoja.campoLista("Comuna", Comunas.oficial(e?.revision_comuna) ?: e?.revision_comuna,
            Comunas.REGION_METROPOLITANA)
        etRevisionVenc = hoja.campoFecha("Vencimiento", e?.revision_vencimiento)

        hoja.seccion("SOAP")
        etSoapCompania = hoja.campo("Compañía de seguros", e?.soap_compania.orEmpty(),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS, maximo = 80)
        etSoapPrima = hoja.campo("Prima (pesos)", e?.soap_prima?.toString().orEmpty(), InputType.TYPE_CLASS_NUMBER, maximo = 7)
        etSoapVenc = hoja.campoFecha("Vencimiento", e?.soap_vencimiento)
        hoja.texto("Un auto con algún documento vencido no puede salir a turno.", tamano = 12f)

        var activo = e?.activo ?: true
        if (e != null) {
            hoja.seccion("Estado")
            hoja.interruptor("Auto activo", "Apágalo para darlo de baja sin borrar su historial.", activo) { activo = it }
        }

        val error = hoja.error()
        hoja.boton("Guardar") { boton -> guardar(hoja, boton, error, Hoja.seleccion(grupoCombustible), activo) }
        hoja.boton("Cancelar", Hoja.Estilo.SECUNDARIO) { hoja.cerrar() }
        hoja.mostrar()
    }

    private fun guardar(hoja: Hoja, boton: View, error: TextView, combustible: String?, activo: Boolean) {
        val campos = listOf(etPatente, etMarca, etModelo, etAnio, etCapacidad, etFolio, etPermisoComuna, etPermisoFecha,
            etPermisoVenc, etRevisionPlanta, etRevisionComuna, etRevisionVenc, etSoapCompania, etSoapPrima, etSoapVenc)
        campos.forEach { Hoja.capaDe(it)?.error = null }
        error.visibility = View.GONE

        fun texto(et: TextInputEditText) = et.text?.toString()?.trim().orEmpty()
        fun opcional(et: TextInputEditText) = texto(et).ifEmpty { null }
        val hoy = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        val anioMaximo = Calendar.getInstance().get(Calendar.YEAR) + 1
        val problemas = mutableListOf<Pair<TextInputEditText, String>>()
        fun exigir(et: TextInputEditText, ok: Boolean, mensaje: String) { if (!ok) problemas.add(et to mensaje) }

        val patente = AdminFormat.normalizarPatente(texto(etPatente))
        val anio = texto(etAnio).toIntOrNull()
        val capacidad = texto(etCapacidad).toIntOrNull()
        val folio = opcional(etFolio)
        val permisoFecha = opcional(etPermisoFecha)
        val permisoVenc = opcional(etPermisoVenc)
        val prima = opcional(etSoapPrima)?.toIntOrNull()

        exigir(etPatente, patente != null, "Formato BBBB10 o BB1000")
        exigir(etMarca, texto(etMarca).isNotEmpty(), "Ingresa la marca")
        exigir(etModelo, texto(etModelo).isNotEmpty(), "Ingresa el modelo")
        exigir(etAnio, anio != null && anio in 1990..anioMaximo, "Entre 1990 y $anioMaximo")
        exigir(etCapacidad, capacidad != null && capacidad in 1..8, "De 1 a 8 pasajeros")
        exigir(etFolio, folio == null || folio.all { it.isLetterOrDigit() || it == '-' }, "Solo números, letras o guion")
        exigir(etPermisoFecha, permisoFecha == null || permisoFecha <= hoy, "No puede ser futura")
        exigir(etPermisoVenc, permisoVenc == null || permisoFecha == null || permisoVenc > permisoFecha, "Debe ser posterior al otorgamiento")
        exigir(etPermisoVenc, permisoVenc != null || (opcional(etPermisoComuna) == null && permisoFecha == null), "Falta el vencimiento")
        exigir(etRevisionVenc, opcional(etRevisionVenc) != null || (opcional(etRevisionPlanta) == null && opcional(etRevisionComuna) == null), "Falta el vencimiento")
        exigir(etPermisoComuna, opcional(etPermisoComuna) == null || Comunas.oficial(texto(etPermisoComuna)) != null, "Elige la comuna de la lista")
        exigir(etRevisionComuna, opcional(etRevisionComuna) == null || Comunas.oficial(texto(etRevisionComuna)) != null, "Elige la comuna de la lista")
        exigir(etSoapPrima, opcional(etSoapPrima) == null || (prima != null && prima in 1..1_000_000), "Monto en pesos mayor que 0")
        exigir(etSoapVenc, opcional(etSoapVenc) != null || (opcional(etSoapCompania) == null && opcional(etSoapPrima) == null), "Falta el vencimiento")

        if (problemas.isNotEmpty()) {
            problemas.forEach { (et, mensaje) -> if (Hoja.capaDe(et)?.error == null) Hoja.capaDe(et)?.error = mensaje }
            error.text = "Revisa los campos marcados (${problemas.size})."
            error.visibility = View.VISIBLE
            return
        }

        val peticion = VehiculoRequest(
            patente = patente!!,
            marca = texto(etMarca),
            modelo = texto(etModelo),
            anio = anio!!,
            combustible = combustible ?: "Gasolina",
            capacidad = capacidad!!,
            folio = folio,
            permiso_comuna = opcional(etPermisoComuna),
            permiso_fecha = permisoFecha,
            permiso_vencimiento = permisoVenc,
            revision_planta = opcional(etRevisionPlanta),
            revision_comuna = opcional(etRevisionComuna),
            revision_vencimiento = opcional(etRevisionVenc),
            soap_compania = opcional(etSoapCompania),
            soap_prima = prima,
            soap_vencimiento = opcional(etSoapVenc),
            activo = activo
        )

        boton.isEnabled = false
        fragmento.viewLifecycleOwner.lifecycleScope.launch {
            val id = existente?.id_vehiculo
            val r = if (id != null) safeApiCall { RetrofitClient.adminApi.updateVehicle(id, peticion) }
            else safeApiCall { RetrofitClient.adminApi.createVehicle(peticion) }
            boton.isEnabled = true
            when (r) {
                is ApiResult.Success -> {
                    hoja.cerrar()
                    fragmento.toast(if (id != null) "Auto actualizado" else "Auto agregado")
                    alGuardar()
                }
                is ApiResult.Failure -> {
                    if (r.code == 401) fragmento.manejarError(r)
                    // Ej: 409 si la patente ya está registrada. La hoja queda abierta para corregir.
                    error.text = r.message
                    error.visibility = View.VISIBLE
                }
            }
        }
    }

    companion object {
        /** Los mismos valores que acepta el servidor (y que trae el registro del Ministerio). */
        val COMBUSTIBLES = listOf(
            "Gasolina", "Diésel", "GLP", "GNC", "Eléctrico", "Híbrido (eléctrico y gasolina)", "Dual (GLP y gasolina)"
        )
    }
}
