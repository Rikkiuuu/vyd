package com.rikkiuuu.vyd.state

/** Tiny key-value store. Android backs it with SharedPreferences. */
interface Prefs {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}
