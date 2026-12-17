package com.example.conatacochapp.ui.admin

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.conatacochapp.data.network.ApiResult
import com.example.conatacochapp.data.network.RetrofitClient
import com.example.conatacochapp.data.network.safeApiCall
import com.example.conatacochapp.ui.comun.Hoja
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reportes de fallos de documentación para la central (entrega final): conductores con la licencia de conducir
 * vencida o por vencer en 30 días, y autos con permiso de circulación, revisión técnica o SOAP vencidos. Cada uno en
 * PDF (con el logo, para enviar o imprimir) o en Excel (para filtrar y hacer seguimiento). Se abre desde el Resumen y
 * desde Reportes del menú del administrador.
 */
class ReportesFallos(private val fragmento: Fragment) {

    enum class Reporte(val titulo: String, val archivo: String, val asunto: String, val cuerpo: String) {
        LICENCIAS(
            "Licencias por vencer (30 días)",
            "licencias_por_vencer",
            "CONATACOCH: conductores con licencia de conducir por vencer",
            "Adjunto el reporte de la plataforma CONATACOCH con los conductores cuya licencia de conducir vence en los " +
                "próximos 30 días y los que ya la tienen vencida, para contactarlos y regularizar su situación."
        ),
        DOCUMENTOS(
            "Autos con documentos vencidos",
            "autos_documentos_vencidos",
            "CONATACOCH: vehículos con documentación vencida",
            "Adjunto el reporte de la plataforma CONATACOCH con los vehículos que tienen el permiso de circulación, " +
                "la revisión técnica o el SOAP vencidos, y los que vencen en los próximos 30 días."
        )
    }

    enum class Formato(val extension: String, val mime: String, val nombre: String) {
        PDF("pdf", "application/pdf", "PDF"),
        EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel")
    }

    private val actividad get() = fragmento.requireActivity()

    /** Hoja con los totales de hoy y un botón por reporte y formato. */
    fun mostrar() {
        val hoja = Hoja(actividad).titulo(
            "Reportes de fallos",
            "Licencias y documentos de los autos con los datos de hoy. PDF para enviar o imprimir; Excel para filtrar."
        )
        val totales = hoja.contenedor()
        hoja.en(totales).texto("Cargando totales...")
        hoja.seccion("Conductores: licencia de conducir")
        hoja.boton("${Reporte.LICENCIAS.titulo} · PDF") { generar(Reporte.LICENCIAS, Formato.PDF, it) }
        hoja.boton("${Reporte.LICENCIAS.titulo} · Excel", Hoja.Estilo.SECUNDARIO) { generar(Reporte.LICENCIAS, Formato.EXCEL, it) }
        hoja.seccion("Autos: permiso, revisión técnica y SOAP")
        hoja.boton("${Reporte.DOCUMENTOS.titulo} · PDF") { generar(Reporte.DOCUMENTOS, Formato.PDF, it) }
        hoja.boton("${Reporte.DOCUMENTOS.titulo} · Excel", Hoja.Estilo.SECUNDARIO) { generar(Reporte.DOCUMENTOS, Formato.EXCEL, it) }
        hoja.mostrar()
        fragmento.viewLifecycleOwner.lifecycleScope.launch {
            val r = safeApiCall { RetrofitClient.adminApi.getSummary() }
            totales.removeAllViews()
            val resumen = (r as? ApiResult.Success)?.data ?: return@launch
            hoja.en(totales).cifras(
                "Licencias por vencer" to resumen.licencias_por_vencer.toString(),
                "Licencias vencidas" to resumen.licencias_vencidas.toString(),
                "Autos con documentos vencidos" to resumen.autos_documentos_vencidos.toString()
            )
        }
    }

    private suspend fun descargar(reporte: Reporte, formato: Formato): Response<ResponseBody> {
        val api = RetrofitClient.adminApi
        return when (reporte) {
            Reporte.LICENCIAS -> if (formato == Formato.PDF) api.getPdfLicencias() else api.getExcelLicencias()
            Reporte.DOCUMENTOS -> if (formato == Formato.PDF) api.getPdfDocumentosVencidos() else api.getExcelDocumentosVencidos()
        }
    }

