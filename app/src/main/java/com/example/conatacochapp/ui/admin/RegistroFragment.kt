package com.example.conatacochapp.ui.admin

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.example.conatacochapp.R
import com.google.android.material.button.MaterialButtonToggleGroup

/** Pestaña "Registro": los dos CRUD del protocolo (conductores y autos) con un selector arriba. */
class RegistroFragment : Fragment(R.layout.fragment_admin_registro) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val selector = view.findViewById<MaterialButtonToggleGroup>(R.id.toggleRegistro)
        selector.addOnButtonCheckedListener { _, id, marcado ->
            if (marcado) mostrar(id == R.id.btnRegistroAutos)
        }
        if (savedInstanceState == null) mostrar(selector.checkedButtonId == R.id.btnRegistroAutos)
    }

    private fun mostrar(autos: Boolean) {
        val etiqueta = if (autos) "autos" else "conductores"
        if (childFragmentManager.findFragmentByTag(etiqueta)?.isVisible == true) return
        childFragmentManager.beginTransaction()
            .replace(R.id.contenedorRegistro, if (autos) AutosFragment() else ConductoresFragment(), etiqueta)
            .commit()
    }
}
