package com.pasa.pm.data

import android.content.Context

object AppDocs {
    fun read(context: Context, name: String): String {
        return context.assets.open(name).bufferedReader().use { it.readText() }
    }
}