    /** Descarga el archivo que arma el servidor, lo guarda en la caché de la app y ofrece enviarlo, abrirlo o compartirlo. */
    private fun generar(reporte: Reporte, formato: Formato, boton: MaterialButton) {
        val textoBoton = boton.text
        boton.isEnabled = false
        boton.text = "Generando ${formato.nombre}..."
        val contexto = actividad.applicationContext
        fragmento.viewLifecycleOwner.lifecycleScope.launch {
            val respuesta = safeApiCall { descargar(reporte, formato) }
            val archivo: File? = when (respuesta) {
                is ApiResult.Success -> withContext(Dispatchers.IO) {
                    try {
                        val carpeta = File(contexto.cacheDir, "reportes").apply { mkdirs() }
                        val destino = File(carpeta, "${reporte.archivo}_${hoy()}.${formato.extension}")
                        respuesta.data?.use { cuerpo -> destino.outputStream().use { cuerpo.byteStream().copyTo(it) } }
                        destino.takeIf { it.length() > 0 }
                    } catch (e: IOException) {
                        null
                    }
                }
                is ApiResult.Failure -> {
                    if (respuesta.code == 401) fragmento.manejarError(respuesta) else fragmento.toast(respuesta.message)
                    null
                }
            }
            boton.isEnabled = true
            boton.text = textoBoton
            if (archivo != null) ofrecer(reporte, formato, archivo)
            else if (respuesta is ApiResult.Success) fragmento.toast("No se pudo guardar el archivo.")
        }
    }

    private fun ofrecer(reporte: Reporte, formato: Formato, archivo: File) {
        val uri = FileProvider.getUriForFile(actividad, "${actividad.packageName}.archivos", archivo)
        val hoja = Hoja(actividad).titulo("${formato.nombre} listo", "${reporte.titulo} · ${AdminFormat.fechaChilena(hoy())}")
        hoja.boton("Enviar por correo") {
            hoja.cerrar()
            enviar(reporte, formato, uri, soloCorreo = true)
        }
        hoja.boton("Abrir ${formato.nombre}", Hoja.Estilo.SECUNDARIO) {
            hoja.cerrar()
            abrir(reporte, formato, uri)
        }
        hoja.boton("Compartir por otra app", Hoja.Estilo.SECUNDARIO) {
            hoja.cerrar()
            enviar(reporte, formato, uri, soloCorreo = false)
        }
        hoja.mostrar()
    }

    private fun enviar(reporte: Reporte, formato: Formato, uri: Uri, soloCorreo: Boolean) {
        val intento = Intent(Intent.ACTION_SEND).apply {
            type = formato.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${reporte.asunto} (${AdminFormat.fechaChilena(hoy())})")
            putExtra(Intent.EXTRA_TEXT, reporte.cuerpo)
            // ClipData asegura que la app de correo reciba el permiso de leer el adjunto.
            clipData = ClipData.newRawUri(reporte.archivo, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (soloCorreo) selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        }
        try {
            fragmento.startActivity(Intent.createChooser(intento, if (soloCorreo) "Enviar por correo" else "Compartir ${formato.nombre}"))
        } catch (e: ActivityNotFoundException) {
            if (soloCorreo) enviar(reporte, formato, uri, soloCorreo = false)
            else fragmento.toast("No hay una app para compartir el archivo.")
        }
    }

    private fun abrir(reporte: Reporte, formato: Formato, uri: Uri) {
        val ver = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, formato.mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            fragmento.startActivity(ver)
        } catch (e: ActivityNotFoundException) {
            val app = if (formato == Formato.PDF) "un lector de PDF" else "una app de hojas de cálculo (Excel o Google Sheets)"
            fragmento.toast("No hay $app en este celular. Se abre la opción de compartir.")
            enviar(reporte, formato, uri, soloCorreo = false)
        }
    }

    private fun hoy(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
}
