using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
 
 
 
 
 
public class KuGouProvider : ILyricsProvider
{
    public string Id => "kugou";
    public string DisplayName => "KuGou";

    private const int DurationToleranceSeconds = 8;
    private const int HeadCutLimit = 30;

     
    private static readonly Regex AcceptedLineRegex = new(@"^\[\d{1,2}:\d{2}\.\d{2,3}\].*$", RegexOptions.Compiled);

     
     
     
    private static readonly Regex BannedLineRegex = new(@".+\].+[:：].+", RegexOptions.Compiled);

    private readonly HttpClient _http = new();

    public KuGouProvider()
    {
         
         
         
         
         
        _http.DefaultRequestHeaders.UserAgent.ParseAdd(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
    }

    public Action<string>? Log { get; set; }

    public async Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct)
    {
        var notes = new List<string>();

        try
        {
            var (title, artist) = NormalizeKeyword(song.Title, song.ArtistName);
            var durationSeconds = song.Duration.HasValue ? (int)song.Duration.Value.TotalSeconds : -1;
            notes.Add($"búsqueda: \"{title}\" / \"{artist}\" (dur={durationSeconds}s)");

            var candidate = await GetLyricsCandidateAsync(title, artist, durationSeconds, notes, ct);
            if (candidate is null)
            {
                notes.Add("sin candidato de letra (ni por hash ni por keyword)");
                return null;
            }

            notes.Add($"candidato encontrado (id={candidate.Value.Id})");

            var download = await DownloadLyricsAsync(candidate.Value.Id, candidate.Value.AccessKey, ct);
            if (download?.Content is null)
            {
                notes.Add("la descarga no trajo contenido (content vacío/null)");
                return null;
            }

            var bytes = Convert.FromBase64String(download.Content);
            var raw = System.Text.Encoding.UTF8.GetString(bytes);
            notes.Add($"descarga OK, {raw.Split('\n').Length} líneas crudas antes de limpiar");

            var result = NormalizeLrc(raw);
            notes.Add(string.IsNullOrWhiteSpace(result)
                ? "después de limpiar créditos no quedó ninguna línea válida"
                : $"listo, {result.Split('\n').Length} líneas finales");

            return string.IsNullOrWhiteSpace(result) ? null : result;
        }
        catch (Exception ex)
        {
            notes.Add($"EXCEPCIÓN: {ex.GetType().Name} — {ex.Message}");
            return null;
        }
        finally
        {
            Log?.Invoke("KuGou: " + string.Join(" → ", notes));
        }
    }

    private async Task<(long Id, string AccessKey)?> GetLyricsCandidateAsync(string title, string artist, int durationSeconds, List<string> notes, CancellationToken ct)
    {
         
         
         
        var songs = await SearchSongsAsync(title, artist, ct);
        notes.Add($"búsqueda de canción: {songs.Count} resultados");

        var withinTolerance = 0;
        foreach (var song in songs)
        {
            if (durationSeconds != -1 && Math.Abs(song.Duration - durationSeconds) > DurationToleranceSeconds)
                continue;

            withinTolerance++;
            var byHash = await SearchLyricsByHashAsync(song.Hash, ct);
            var first = byHash?.Candidates?.FirstOrDefault();
            if (first is not null)
                return (first.Id, first.AccessKey);
        }

        if (songs.Count > 0)
            notes.Add($"{withinTolerance}/{songs.Count} entraban en la tolerancia de duración, ninguno tenía letra por hash");

         
         
        var byKeyword = await SearchLyricsByKeywordAsync(title, artist, durationSeconds, ct);
        notes.Add($"búsqueda por keyword: {byKeyword?.Candidates?.Count ?? 0} candidatos");
        var fallback = byKeyword?.Candidates?.FirstOrDefault();
        return fallback is null ? null : (fallback.Id, fallback.AccessKey);
    }

    private async Task<List<KuGouSongInfo>> SearchSongsAsync(string title, string artist, CancellationToken ct)
    {
        var keyword = Uri.EscapeDataString($"{title} - {artist}");
        var url = "https://mobileservice.kugou.com/api/v3/search/song"
            + $"?version=9108&plat=0&pagesize=8&showtype=0&keyword={keyword}";

        var response = await _http.GetFromJsonAsync<KuGouSearchSongResponse>(url, ct);
        return response?.Data?.Info ?? new List<KuGouSongInfo>();
    }

