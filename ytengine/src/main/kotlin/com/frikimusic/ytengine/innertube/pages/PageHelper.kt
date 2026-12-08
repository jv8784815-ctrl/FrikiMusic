package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Menu
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer.FlexColumn
import com.frikimusic.ytengine.innertube.models.Run

object PageHelper {
    private val addIcons = setOf("LIBRARY_ADD", "BOOKMARK_BORDER")
    private val savedIcons = setOf("LIBRARY_SAVED", "BOOKMARK", "LIBRARY_REMOVE")
    private val ignoredIcons = setOf("KEEP", "KEEP_OFF")

    data class LibraryFeedbackTokens(
        val addToken: String?,
        val removeToken: String?,
    )

    fun isLibraryIcon(iconType: String?): Boolean =
        iconType != null && iconType !in ignoredIcons &&
            (iconType in addIcons || iconType in savedIcons || iconType.startsWith("LIBRARY_"))

    fun isAddLibraryIcon(iconType: String?): Boolean = iconType in addIcons

    fun isSavedLibraryIcon(iconType: String?): Boolean = iconType in savedIcons

    fun extractRuns(columns: List<FlexColumn>, typeLike: String): List<Run> =
        columns.asSequence()
            .flatMap { column -> column.musicResponsiveListItemFlexColumnRenderer.text?.runs.orEmpty().asSequence() }
            .filter { run -> run.navigationType()?.contains(typeLike) == true }
            .toList()

    fun extractLibraryTokensFromMenuItems(
        menuItems: List<Menu.MenuRenderer.Item>?,
    ): LibraryFeedbackTokens = menuItems.orEmpty().fold(LibraryFeedbackTokens(null, null)) { found, item ->
        val toggle = item.toggleMenuServiceItemRenderer ?: return@fold found
        val icon = toggle.defaultIcon.iconType
        if (!isLibraryIcon(icon)) return@fold found

        val defaultToken = toggle.defaultServiceEndpoint.feedbackEndpoint?.feedbackToken
        val toggledToken = toggle.toggledServiceEndpoint?.feedbackEndpoint?.feedbackToken
        when {
            isAddLibraryIcon(icon) -> LibraryFeedbackTokens(
                addToken = found.addToken ?: defaultToken,
                removeToken = found.removeToken ?: toggledToken,
            )
            isSavedLibraryIcon(icon) -> LibraryFeedbackTokens(
                addToken = found.addToken ?: toggledToken,
                removeToken = found.removeToken ?: defaultToken,
            )
            else -> found
        }
    }

    fun extractFeedbackToken(
        menu: Menu.MenuRenderer.Item.ToggleMenuServiceRenderer?,
        type: String,
    ): String? {
        menu ?: return null
        val defaultToken = menu.defaultServiceEndpoint.feedbackEndpoint?.feedbackToken
        val toggledToken = menu.toggledServiceEndpoint?.feedbackEndpoint?.feedbackToken
        val startsOutsideLibrary = isAddLibraryIcon(menu.defaultIcon.iconType)
        return when (type) {
            "LIBRARY_ADD" -> if (startsOutsideLibrary) defaultToken else toggledToken
            "LIBRARY_REMOVE", "LIBRARY_SAVED" -> if (startsOutsideLibrary) toggledToken else defaultToken
            else -> if (menu.defaultIcon.iconType == type) defaultToken else toggledToken
        }
    }

    private fun Run.navigationType(): String? =
        navigationEndpoint?.watchEndpoint?.watchEndpointMusicSupportedConfigs
            ?.watchEndpointMusicConfig?.musicVideoType
            ?: navigationEndpoint?.browseEndpoint?.browseEndpointContextSupportedConfigs
                ?.browseEndpointContextMusicConfig?.pageType
}
