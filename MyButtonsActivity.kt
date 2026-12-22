// SPDX-License-Identifier: AGPL-3.0-or-later
package dev.zanderp.opencfmoto

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Press a button, see which signal arrived, and give it functions (like a gamepad setup). */
class MyButtonsActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var list: LinearLayout
    private var waiting: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Mis botones"
        val pad = (16 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        status = TextView(this).apply { textSize = 14f }
        column.addView(status)
        column.addView(MaterialButton(this).apply {
            text = "Detectar botón"
            setOnClickListener { detect() }
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(list)
        val scroll = ScrollView(this).apply { addView(column) }
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
    }

    override fun onResume() {
        super.onResume()
        CustomButtons.screenOpen = true
        refresh()
    }

    override fun onPause() {
        CustomButtons.screenOpen = false
        CustomButtons.detector = null
        waiting?.dismiss()
        super.onPause()
    }

    private fun refresh() {
        status.text = when {
            MediaButtonBridge.instance == null -> "Conecta con la moto (Android Auto en marcha) para detectar botones."
            !ButtonMode.isControlAa(this) -> "Activa \"Los botones del manillar impulsan Android Auto\" para detectar botones."
            else -> "Mientras esta pantalla esté abierta, los botones no ejecutan nada."
        }
        list.removeAllViews()
        CustomButtons.all(this).forEach { b ->
            list.addView(MaterialButton(this).apply {
                isAllCaps = false
                text = "${b.name} (${CustomButtons.signalLabel(b.signal)})\n" +
                    "Toque: ${b.tap.displayLabel(context)}\n" +
                    "Doble: ${b.double.displayLabel(context)}" +
                    if (b.signal >= 0) "\nMantener: ${b.long.displayLabel(context)}" else ""
                setOnClickListener { edit(b.signal) }
            })
        }
    }

    private fun detect() {
        waiting = MaterialAlertDialogBuilder(this)
            .setTitle("Presiona un botón")
            .setMessage("En la moto o en el intercomunicador. Si no aparece nada, ese botón no le llega a la app.")
            .setNegativeButton("Cancelar", null)
            .setOnDismissListener { CustomButtons.detector = null }
            .show()
        CustomButtons.detector = { signal ->
            CustomButtons.detector = null
            waiting?.dismiss()
            if (CustomButtons.get(this, signal) == null) {
                val none = ButtonAction.NONE
                CustomButtons.save(this, CustomButton(signal, CustomButtons.signalLabel(signal), none, none, none))
            }
            refresh()
            edit(signal)
        }
    }

    private fun edit(signal: Int) {
        val b = CustomButtons.get(this, signal) ?: return
        val rows = mutableListOf(
            "Nombre: ${b.name}",
            "Toque: ${b.tap.displayLabel(this)}",
            "Doble toque: ${b.double.displayLabel(this)}",
        )
        if (signal >= 0) rows.add("Mantener: ${b.long.displayLabel(this)}")
        MaterialAlertDialogBuilder(this)
            .setTitle("Señal: ${CustomButtons.signalLabel(signal)}")
            .setItems(rows.toTypedArray()) { _, which ->
                when (which) {
                    0 -> rename(b)
                    1 -> pick(b.tap) { b.copy(tap = it) }
                    2 -> pick(b.double) { b.copy(double = it) }
                    else -> pick(b.long) { b.copy(long = it) }
                }
            }
            .setPositiveButton("Listo", null)
            .setNeutralButton("Eliminar") { _, _ ->
                CustomButtons.delete(this, signal)
                refresh()
            }
            .show()
    }

    private fun pick(current: ButtonAction, change: (ButtonAction) -> CustomButton) {
        val actions = ButtonAction.entries
        val labels = actions.map { it.displayLabel(this) }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setSingleChoiceItems(labels, actions.indexOf(current)) { dialog, which ->
                val updated = change(actions[which])
                CustomButtons.save(this, updated)
                dialog.dismiss()
                refresh()
                edit(updated.signal)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun rename(b: CustomButton) {
        val input = android.widget.EditText(this).apply { setText(b.name) }
        MaterialAlertDialogBuilder(this)
            .setTitle("Nombre del botón")
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { b.name }
                CustomButtons.save(this, b.copy(name = name))
                refresh()
                edit(b.signal)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
