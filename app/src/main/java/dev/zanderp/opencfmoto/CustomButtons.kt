// SPDX-License-Identifier: AGPL-3.0-or-later
package dev.zanderp.opencfmoto

import android.content.Context
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject

/** One Bluetooth signal the rider has named and given functions to. */
data class CustomButton(
    val signal: Int,
    val name: String,
    val tap: ButtonAction,
    val double: ButtonAction,
    val long: ButtonAction,
)

/** Per-bike "My buttons" store. A saved signal overrides the gesture mapping in [ButtonMap]. */
object CustomButtons {
    /** Volume changes carry no key code, so they get their own ids. */
    const val VOL_UP = -1
    const val VOL_DOWN = -2

    private const val PREF = "custom_buttons"
    private const val KEY = "buttons"

    /** True while the "Mis botones" screen is in front: presses are detected, never executed. */
    @Volatile var screenOpen = false
    /** Set while the screen is waiting for a press. Called on the main thread. */
    @Volatile var detector: ((Int) -> Unit)? = null

    /** Play, pause and headset hook alternate for one physical button, so treat them as one. */
    fun normalize(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_HEADSETHOOK -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        else -> keyCode
    }

    fun signalLabel(signal: Int): String = when (signal) {
        VOL_UP -> "Volumen +"
        VOL_DOWN -> "Volumen −"
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "Play/pausa"
        KeyEvent.KEYCODE_MEDIA_NEXT -> "Siguiente"
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "Anterior"
        else -> KeyEvent.keyCodeToString(signal)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun all(context: Context): List<CustomButton> = runCatching {
        val a = JSONArray(BikeScope.getString(prefs(context), context, KEY, "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            CustomButton(
                o.getInt("signal"),
                o.getString("name"),
                ButtonAction.byId(o.optString("tap")) ?: ButtonAction.NONE,
                ButtonAction.byId(o.optString("double")) ?: ButtonAction.NONE,
                ButtonAction.byId(o.optString("long")) ?: ButtonAction.NONE,
            )
        }
    }.getOrDefault(emptyList())

    fun get(context: Context, signal: Int): CustomButton? =
        all(context).firstOrNull { it.signal == signal }

    fun save(context: Context, button: CustomButton) {
        val list = all(context).toMutableList()
        val i = list.indexOfFirst { it.signal == button.signal }
        if (i >= 0) list[i] = button else list.add(button)
        write(context, list)
    }

    fun delete(context: Context, signal: Int) =
        write(context, all(context).filter { it.signal != signal })

    private fun write(context: Context, list: List<CustomButton>) {
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject().put("signal", it.signal).put("name", it.name)
                    .put("tap", it.tap.id).put("double", it.double.id).put("long", it.long.id),
            )
        }
        BikeScope.putString(prefs(context), context, KEY, a.toString())
    }
}
