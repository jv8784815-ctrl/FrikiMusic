package com.frikimusic.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings

/**
 * Pide UNA sola vez que el sistema no restrinja la app en segundo plano.
 * Muchos teléfonos (Honor/MagicOS, Xiaomi, etc.) cierran las apps de música cuando
 * abres un juego si la app está sujeta a optimización de batería.
 */
fun requestBatteryExemptionOnce(context: Context) {
    val prefs = context.getSharedPreferences("frikimusic_background", Context.MODE_PRIVATE)
    if (prefs.getBoolean("asked_ignore_battery", false)) return
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
    if (powerManager.isIgnoringBatteryOptimizations(context.packageName)) return
    prefs.edit().putBoolean("asked_ignore_battery", true).apply()
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
