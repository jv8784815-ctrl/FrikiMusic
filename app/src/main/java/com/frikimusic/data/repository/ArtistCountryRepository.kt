package com.frikimusic.data.repository

import android.content.Context
import com.frikimusic.data.model.WrappedCountries
import com.frikimusic.data.model.WrappedCountry
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtistCountryRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("artist_countries", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun resolve(names: List<String>): Flow<WrappedCountries> = flow {
        val found = LinkedHashMap<String, String>()
        var checked = 0
        var unknown = 0
        val (cached, pending) = names.distinct().partition { preferences.contains(key(it)) }
        cached.forEach { name ->
            val code = preferences.getString(key(name), "").orEmpty()
            if (code.isEmpty()) unknown++ else found[name] = code
            checked++
        }
        val total = checked + pending.size
        emit(snapshot(names, found, checked, total, unknown))
        pending.forEach { name ->
            val result = runCatching { lookup(name) }
            val code = result.getOrNull()
            if (result.isSuccess) preferences.edit().putString(key(name), code.orEmpty()).apply()
            if (code == null) unknown++ else found[name] = code
            checked++
            emit(snapshot(names, found, checked, total, unknown))
            delay(1100)
        }
    }.flowOn(Dispatchers.IO)

    private fun snapshot(
        order: List<String>,
        found: Map<String, String>,
        checked: Int,
        total: Int,
        unknown: Int,
    ): WrappedCountries {
        val rows = order.distinct()
            .filter { it in found }
            .groupBy { found.getValue(it) }
            .map { (code, artists) -> WrappedCountry(code, artists) }
            .sortedByDescending { it.artists.size }
        return WrappedCountries(rows, checked, total, unknown)
    }

    private fun lookup(name: String): String? {
        val safe = name.replace("\\", " ").replace("\"", " ")
        val url = "https://musicbrainz.org/ws/2/artist/".toHttpUrl().newBuilder()
            .addQueryParameter("query", "artist:\"$safe\" OR alias:\"$safe\"")
            .addQueryParameter("fmt", "json")
            .addQueryParameter("limit", "5")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "FrikiMusic/1.0 (https://frikimusic.org)")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("artist ${response.code}")
            val artists = JsonParser.parseString(response.body?.string().orEmpty())
                .asJsonObject.getAsJsonArray("artists") ?: return null
            val match = artists.map { it.asJsonObject }.firstOrNull { matches(it, name) } ?: return null
            val code = match.get("country")?.takeIf { !it.isJsonNull }?.asString ?: return null
            return code.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } && !it.startsWith("X") }
        }
    }

    private fun matches(artist: JsonObject, name: String): Boolean {
        val wanted = name.plain()
        if ((artist.get("score")?.asInt ?: 0) < 90) return false
        if (artist.get("name")?.asString.orEmpty().plain() == wanted) return true
        return artist.getAsJsonArray("aliases")?.any {
            it.asJsonObject.get("name")?.asString.orEmpty().plain() == wanted
        } == true
    }

    private fun key(name: String): String = name.trim().lowercase()

    private fun String.plain(): String =
        Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]"), "")
}