    private async Task<KuGouSearchLyricsResponse?> SearchLyricsByHashAsync(string hash, CancellationToken ct)
    {
        var url = $"https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&hash={Uri.EscapeDataString(hash)}";
        return await _http.GetFromJsonAsync<KuGouSearchLyricsResponse>(url, ct);
    }

    private async Task<KuGouSearchLyricsResponse?> SearchLyricsByKeywordAsync(string title, string artist, int durationSeconds, CancellationToken ct)
    {
        var keyword = Uri.EscapeDataString($"{title} - {artist}");
        var url = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc"
            + (durationSeconds != -1 ? $"&duration={durationSeconds * 1000}" : "")
            + $"&keyword={keyword}";

        return await _http.GetFromJsonAsync<KuGouSearchLyricsResponse>(url, ct);
    }

    private async Task<KuGouDownloadLyricsResponse?> DownloadLyricsAsync(long id, string accessKey, CancellationToken ct)
    {
        var url = "https://lyrics.kugou.com/download"
            + $"?fmt=lrc&charset=utf8&client=pc&ver=1&id={id}&accesskey={Uri.EscapeDataString(accessKey)}";

        return await _http.GetFromJsonAsync<KuGouDownloadLyricsResponse>(url, ct);
    }

     
     
     
     
     
    private static string NormalizeLrc(string raw)
    {
        var lines = raw.Replace("&apos;", "'")
            .Split('\n')
            .Where(line => AcceptedLineRegex.IsMatch(line))
            .ToList();

        if (lines.Count == 0)
            return string.Empty;

        var headCutLine = 0;
        var headScanStart = Math.Min(HeadCutLimit, lines.Count - 1);
        for (var i = headScanStart; i >= 0; i--)
        {
            if (BannedLineRegex.IsMatch(lines[i]))
            {
                headCutLine = i + 1;
                break;
            }
        }

        var filteredLines = lines.Skip(headCutLine).ToList();

        var tailCutLine = 0;
        var tailScanStart = Math.Min(lines.Count - HeadCutLimit, lines.Count - 1);
        for (var i = tailScanStart; i >= 0; i--)
        {
            if (BannedLineRegex.IsMatch(lines[lines.Count - 1 - i]))
            {
                tailCutLine = i + 1;
                break;
            }
        }

        var keep = Math.Max(0, filteredLines.Count - tailCutLine);
        return string.Join("\n", filteredLines.Take(keep));
    }

     
     
     
     
     
     
     
     
    private static (string Title, string Artist) NormalizeKeyword(string title, string artist)
    {
        string StripBrackets(string value) =>
            Regex.Replace(value,
                @"\(.*\)|（.*）|「.*」|『.*』|<.*>|《.*》|〈.*〉|＜.*＞",
                "").Trim();

        var normalizedTitle = StripBrackets(title);

        var normalizedArtist = artist
            .Replace(", ", "、")
            .Replace(" & ", "、")
            .Replace(".", "")
            .Replace("和", "、");
        normalizedArtist = StripBrackets(normalizedArtist);

        return (
            string.IsNullOrWhiteSpace(normalizedTitle) ? title : normalizedTitle,
            string.IsNullOrWhiteSpace(normalizedArtist) ? artist : normalizedArtist
        );
    }

     

    private class KuGouSearchSongResponse
    {
        [JsonPropertyName("data")]
        public KuGouSearchSongData? Data { get; set; }
    }

    private class KuGouSearchSongData
    {
        [JsonPropertyName("info")]
        public List<KuGouSongInfo>? Info { get; set; }
    }

    private class KuGouSongInfo
    {
        [JsonPropertyName("hash")]
        public string Hash { get; set; } = string.Empty;

        [JsonPropertyName("duration")]
        public int Duration { get; set; }
    }

    private class KuGouSearchLyricsResponse
    {
        [JsonPropertyName("candidates")]
        public List<KuGouCandidate>? Candidates { get; set; }
    }

    private class KuGouCandidate
    {
        [JsonPropertyName("id")]
        public long Id { get; set; }

        [JsonPropertyName("accesskey")]
        public string AccessKey { get; set; } = string.Empty;
    }

    private class KuGouDownloadLyricsResponse
    {
        [JsonPropertyName("content")]
        public string? Content { get; set; }
    }
}
