using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json.Serialization;
using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
public class LrcLibProvider : ILyricsProvider
{
    public string Id => "lrclib";
    public string DisplayName => "LRCLIB";
    public Action<string>? Log { get; set; }

    private const string ApiBase = "https://lrclib.net/api";

    private readonly HttpClient _http = new();

    public LrcLibProvider()
    {
        _http.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("FrikiMusic", "1.0"));
    }

    public async Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct)
    {
        var url = $"{ApiBase}/search?track_name={Uri.EscapeDataString(song.Title)}&artist_name={Uri.EscapeDataString(song.ArtistName)}";

        List<LrcLibResult>? results;
        try
        {
            results = await _http.GetFromJsonAsync<List<LrcLibResult>>(url, ct);
        }
        catch
        {
            return null;
        }

        var match = results?.FirstOrDefault(r => !r.Instrumental && !string.IsNullOrWhiteSpace(r.SyncedLyrics));
        return match?.SyncedLyrics;
    }

    private class LrcLibResult
    {
        [JsonPropertyName("syncedLyrics")]
        public string? SyncedLyrics { get; set; }

        [JsonPropertyName("instrumental")]
        public bool Instrumental { get; set; }
    }
}
