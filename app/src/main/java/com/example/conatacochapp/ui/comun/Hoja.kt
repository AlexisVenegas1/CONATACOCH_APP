package com.example.conatacochapp.ui.comun

import android.app.Activity
import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import com.example.conatacochapp.R
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar
import java.util.Locale

/**
 * Hoja inferior (bottom sheet) con el estilo de CONATACOCH, armada desde código.
 * La usan las pantallas del menú (Mis viajes, Seguridad, Ganancias...) para que todas se vean iguales
 * sin repetir un layout XML por cada una.
 *
 *   Hoja(this).titulo("Mis viajes", "Tus últimas reservas").fila("N° 105", "hoy 14:05").mostrar()
 */
class Hoja private constructor(
    private val actividad: Activity,
    destino: LinearLayout?,
    padre: BottomSheetDialog?
) {
    constructor(actividad: Activity) : this(actividad, null, null)

    /** El diálogo de esta hoja (las hojas creadas con [en] comparten el de su hoja principal). */
    val dialogo: BottomSheetDialog = padre ?: BottomSheetDialog(actividad)

    private val contenido: LinearLayout = destino ?: LinearLayout(actividad).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), dp(28))
    }

    private val negro = ContextCompat.getColor(actividad, R.color.conatacoch_negro)
    private val verde = ContextCompat.getColor(actividad, R.color.conatacoch_verde)
    private val verdeOscuro = ContextCompat.getColor(actividad, R.color.conatacoch_verde_oscuro)
    private val gris = Color.parseColor("#64748B")

    init {
        if (destino == null) {
            val tirador = View(actividad).apply {
                background = ContextCompat.getDrawable(actividad, R.drawable.shape_drag_handle)
            }
            val raiz = LinearLayout(actividad).apply {
                orientation = LinearLayout.VERTICAL
                addView(tirador, LinearLayout.LayoutParams(dp(40), dp(5)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = dp(10)
                })
                addView(contenido)
            }
            val desplazable = NestedScrollView(actividad).apply { addView(raiz) }
            dialogo.setContentView(desplazable)
            dialogo.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            dialogo.behavior.skipCollapsed = true
        }
    }

    fun dp(valor: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, valor.toFloat(), actividad.resources.displayMetrics).toInt()

    // ---------- Textos ----------

    fun titulo(texto: String, subtitulo: String? = null): Hoja {
        contenido.addView(TextView(actividad).apply {
            text = texto
            setTextColor(negro)
            textSize = 21f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(10), 0, 0)
        })
        if (!subtitulo.isNullOrBlank()) {
            contenido.addView(TextView(actividad).apply {
                text = subtitulo
                setTextColor(gris)
                textSize = 13f
                setPadding(0, dp(2), 0, 0)
            })
        }
        espacio(10)
        return this
    }

    fun seccion(texto: String): Hoja {
        contenido.addView(TextView(actividad).apply {
            text = texto.uppercase()
            setTextColor(verdeOscuro)
            textSize = 11f
            letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(6))
        })
        return this
    }

    /** Párrafo. Devuelve el TextView para poder cambiarlo después (por ejemplo "Cargando..."). */
    fun texto(texto: String, color: Int = gris, tamano: Float = 14f, negrita: Boolean = false): TextView {
        val vista = TextView(actividad).apply {
            text = texto
            setTextColor(color)
            textSize = tamano
            if (negrita) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.15f)
            setPadding(0, dp(4), 0, dp(4))
        }
        contenido.addView(vista)
        return vista
    }

    fun espacio(alto: Int = 8): Hoja {
        contenido.addView(View(actividad), LinearLayout.LayoutParams(1, dp(alto)))
        return this
    }

    // ---------- Filas y tarjetas ----------

    /**
     * Fila de lista: título en negrita, detalle gris y, a la derecha, una etiqueta corta (estado, monto).
     * Si tiene acción, se puede tocar.
     */
    fun fila(
        titulo: String,
        detalle: String? = null,
        derecha: String? = null,
        icono: Int? = null,
        colorDerecha: Int = verdeOscuro,
        alTocar: (() -> Unit)? = null
    ): View {
        val tarjeta = MaterialCardView(actividad).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = Color.parseColor("#E2E8F0")
            setCardBackgroundColor(Color.parseColor("#F8FAFC"))
            if (alTocar != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { alTocar() }
            }
        }
        val fila = LinearLayout(actividad).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        if (icono != null) {
            val circulo = FrameLayout(actividad).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(actividad, R.color.conatacoch_verde_claro))
                }
            }
            circulo.addView(ImageView(actividad).apply {
                setImageResource(icono)
                imageTintList = ColorStateList.valueOf(verdeOscuro)
            }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            fila.addView(circulo, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(12) })
        }
        val textos = LinearLayout(actividad).apply { orientation = LinearLayout.VERTICAL }
        textos.addView(TextView(actividad).apply {
            text = titulo
            setTextColor(negro)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        if (!detalle.isNullOrBlank()) {
            textos.addView(TextView(actividad).apply {
                text = detalle
                setTextColor(gris)
                textSize = 12.5f
                setPadding(0, dp(2), 0, 0)
            })
        }
        fila.addView(textos, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (!derecha.isNullOrBlank()) {
            fila.addView(TextView(actividad).apply {
                text = derecha
                setTextColor(colorDerecha)
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), 0, 0, 0)
            })
        } else if (alTocar != null) {
            fila.addView(ImageView(actividad).apply {
                setImageResource(R.drawable.ic_chevron_right)
                imageTintList = ColorStateList.valueOf(Color.parseColor("#94A3B8"))
            }, LinearLayout.LayoutParams(dp(18), dp(18)))
        }
        tarjeta.addView(fila)
        contenido.addView(tarjeta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        return tarjeta
    }

    /** Fila de cifras grandes (hasta 3): [("Viajes", "4"), ("Total", "$4.800")] */
    fun cifras(vararg datos: Pair<String, String>): Hoja {
        val fila = LinearLayout(actividad).apply { orientation = LinearLayout.HORIZONTAL }
        datos.forEachIndexed { i, (etiqueta, valor) ->
            val tarjeta = MaterialCardView(actividad).apply {
                radius = dp(16).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(if (i == 0) negro else Color.parseColor("#F1F5F9"))
            }
            val caja = LinearLayout(actividad).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            caja.addView(TextView(actividad).apply {
                text = valor
                setTextColor(if (i == 0) verde else negro)
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                maxLines = 1
            })
            caja.addView(TextView(actividad).apply {
                text = etiqueta
                setTextColor(if (i == 0) Color.parseColor("#CBD5E1") else gris)
                textSize = 11.5f
            })
            tarjeta.addView(caja)
            fila.addView(tarjeta, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) marginStart = dp(8)
            })
        }
        contenido.addView(fila, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        })
        return this
    }

    // ---------- Controles ----------

    enum class Estilo { PRIMARIO, SECUNDARIO, PELIGRO }

    fun boton(texto: String, estilo: Estilo = Estilo.PRIMARIO, alTocar: (MaterialButton) -> Unit): MaterialButton {
        val boton = when (estilo) {
            Estilo.SECUNDARIO -> MaterialButton(actividad, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                setTextColor(negro)
                strokeColor = ColorStateList.valueOf(Color.parseColor("#CBD5E1"))
            }
            else -> MaterialButton(actividad).apply {
                val fondo = if (estilo == Estilo.PELIGRO) ContextCompat.getColor(actividad, R.color.conatacoch_panico) else verde
                backgroundTintList = ColorStateList.valueOf(fondo)
                setTextColor(if (estilo == Estilo.PELIGRO) Color.WHITE else negro)
            }
        }
        boton.text = texto
        boton.isAllCaps = false
        boton.textSize = 15f
        boton.cornerRadius = dp(16)
        boton.insetTop = 0
        boton.insetBottom = 0
        boton.setOnClickListener { alTocar(boton) }
        contenido.addView(boton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(8)
        })
        return boton
    }

    /** Campo de texto con borde. Devuelve el EditText para leer lo escrito. */
    fun campo(
        etiqueta: String,
        valor: String = "",
        tipo: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,
        lineas: Int = 1,
        maximo: Int = 120
    ): TextInputEditText {
        val capa = TextInputLayout(actividad).apply {
            hint = etiqueta
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat(), dp(14).toFloat())
            boxStrokeColor = verdeOscuro
            if (tipo and InputType.TYPE_TEXT_VARIATION_PASSWORD != 0) endIconMode = TextInputLayout.END_ICON_PASSWORD_TOGGLE
        }
        val campo = TextInputEditText(capa.context).apply {
            setText(valor)
            inputType = tipo
            if (lineas > 1) {
                minLines = lineas
                gravity = Gravity.TOP or Gravity.START
            } else {
                maxLines = 1
            }
            filters = arrayOf(android.text.InputFilter.LengthFilter(maximo))
        }
        capa.addView(campo)
        contenido.addView(capa, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
        })
        return campo
    }

    /**
     * Opciones de las que se elige una sola (chips). Devuelve el grupo; [seleccion] lee la elegida.
     * Útil para la clase de licencia, el estado de la cuenta o el combustible.
     */
    fun opciones(etiqueta: String, valores: List<String>, elegida: String?): ChipGroup {
        contenido.addView(TextView(actividad).apply {
            text = etiqueta
            setTextColor(gris)
            textSize = 12.5f
            setPadding(0, dp(10), 0, dp(2))
        })
        val grupo = ChipGroup(actividad).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        valores.forEach { valor ->
            grupo.addView(Chip(actividad).apply {
                id = View.generateViewId()
                text = valor
                isCheckable = true
                isCheckedIconVisible = false
                chipBackgroundColor = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(ContextCompat.getColor(actividad, R.color.conatacoch_verde_claro), Color.parseColor("#F1F5F9"))
                )
                setTextColor(negro)
                isChecked = valor == elegida
            })
        }
        if (grupo.checkedChipId == View.NO_ID && valores.isNotEmpty()) (grupo.getChildAt(0) as Chip).isChecked = true
        contenido.addView(grupo)
        return grupo
    }

    /**
     * Campo de fecha (AAAA-MM-DD) que abre el calendario al tocarlo; no se escribe a mano.
     * [alCambiar] avisa la fecha elegida (por ejemplo, para recalcular el vencimiento de la licencia).
     */
    fun campoFecha(etiqueta: String, valor: String?, alCambiar: ((String) -> Unit)? = null): TextInputEditText {
        val campo = campo(etiqueta, valor.orEmpty(), InputType.TYPE_NULL)
        campo.isFocusable = false
        campo.isCursorVisible = false
        campo.setOnClickListener {
            val actual = campo.text?.toString()?.split("-")?.mapNotNull { it.toIntOrNull() }
            val hoy = Calendar.getInstance()
            val anio = actual?.getOrNull(0) ?: hoy.get(Calendar.YEAR)
            val mes = (actual?.getOrNull(1) ?: (hoy.get(Calendar.MONTH) + 1)) - 1
            val dia = actual?.getOrNull(2) ?: hoy.get(Calendar.DAY_OF_MONTH)
            DatePickerDialog(actividad, { _, a, m, d ->
                val elegida = String.format(Locale.ROOT, "%04d-%02d-%02d", a, m + 1, d)
                campo.setText(elegida)
                capaDe(campo)?.error = null
                alCambiar?.invoke(elegida)
            }, anio, mes, dia).show()
        }
        return campo
    }

    /**
     * Campo que se llena eligiendo de una lista con buscador (por ejemplo, las comunas). No se escribe a mano, así
     * el dato queda siempre escrito igual. Si el valor guardado no está en la lista, se muestra para que se corrija.
     */
    fun campoLista(etiqueta: String, valor: String?, opciones: List<String>): TextInputEditText {
        val campo = campo(etiqueta, valor.orEmpty(), InputType.TYPE_NULL)
        campo.isFocusable = false
        campo.isCursorVisible = false
        capaDe(campo)?.apply {
            endIconMode = TextInputLayout.END_ICON_CUSTOM
            endIconDrawable = ContextCompat.getDrawable(actividad, android.R.drawable.arrow_down_float)
            setEndIconOnClickListener { campo.performClick() }
        }
        campo.setOnClickListener {
            val adaptador = android.widget.ArrayAdapter(actividad, android.R.layout.simple_list_item_1, opciones.toMutableList())
            val buscador = TextInputEditText(actividad).apply {
                hint = "Buscar"
                maxLines = 1
                inputType = InputType.TYPE_CLASS_TEXT
            }
            val lista = android.widget.ListView(actividad).apply { adapter = adaptador }
            val caja = LinearLayout(actividad).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), 0)
                addView(buscador)
                addView(lista, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360)))
            }
            val dialogo = androidx.appcompat.app.AlertDialog.Builder(actividad)
                .setTitle(etiqueta)
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .create()
            buscador.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    val texto = Comunas.clave(s?.toString().orEmpty())
                    adaptador.clear()
                    adaptador.addAll(opciones.filter { Comunas.clave(it).contains(texto) })
                }
            })
            lista.setOnItemClickListener { _, _, posicion, _ ->
                campo.setText(adaptador.getItem(posicion))
                capaDe(campo)?.error = null
                dialogo.dismiss()
            }
            dialogo.show()
        }
        return campo
    }

    /** Mensaje de error en rojo (oculto hasta que se le pone texto). */
    fun error(): TextView {
        val vista = TextView(actividad).apply {
            setTextColor(ContextCompat.getColor(actividad, R.color.conatacoch_panico))
            textSize = 13.5f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(8), 0, dp(4))
            visibility = View.GONE
        }
        contenido.addView(vista)
        return vista
    }

    companion object {
        /** La caja con borde (TextInputLayout) de un campo creado con [campo], para marcarle un error. */
        fun capaDe(campo: TextInputEditText): TextInputLayout? {
            var padre = campo.parent
            while (padre != null && padre !is TextInputLayout) padre = padre.parent
            return padre as? TextInputLayout
        }

        /** Texto de la opción elegida en un grupo creado con [opciones]. */
        fun seleccion(grupo: ChipGroup): String? =
            grupo.findViewById<Chip>(grupo.checkedChipId)?.text?.toString()
    }

    fun interruptor(texto: String, detalle: String?, activo: Boolean, alCambiar: (Boolean) -> Unit): SwitchMaterial {
        val fila = LinearLayout(actividad).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val textos = LinearLayout(actividad).apply { orientation = LinearLayout.VERTICAL }
        textos.addView(TextView(actividad).apply {
            text = texto
            setTextColor(negro)
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
        })
        if (!detalle.isNullOrBlank()) {
            textos.addView(TextView(actividad).apply {
                text = detalle
                setTextColor(gris)
                textSize = 12.5f
            })
        }
        fila.addView(textos, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val interruptor = SwitchMaterial(actividad).apply {
            isChecked = activo
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(verde, Color.parseColor("#F1F5F9"))
            )
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(ContextCompat.getColor(actividad, R.color.conatacoch_verde_claro), Color.parseColor("#CBD5E1"))
            )
            setOnCheckedChangeListener { _, marcado -> alCambiar(marcado) }
        }
        fila.addView(interruptor)
        contenido.addView(fila)
        return interruptor
    }

    /** Agrega una vista propia (por ejemplo una lista que se llena después). */
    fun vista(v: View): Hoja {
        contenido.addView(v)
        return this
    }

    /** Contenedor vacío para llenar cuando lleguen los datos del servidor. */
    fun contenedor(): LinearLayout {
        val caja = LinearLayout(actividad).apply { orientation = LinearLayout.VERTICAL }
        contenido.addView(caja)
        return caja
    }

    /** Otra Hoja que escribe dentro de `caja` (del mismo diálogo), para llenar una parte cuando lleguen los datos. */
    fun en(caja: LinearLayout): Hoja = Hoja(actividad, caja, dialogo)

    /** Borra todo lo que se agregó (útil al recargar una lista). */
    fun limpiar(): Hoja {
        contenido.removeAllViews()
        return this
    }

    fun mostrar(): Hoja {
        if (!actividad.isFinishing && !actividad.isDestroyed) dialogo.show()
        return this
    }

    fun cerrar() = dialogo.dismiss()
}
