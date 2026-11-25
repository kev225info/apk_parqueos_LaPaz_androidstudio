package com.kevcruz.parqueoslapaz.utils

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.kevcruz.parqueoslapaz.ui.activities.LoginActivity

object SessionManager {
    private const val PREFS = "AppPrefs"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun guardarSesion(context: Context, id: Int, rol: String, parqueoId: Int, token: String?) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("usuario_id", id)
            .putString("usuario_rol", rol)
            .putInt("usuario_parqueo_id", parqueoId)
            .putString("token", token)
            .apply()
    }

    /** Token JWT para el header Authorization (null si es invitado o no hay sesión). */
    fun token(): String? = if (::prefs.isInitialized) prefs.getString("token", null) else null

    fun logout(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        context.startActivity(
            Intent(context, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }
}
