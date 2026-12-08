package com.frikimusic.ytengine.innertube.pages

import com.frikimusic.ytengine.innertube.models.Album
import com.frikimusic.ytengine.innertube.models.AlbumItem
import com.frikimusic.ytengine.innertube.models.Artist
import com.frikimusic.ytengine.innertube.models.MusicResponsiveHeaderRenderer
import com.frikimusic.ytengine.innertube.models.MusicResponsiveListItemRenderer
import com.frikimusic.ytengine.innertube.models.MusicShelfRenderer
import com.frikimusic.ytengine.innertube.models.Run
import com.frikimusic.ytengine.innertube.models.SongItem
import com.frikimusic.ytengine.innertube.models.getItems
import com.frikimusic.ytengine.innertube.models.oddElements
import com.frikimusic.ytengine.innertube.models.response.BrowseResponse
import com.frikimusic.ytengine.innertube.models.splitBySeparator
import com.frikimusic.ytengine.innertube.utils.parseTime

data class AlbumPage(
  val album: AlbumItem,
  val songs: List<SongItem>,
  val otherVersions: List<AlbumItem>,
  val releasesForYou: List<AlbumItem> = emptyList(),
  val description: String? = null,
  val descriptionRuns: List<com.frikimusic.ytengine.innertube.models.Run>? = null,
) {
  companion object {
    fun getPlaylistId(response: BrowseResponse): String? {
      val fromCanonicalUrl =
        response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')
      val fromHeaderAction =
        response.header?.musicDetailHeaderRenderer?.menu?.menuRenderer?.topLevelButtons
          ?.firstOrNull()?.buttonRenderer?.navigationEndpoint?.watchPlaylistEndpoint?.playlistId
      return sequenceOf(fromCanonicalUrl, fromHeaderAction).filterNotNull().firstOrNull()
    }

    fun getTitle(response: BrowseResponse): String? {
      return preferredTitleRuns(response)?.firstOrNull()?.text
    }

    fun getYear(response: BrowseResponse): Int? {
      return preferredSubtitleRuns(response)?.lastOrNull()?.text?.toIntOrNull()
    }

    fun getThumbnail(response: BrowseResponse): String? {
      return response.background?.musicThumbnailRenderer?.getThumbnailUrl()
        ?: response.header
          ?.musicDetailHeaderRenderer
          ?.thumbnail
          ?.croppedSquareThumbnailRenderer
          ?.getThumbnailUrl()
    }

    fun getArtists(response: BrowseResponse): List<Artist> {
      val strapline = getHeader(response)?.straplineTextOne?.runs
      if (strapline != null) return strapline.oddElements().toArtists()
      val detailByline = response.header?.musicDetailHeaderRenderer?.subtitle?.runs
        ?.splitBySeparator()?.getOrNull(1)
      return detailByline?.oddElements()?.toArtists().orEmpty()
    }

    private fun getHeader(response: BrowseResponse): MusicResponsiveHeaderRenderer? {
      return response.musicTabs()?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer
        ?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer
    }

    fun getSongs(response: BrowseResponse, album: AlbumItem): List<SongItem> {
      return response.albumMusicShelf()?.contents?.getItems()?.mapNotNull { getSong(it, album) }
        .orEmpty()
    }

    fun getSong(renderer: MusicResponsiveListItemRenderer, album: AlbumItem? = null): SongItem? =
      AlbumTrackParser.parse(renderer, album)

    private fun preferredTitleRuns(response: BrowseResponse) =
      getHeader(response)?.title?.runs ?: response.header?.musicDetailHeaderRenderer?.title?.runs

    private fun preferredSubtitleRuns(response: BrowseResponse) =
      getHeader(response)?.subtitle?.runs ?: response.header?.musicDetailHeaderRenderer?.subtitle?.runs

    private fun BrowseResponse.musicTabs() =
      contents?.singleColumnBrowseResultsRenderer?.tabs
        ?: contents?.twoColumnBrowseResultsRenderer?.tabs

    private fun BrowseResponse.albumMusicShelf(): MusicShelfRenderer? {
      val primary = musicTabs()?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer
        ?.contents?.firstOrNull()?.musicShelfRenderer
      val secondary = contents?.twoColumnBrowseResultsRenderer?.secondaryContents
        ?.sectionListRenderer?.contents?.firstOrNull()?.musicShelfRenderer
      return primary ?: secondary
    }

    private fun List<Run>.toArtists() = map { run ->
      Artist(name = run.text, id = run.navigationEndpoint?.browseEndpoint?.browseId)
    }
  }
}
