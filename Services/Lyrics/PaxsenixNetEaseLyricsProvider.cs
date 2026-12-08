using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using System.Text.Json.Serialization;
using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
 
 
 
 
 
public class PaxsenixNetEaseLyricsProvider : ILyricsProvider
{
    public string Id => "paxsenix_netease";
    public string DisplayName => "Paxsenix (NetEase)";
    public Action<string>? Log { get; set; }

    private const string BaseUrl = "https://lyrics.paxsenix.org/";

    private readonly HttpClient _http = new();

    public PaxsenixNetEaseLyricsProvider()
    {
         
         
         
         
         
        _http.DefaultRequestHeaders.UserAgent.ParseAdd("LyricsClient");
        _http.DefaultRequestHeaders.Accept.ParseAdd("application/json, text/plain, */*");
        _http.DefaultRequestHeaders.AcceptLanguage.ParseAdd("en-US,en;q=0.9,es;q=0.8");
        _http.DefaultRequestHeaders.Referrer = new Uri(BaseUrl);
        _http.DefaultRequestHeaders.Add("Origin", BaseUrl.TrimEnd('/'));
    }

    public async Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct)
    {
        var notes = new List<string>();

        try
        {
            var durationMs = song.Duration.HasValue ? (long)song.Duration.Value.TotalMilliseconds : 0L;
            var query = $"{song.Title} {song.ArtistName}";
            notes.Add($"query: \"{query}\" (durMs={durationMs})");

            var searchUrl = BaseUrl + "netease/search?q=" + Uri.EscapeDataString(query);
            var searchResponse = await _http.GetAsync(searchUrl, ct);
            notes.Add($"search status: {(int)searchResponse.StatusCode}");
            if (!searchResponse.IsSuccessStatusCode)
            {
                var errorBody = await searchResponse.Content.ReadAsStringAsync(ct);
                notes.Add($"cuerpo del error: {Truncate(errorBody, 150)}");
                return null;
            }

            var searchResult = await searchResponse.Content.ReadFromJsonAsync<NeteaseSearchResponse>(cancellationToken: ct);
            var songs = searchResult?.Result?.Songs ?? new List<NeteaseSong>();
            notes.Add($"{songs.Count} resultados de NetEase");
            if (songs.Count == 0)
                return null;

            var bestMatch = durationMs > 0
                ? songs.OrderBy(s => Math.Abs(s.Duration - durationMs)).First()
                : songs[0];

            var diff = Math.Abs(bestMatch.Duration - durationMs);
            notes.Add($"mejor match: \"{bestMatch.Name}\" (id={bestMatch.Id}, diff={diff}ms)");

            if (durationMs > 0 && diff >= 10000)
            {
                notes.Add("diferencia de duración demasiado grande (>10s) — descartado para no traer el tema equivocado");
                return null;
            }

            var lyricsUrl = BaseUrl + $"netease/lyrics?id={bestMatch.Id}&word=true";
            var lyricsResponse = await _http.GetAsync(lyricsUrl, ct);
            notes.Add($"lyrics status: {(int)lyricsResponse.StatusCode}");
            if (!lyricsResponse.IsSuccessStatusCode)
                return null;

            using var doc = await JsonDocument.ParseAsync(await lyricsResponse.Content.ReadAsStreamAsync(ct), cancellationToken: ct);
            var root = doc.RootElement;

             
             
            if (TryReadNestedLyric(root, "klyric", out var klyric))
            {
                notes.Add("letra karaoke (klyric) encontrada");
                return klyric;
            }

            if (TryReadNestedLyric(root, "lrc", out var lrc))
            {
                notes.Add("letra LRC encontrada");
                return lrc;
            }

            notes.Add("la respuesta no traía ni klyric ni lrc utilizables");
            return null;
        }
        catch (Exception ex)
        {
            notes.Add($"EXCEPCIÓN: {ex.GetType().Name} — {ex.Message}");
            return null;
        }
        finally
        {
            Log?.Invoke("Paxsenix/NetEase: " + string.Join(" → ", notes));
        }
    }

    private static string Truncate(string text, int maxLength) =>
        text.Length <= maxLength ? text : text[..maxLength] + "…";

    private static bool TryReadNestedLyric(JsonElement root, string propertyName, out string lyric)
    {
        lyric = string.Empty;

        if (!root.TryGetProperty(propertyName, out var section))
            return false;

        if (!section.TryGetProperty("lyric", out var lyricEl))
            return false;

        var value = lyricEl.GetString();
        if (string.IsNullOrWhiteSpace(value))
            return false;

        lyric = value;
        return true;
    }

    private class NeteaseSearchResponse
    {
        [JsonPropertyName("result")]
        public NeteaseResult? Result { get; set; }
    }

    private class NeteaseResult
    {
        [JsonPropertyName("songs")]
        public List<NeteaseSong>? Songs { get; set; }
    }

    private class NeteaseSong
    {
        [JsonPropertyName("id")]
        public long Id { get; set; }

        [JsonPropertyName("name")]
        public string Name { get; set; } = string.Empty;

        [JsonPropertyName("duration")]
        public long Duration { get; set; }
    }
}
