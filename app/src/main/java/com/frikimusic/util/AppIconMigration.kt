package com.frikimusic.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * Una sola vez: devuelve el icono de la app al predeterminado, aunque el usuario hubiera elegido otro.
 *
 * No necesita saber los nombres de los iconos: recorre todos los componentes de lanzador de la app
 * (la actividad y sus activity-alias) y los deja en el estado que dice el manifiesto
 * (COMPONENT_ENABLED_STATE_DEFAULT). Así queda activo el predeterminado y los demás siguen disponibles
 * para elegir. Después de esta vez, lo que elija el usuario se respeta.
 */
object AppIconMigration {
    private const val PREFS = "app_icon_migration"
    // Cambia el número si algún día quieres volver a forzar el icono predeterminado a todos.
    private const val KEY = "reset_to_default_v1"

    fun resetToDefaultOnce(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY, false)) return
        Thread {
            val done = runCatching {
                val pm = app.packageManager
                val launcher = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(app.packageName)
                val components = pm.queryIntentActivities(launcher, PackageManager.MATCH_DISABLED_COMPONENTS)
                    .map { ComponentName(app.packageName, it.activityInfo.name) }
                    .distinct()
                if (components.isEmpty()) return@runCatching false
                components.forEach {
                    pm.setComponentEnabledSetting(
                        it,
                        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                        PackageManager.DONT_KILL_APP,
                    )
                }
                true
            }.getOrDefault(false)
            if (done) prefs.edit().putBoolean(KEY, true).apply()
        }.start()
    }
}
