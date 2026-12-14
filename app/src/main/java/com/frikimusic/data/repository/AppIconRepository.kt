/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AppIcon(
    val key: String,
    val aliasName: String,
    val drawableName: String,
    val label: String,
    val fandom: String?,
    val credit: String,
) {
    NAVIDAD(
        key = "navidad",
        aliasName = "com.frikimusic.AppIconNavidad",
        drawableName = "app_icon_navidad",
        label = "Navidad icon",
        fandom = null,
        credit = "Josexo",
    ),
    CLASSIC(
        key = "classic",
        aliasName = "com.frikimusic.AppIconClassic",
        drawableName = "app_icon_classic",
        label = "Classic icon",
        fandom = null,
        credit = "Josexo",
    ),
    UMAMUSUME(
        key = "umamusume",
        aliasName = "com.frikimusic.AppIconUmamusume",
        drawableName = "app_icon_umamusume",
        label = "Umamusume icon",
        fandom = "Umamusume",
        credit = "Marco",
    ),
    SUBARU(
        key = "subaru",
        aliasName = "com.frikimusic.AppIconSubaru",
        drawableName = "app_icon_subaru",
        label = "Subaru icon",
        fandom = "Re:zero",
        credit = "Marco",
    ),
    MINECRAFT(
        key = "minecraft",
        aliasName = "com.frikimusic.AppIconMinecraft",
        drawableName = "app_icon_minecraft",
        label = "Minecraft icon",
        fandom = "Minecraft",
        credit = "Marco",
    ),
    SPACE(
        key = "space",
        aliasName = "com.frikimusic.AppIconSpace",
        drawableName = "app_icon_space",
        label = "Space icon",
        fandom = null,
        credit = "Marco",
    ),
    TETO(
        key = "teto",
        aliasName = "com.frikimusic.AppIconTeto",
        drawableName = "app_icon_teto",
        label = "Teto icon",
        fandom = "Vocaloid",
        credit = "Marco",
    ),
    REM(
        key = "rem",
        aliasName = "com.frikimusic.AppIconRem",
        drawableName = "app_icon_rem",
        label = "Rem icon",
        fandom = "Re:zero",
        credit = "Marco",
    ),
    KINICH(
        key = "kinich",
        aliasName = "com.frikimusic.AppIconKinich",
        drawableName = "app_icon_kinich",
        label = "Kinich icon",
        fandom = "Genshin Impact",
        credit = "Marco",
    ),
    MARIN(
        key = "marin",
        aliasName = "com.frikimusic.AppIconMarin",
        drawableName = "app_icon_marin",
        label = "Marin Kitagawa icon",
        fandom = "My Dress-Up Darling",
        credit = "Marco",
    ),
    MONIKA(
        key = "monika",
        aliasName = "com.frikimusic.AppIconMonika",
        drawableName = "app_icon_monika",
        label = "Monika icon",
        fandom = "Doki Doki Literature Club",
        credit = "Marco",
    ),
    HU_TAO(
        key = "hu_tao",
        aliasName = "com.frikimusic.AppIconHuTao",
        drawableName = "app_icon_hu_tao",
        label = "Hu Tao icon",
        fandom = "Genshin Impact",
        credit = "Marco",
    ),
    ALASTOR(
        key = "alastor",
        aliasName = "com.frikimusic.AppIconAlastor",
        drawableName = "app_icon_alastor",
        label = "Alastor icon",
        fandom = "Hazbin Hotel",
        credit = "Marco",
    ),
    TARTAGLIA(
        key = "tartaglia",
        aliasName = "com.frikimusic.AppIconTartaglia",
        drawableName = "app_icon_tartaglia",
        label = "Tartaglia icon",
        fandom = "Genshin Impact",
        credit = "Marco",
    ),
    DOGMA(
        key = "dogma",
        aliasName = "com.frikimusic.AppIconDogma",
        drawableName = "app_icon_dogma",
        label = "Dogma icon",
        fandom = "The Binding Of Isaac",
        credit = "Marco",
    ),
    THE_KNIGHT(
        key = "the_knight",
        aliasName = "com.frikimusic.AppIconTheKnight",
        drawableName = "app_icon_the_knight",
        label = "The Knight icon",
        fandom = "Hollow Knight",
        credit = "Marco",
    ),
    UNDERTALE(
        key = "undertale",
        aliasName = "com.frikimusic.AppIconUndertale",
        drawableName = "app_icon_undertale",
        label = "Undertale icon",
        fandom = "Undertale",
        credit = "Marco",
    ),
    STOCKING_ANARCHY(
        key = "stocking_anarchy",
        aliasName = "com.frikimusic.AppIconStockingAnarchy",
        drawableName = "app_icon_stocking_anarchy",
        label = "Stocking Anarchy icon",
        fandom = "Panty & Stocking",
        credit = "Marco",
    ),
    FNAF(
        key = "fnaf",
        aliasName = "com.frikimusic.AppIconFnaf",
        drawableName = "app_icon_fnaf",
        label = "Five Nights At Freddys icon",
        fandom = "Five Nights At Freddys",
        credit = "Marco",
    ),
    POCHACCO(
        key = "pochacco",
        aliasName = "com.frikimusic.AppIconPochacco",
        drawableName = "app_icon_pochacco",
        label = "Pochacco icon",
        fandom = "Sanrio",
        credit = "Marco",
    ),
    GABRIEL(
        key = "gabriel",
        aliasName = "com.frikimusic.AppIconGabriel",
        drawableName = "app_icon_gabriel",
        label = "Gabriel icon",
        fandom = "Ultrakill",
        credit = "Marco",
    ),
    BENDY(
        key = "bendy",
        aliasName = "com.frikimusic.AppIconBendy",
        drawableName = "app_icon_bendy",
        label = "Bendy And The Ink Machine icon",
        fandom = "Bendy And The ink Machine",
        credit = "Marco",
    ),
}

@Singleton
class AppIconRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext = context
    private val preferences = appContext.getSharedPreferences("app_icon_settings", Context.MODE_PRIVATE)

    private val _currentIcon = MutableStateFlow(loadStoredIcon())
    val currentIconFlow: StateFlow<AppIcon> = _currentIcon.asStateFlow()

    private fun loadStoredIcon(): AppIcon {
        val storedKey = preferences.getString(KEY_SELECTED_ICON, null)
        return AppIcon.entries.firstOrNull { it.key == storedKey } ?: AppIcon.NAVIDAD
    }

    fun currentIcon(): AppIcon = _currentIcon.value

    fun applyDefaultOnce() {
        if (preferences.getBoolean(KEY_DEFAULT_APPLIED, false)) return
        selectIcon(AppIcon.NAVIDAD)
        preferences.edit().putBoolean(KEY_DEFAULT_APPLIED, true).apply()
    }

    fun selectIcon(icon: AppIcon) {
        val packageManager = appContext.packageManager
        AppIcon.entries.forEach { candidate ->
            val component = ComponentName(appContext.packageName, candidate.aliasName)
            val state = if (candidate == icon) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            runCatching {
                packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        }
        preferences.edit().putString(KEY_SELECTED_ICON, icon.key).apply()
        _currentIcon.value = icon
    }

    private companion object {
        const val KEY_SELECTED_ICON = "selected_icon"
        const val KEY_DEFAULT_APPLIED = "navidad_default_v1"
    }
}
