package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.YouTubeConstants
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.ArtistItem
import com.frikimusic.ytengine.innertube.models.SearchSuggestions
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.PlaylistItem
import com.frikimusic.ytengine.innertube.models.YTItem
import com.frikimusic.ytengine.innertube.models.getContinuation
import com.frikimusic.ytengine.innertube.models.getItems
import com.frikimusic.ytengine.innertube.models.response.GetSearchSuggestionsResponse
import com.frikimusic.ytengine.innertube.models.response.SearchResponse

internal object SearchResponseParser {
    fun suggestions(response: GetSearchSuggestionsResponse): SearchSuggestions = SearchSuggestions(
        queries = response.contents?.getOrNull(0)?.searchSuggestionsSectionRenderer?.contents
            ?.mapNotNull { it.searchSuggestionRenderer?.suggestion?.runs?.joinToString(separator = "") { run -> run.text } }
            .orEmpty(),
        recommendedItems = response.contents?.getOrNull(1)?.searchSuggestionsSectionRenderer?.contents
            ?.mapNotNull { content ->
                content.musicResponsiveListItemRenderer?.let(SearchSuggestionPage::fromMusicResponsiveListItemRenderer)
            }
            .orEmpty(),
    )

    fun summary(response: SearchResponse): SearchSummaryPage {
        val sections = response.contents?.tabbedSearchResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents.orEmpty()
        val shelfGroups = sections.mapNotNull { section ->
            val card = section.musicCardShelfRenderer
            if (card != null) {
                val items = buildList {
                    SearchSummaryPage.fromMusicCardShelfRenderer(card)?.let(::add)
                    card.contents?.mapNotNull { it.musicResponsiveListItemRenderer }
                        ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
                        ?.let(::addAll)
                }.distinctBy { it.id }
                items.takeIf { it.isNotEmpty() }?.let { rows ->
                    SearchSummary(
                        title = card.header?.musicCardShelfHeaderBasicRenderer?.title?.runs
                            ?.firstOrNull()?.text ?: YouTubeConstants.DEFAULT_TOP_RESULT,
                        items = rows,
                    )
                }
            } else {
                section.musicShelfRenderer?.let { shelf ->
                    val rows = shelf.contents?.getItems()
                        ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
                        ?.distinctBy { it.id }
                    rows?.takeIf { it.isNotEmpty() }?.let {
                        SearchSummary(
                            title = shelf.title?.runs?.firstOrNull()?.text
                                ?: YouTubeConstants.DEFAULT_OTHER_RESULTS,
                            items = it,
                        )
                    }
                }
            }
        }

        val rows = sections.asSequence()
            .mapNotNull { it.itemSectionRenderer }
            .flatMap { it.contents.orEmpty().asSequence() }
            .mapNotNull { it.musicResponsiveListItemRenderer }
            .mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
            .toList()
        val buckets = listOf(
            "Songs" to { item: YTItem -> item is SongItem && !item.isVideoSong },
            "Videos" to { item: YTItem -> item is SongItem && item.isVideoSong },
            "Albums" to { item: YTItem -> item is AlbumItem },
            "Artists" to { item: YTItem -> item is ArtistItem },
            "Playlists" to { item: YTItem -> item is PlaylistItem },
        )
        val groupedRows = buckets.mapNotNull { (title, accepts) ->
            rows.filter(accepts).takeIf { it.isNotEmpty() }?.let { SearchSummary(title, it) }
        }
        return SearchSummaryPage(shelfGroups + groupedRows)
    }

    fun results(response: SearchResponse): SearchResult {
        val shelf = response.contents?.tabbedSearchResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents
            ?.mapNotNull { it.musicShelfRenderer }
            ?.firstOrNull()
        return SearchResult(
            items = shelf?.contents?.getItems()?.mapNotNull(SearchPage::toYTItem).orEmpty(),
            continuation = shelf?.continuations?.getContinuation(),
        )
    }

    fun continuation(response: SearchResponse): SearchResult {
        val shelf = response.continuationContents?.musicShelfContinuation
        val items = shelf?.contents?.mapNotNull { SearchPage.toYTItem(it.musicResponsiveListItemRenderer) }
            .orEmpty()
        return SearchResult(
            items = items,
            continuation = if (items.isEmpty()) null else shelf?.continuations?.getContinuation(),
        )
    }
}
