using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json.Serialization;
using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
 
 
 
 
 
 
 
 
 
public class YouLyPlusProvider : ILyricsProvider
{
    public string Id => "youlyplus";
    public string DisplayName => "YouLy+";
    public Action<string>? Log { get; set; }

    private static readonly string[] BaseUrls =
    {
        "https://lyricsplus.binimum.org/",
        "https://lyricsplus.prjktla.my.id/",
        "https://lyricsplus.prjktla.workers.dev/",
        "https://lyricsplus.atomix.one/",
        "https://lyricsplus-seven.vercel.app/",
    };

    private const string LyricsPath = "v2/lyrics/get";

    private readonly HttpClient _http = new();

    public YouLyPlusProvider()
    {
        _http.DefaultRequestHeaders.Accept.ParseAdd("application/json");
        _http.DefaultRequestHeaders.UserAgent.ParseAdd("FrikiMusic/1.0");
    }

    public async Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct)
    {
        var notes = new List<string>();

        try
        {
            var durationSeconds = song.Duration.HasValue ? (int)song.Duration.Value.TotalSeconds : -1;

            foreach (var baseUrl in BaseUrls)
            {
                var endpoint = baseUrl + LyricsPath
                    + $"?title={Uri.EscapeDataString(song.Title)}&artist={Uri.EscapeDataString(song.ArtistName)}"
                    + (!string.IsNullOrWhiteSpace(song.AlbumName) ? $"&album={Uri.EscapeDataString(song.AlbumName)}" : "")
                    + (durationSeconds > 0 ? $"&duration={durationSeconds}" : "");

                HttpResponseMessage response;
                try
                {
                    response = await _http.GetAsync(endpoint, ct);
                }
                catch (Exception ex)
                {
                    notes.Add($"{baseUrl}: error de red ({ex.GetType().Name})");
                    continue;
                }

                notes.Add($"{baseUrl}: status {(int)response.StatusCode}");
                if (!response.IsSuccessStatusCode)
                    continue;

                YouLyPlusLyricsResponse? parsed;
                try
                {
                    parsed = await response.Content.ReadFromJsonAsync<YouLyPlusLyricsResponse>(cancellationToken: ct);
                }
                catch
                {
                    notes.Add($"{baseUrl}: la respuesta no era el JSON esperado");
                    continue;
                }

                var lrc = ToLrc(parsed);
                if (!string.IsNullOrWhiteSpace(lrc))
                {
                    notes.Add($"{baseUrl}: letra encontrada");
                    return lrc;
                }

                notes.Add($"{baseUrl}: sin líneas con tiempo utilizables");
            }

            return null;
        }
        catch (Exception ex)
        {
            notes.Add($"EXCEPCIÓN: {ex.GetType().Name} — {ex.Message}");
            return null;
        }
        finally
        {
            Log?.Invoke("YouLy+: " + string.Join(" → ", notes));
        }
    }

    private static string? ToLrc(YouLyPlusLyricsResponse? response)
    {
        var timedLines = response?.Lyrics?.Where(l => l.Time.HasValue && !string.IsNullOrEmpty(l.Text)).ToList();
        if (timedLines is not { Count: > 0 })
            return null;

         
         
         
         
         
         
        var isWordType = string.Equals(response!.Type, "Word", StringComparison.OrdinalIgnoreCase);

        var sb = new StringBuilder();
        foreach (var line in timedLines)
        {
            sb.Append(FormatLrcTimestamp(line.Time!.Value));

            var syllables = isWordType
                ? line.Syllabus?.Where(s => s.Time.HasValue && !string.IsNullOrEmpty(s.Text)).ToList()
                : null;

            if (syllables is { Count: > 0 })
            {
                foreach (var syllable in syllables)
                {
                    sb.Append('<').Append(FormatInlineTimestamp(syllable.Time!.Value)).Append('>');
                    sb.Append(syllable.Text);
                }
            }
            else
            {
                sb.Append(line.Text);
            }

            sb.Append('\n');
        }

        return sb.ToString();
    }

    private static string FormatLrcTimestamp(long timeMs)
    {
        var safeTime = Math.Max(timeMs, 0);
        var minutes = safeTime / 60000;
        var seconds = safeTime % 60000 / 1000;
        var millis = safeTime % 1000;
        return $"[{minutes:D2}:{seconds:D2}.{millis:D3}]";
    }

     
     
    private static string FormatInlineTimestamp(long timeMs)
    {
        var safeTime = Math.Max(timeMs, 0);
        var minutes = safeTime / 60000;
        var seconds = safeTime % 60000 / 1000;
        var millis = safeTime % 1000;
        return $"{minutes:D2}:{seconds:D2}.{millis:D3}";
    }

    private class YouLyPlusLyricsResponse
    {
        [JsonPropertyName("type")]
        public string? Type { get; set; }

        [JsonPropertyName("lyrics")]
        public List<YouLyPlusLine>? Lyrics { get; set; }
    }

    private class YouLyPlusLine
    {
        [JsonPropertyName("time")]
        public long? Time { get; set; }

        [JsonPropertyName("text")]
        public string? Text { get; set; }

        [JsonPropertyName("syllabus")]
        public List<YouLyPlusSyllable>? Syllabus { get; set; }
    }

    private class YouLyPlusSyllable
    {
        [JsonPropertyName("time")]
        public long? Time { get; set; }

        [JsonPropertyName("text")]
        public string? Text { get; set; }
    }
}
