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
        return AppIcon.entries.firstOrNull { it.key == storedKey } ?: AppIcon.CLASSIC
    }

    fun currentIcon(): AppIcon = _currentIcon.value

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
    }
}
