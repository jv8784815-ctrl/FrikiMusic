using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json.Serialization;
using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
 
 
 
 
 
public class SimpMusicLyricsProvider : ILyricsProvider
{
    public string Id => "simpmusic";
    public string DisplayName => "SimpMusic";
    public Action<string>? Log { get; set; }

    private const string BaseUrl = "https://api-lyrics.simpmusic.org/v1/";

    private readonly HttpClient _http = new();
    private readonly Func<string, string?> _resolveVideoId;

    public SimpMusicLyricsProvider(Func<string, string?> resolveVideoId)
    {
        _resolveVideoId = resolveVideoId;
        _http.DefaultRequestHeaders.Accept.ParseAdd("application/json");
        _http.DefaultRequestHeaders.UserAgent.ParseAdd("FrikiMusic/1.0");
    }

    public async Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct)
    {
        var notes = new List<string>();

        try
        {
            var videoId = _resolveVideoId(song.Id);
            if (string.IsNullOrEmpty(videoId))
            {
                notes.Add("sin video id de YouTube resuelto todavía para esta canción (hace falta haberla reproducido/descargado al menos una vez en esta sesión)");
                return null;
            }

            notes.Add($"video id: {videoId}");

            var response = await _http.GetAsync(BaseUrl + videoId, ct);
            notes.Add($"status: {(int)response.StatusCode}");
            if (!response.IsSuccessStatusCode)
                return null;

            var apiResponse = await response.Content.ReadFromJsonAsync<SimpMusicApiResponse>(cancellationToken: ct);
            var tracks = apiResponse is { Success: true } ? apiResponse.Data ?? new List<SimpMusicLyricsData>() : new List<SimpMusicLyricsData>();
            notes.Add($"{tracks.Count} pistas devueltas");

            if (tracks.Count == 0)
                return null;

            var durationSeconds = song.Duration.HasValue ? (int)song.Duration.Value.TotalSeconds : 0;
            var best = durationSeconds > 0 && tracks.Count > 1
                ? tracks.OrderBy(t => Math.Abs((t.Duration ?? 0) - durationSeconds)).First()
                : tracks[0];

            var lyrics = !string.IsNullOrWhiteSpace(best.SyncedLyrics) ? best.SyncedLyrics : best.PlainLyrics;
            notes.Add(string.IsNullOrWhiteSpace(lyrics) ? "la mejor pista no tenía letra sincronizada ni plana" : "letra encontrada");

            return string.IsNullOrWhiteSpace(lyrics) ? null : lyrics;
        }
        catch (Exception ex)
        {
            notes.Add($"EXCEPCIÓN: {ex.GetType().Name} — {ex.Message}");
            return null;
        }
        finally
        {
            Log?.Invoke("SimpMusic: " + string.Join(" → ", notes));
        }
    }

    private class SimpMusicApiResponse
    {
        [JsonPropertyName("success")]
        public bool Success { get; set; }

        [JsonPropertyName("data")]
        public List<SimpMusicLyricsData>? Data { get; set; }
    }

    private class SimpMusicLyricsData
    {
        [JsonPropertyName("syncedLyrics")]
        public string? SyncedLyrics { get; set; }

        [JsonPropertyName("plainLyrics")]
        public string? PlainLyrics { get; set; }

        [JsonPropertyName("duration")]
        public int? Duration { get; set; }
    }
}
