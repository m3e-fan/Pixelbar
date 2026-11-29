package com.pixelbar.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface

class Prefs(ctx: Context) {
    private val sp: SharedPreferences =
        ctx.applicationContext.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    var dark: Boolean
        get() = sp.getBoolean("dark", true)
        set(v) { sp.edit().putBoolean("dark", v).apply() }

    var showDate: Boolean
        get() = sp.getBoolean("showDate", true)
        set(v) { sp.edit().putBoolean("showDate", v).apply() }

    var showPercent: Boolean
        get() = sp.getBoolean("showPercent", false)
        set(v) { sp.edit().putBoolean("showPercent", v).apply() }

    var format24: Boolean
        get() = sp.getBoolean("format24", false)
        set(v) { sp.edit().putBoolean("format24", v).apply() }

    var drawCamera: Boolean
        get() = sp.getBoolean("drawCamera", true)
        set(v) { sp.edit().putBoolean("drawCamera", v).apply() }

    var demo: Boolean
        get() = sp.getBoolean("demo", false)
        set(v) { sp.edit().putBoolean("demo", v).apply() }

    var hideSystemBar: Boolean
        get() = sp.getBoolean("hideSystemBar", true)
        set(v) { sp.edit().putBoolean("hideSystemBar", v).apply() }

    var overlay: Boolean
        get() = sp.getBoolean("overlay", false)
        set(v) { sp.edit().putBoolean("overlay", v).apply() }

    var textDp: Float
        get() = sp.getFloat("textDp", 13f)
        set(v) { sp.edit().putFloat("textDp", v).apply() }

    var fontPath: String?
        get() = sp.getString("fontPath", null)
        set(v) { sp.edit().putString("fontPath", v).apply() }

    var fontName: String?
        get() = sp.getString("fontName", null)
        set(v) { sp.edit().putString("fontName", v).apply() }

    fun typeface(): Typeface {
        val path = fontPath
        if (path != null) {
            try {
                return Typeface.createFromFile(path)
            } catch (e: Exception) {
                // cai para a fonte padrão
            }
        }
        return Typeface.DEFAULT
    }
} 
