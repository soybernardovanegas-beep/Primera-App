package com.teleprompter.app

import android.content.Context

/** Guarda el guion y los ajustes del teleprompter. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("teleprompter", Context.MODE_PRIVATE)

    var script: String
        get() = sp.getString("script", "") ?: ""
        set(v) = sp.edit().putString("script", v).apply()

    /** Velocidad de desplazamiento en dp por segundo. */
    var speed: Float
        get() = sp.getFloat("speed", 40f)
        set(v) = sp.edit().putFloat("speed", v).apply()

    var textSizeSp: Float
        get() = sp.getFloat("textSize", 26f)
        set(v) = sp.edit().putFloat("textSize", v).apply()

    var x: Int
        get() = sp.getInt("x", 0)
        set(v) = sp.edit().putInt("x", v).apply()

    var y: Int
        get() = sp.getInt("y", 120)
        set(v) = sp.edit().putInt("y", v).apply()

    /** Ancho/alto en px; -1 = usar valor por defecto según la pantalla. */
    var width: Int
        get() = sp.getInt("w", -1)
        set(v) = sp.edit().putInt("w", v).apply()

    var height: Int
        get() = sp.getInt("h", -1)
        set(v) = sp.edit().putInt("h", v).apply()

    var opacityIndex: Int
        get() = sp.getInt("opacity", 0)
        set(v) = sp.edit().putInt("opacity", v).apply()
}
