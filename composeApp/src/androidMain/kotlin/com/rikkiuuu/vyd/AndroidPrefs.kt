package com.rikkiuuu.vyd

import android.content.Context
import com.rikkiuuu.vyd.state.Prefs

class AndroidPrefs(context: Context) : Prefs {
    private val prefs = context.getSharedPreferences("vyd", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
