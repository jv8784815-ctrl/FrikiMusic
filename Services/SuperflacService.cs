using System.Globalization;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Text;
using System.Text.RegularExpressions;
using FrikiMusic.Models;

namespace FrikiMusic.Services;

/// <summary>
/// Resultado individual de una búsqueda en Superflac (un "result-item" del HTML).
/// </summary>
public sealed class SuperflacResult
{
    public string Title { get; init; } = string.Empty;
    public string SubLine { get; init; } = string.Empty;
    public string Provider { get; init; } = string.Empty;   // QOBUZ, DEEZER, APPLE_MUSIC, YOUTUBE, TIDAL...
    public string ResourceKind { get; init; } = "track";
    public string MusicUrl { get; init; } = string.Empty;
    public List<string> Qualities { get; init; } = new();
    public TimeSpan? Duration { get; init; }

    public bool HasFlac => Qualities.Any(q => q.StartsWith("FLAC", StringComparison.OrdinalIgnoreCase));
}

/// <summary>
/// Cliente "scraping" de superflac.com para descargas lossless (FLAC / Hi-Res).
///
/// Protocolo (invertigado de la web, que usa Laravel + HTMX):
///   1. GET  /                       → cookies de sesión + token CSRF (_token).
///   2. GET  /search?query=..&source=..&type=..  con header HX-Request → HTML de resultados.
///   3. POST /downloads?inline=1     → crea un job y devuelve el HTML del botón con
///                                     hx-get="/downloads/{jobId}?inline=1".
///   4. GET  /downloads/{jobId}?inline=1 (polling ~2.5 s) → cuando el job está listo
///                                     aparece href="/downloads/{jobId}/file?expires=..&token=..&signature=..".
///   5. GET  ese enlace (302 → /media-stream/...) → el audio final.
///
/// Todo corre en silencio con un HttpClient propio (cookies + User-Agent de navegador).
/// </summary>
public sealed partial class SuperflacService : IDisposable
{
    private const string BaseUrl = "https://superflac.com";
    private const string UserAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private static readonly TimeSpan PollInterval = TimeSpan.FromSeconds(2.5);
    private static readonly TimeSpan JobTimeout = TimeSpan.FromSeconds(120);

    private readonly HttpClient _http;
    private string? _csrfToken;
    private DateTime _sessionAt = DateTime.MinValue;

    public SuperflacService()
    {
        var handler = new HttpClientHandler
        {
            CookieContainer = new CookieContainer(),
            AutomaticDecompression = DecompressionMethods.All,
            AllowAutoRedirect = true,
        };
        _http = new HttpClient(handler)
        {
            Timeout = TimeSpan.FromMinutes(5),
        };
        _http.DefaultRequestHeaders.UserAgent.ParseAdd(UserAgent);
        _http.DefaultRequestHeaders.Accept.ParseAdd("text/html,*/*");
    }

    public void Dispose() => _http.Dispose();

    // ------------------------------------------------------------------
    //  Sesión / CSRF
    // ------------------------------------------------------------------

    private async Task EnsureSessionAsync(CancellationToken ct)
    {
        if (_csrfToken is not null && DateTime.UtcNow - _sessionAt < TimeSpan.FromMinutes(20))
            return;

        using var resp = await _http.GetAsync(BaseUrl + "/", ct);
        resp.EnsureSuccessStatusCode();
        var html = await resp.Content.ReadAsStringAsync(ct);

        // Token CSRF: a veces está en la home y a veces solo en los formularios
        // de resultados; si no está acá, lo pedimos con una búsqueda mínima.
        var m = CsrfTokenRegex().Match(html);
        if (!m.Success)
        {
            var searchHtml = await (await _http.SendAsync(new HttpRequestMessage(HttpMethod.Get,
                $"{BaseUrl}/search?query=a&source=all&type=track") { Headers = { { "HX-Request", "true" } } }, ct))
                .Content.ReadAsStringAsync(ct);
            m = CsrfTokenRegex().Match(searchHtml);
        }

        if (!m.Success)
            throw new InvalidOperationException("Superflac no devolvió token de sesión.");

        _csrfToken = m.Groups[1].Value;
        _sessionAt = DateTime.UtcNow;
    }

    // ------------------------------------------------------------------
    //  Búsqueda
    // ------------------------------------------------------------------

    /// <summary>Busca en Superflac y devuelve los resultados parseados del HTML.</summary>
    public async Task<List<SuperflacResult>> SearchAsync(
        string query,
        string source = "all",
        string type = "track",
        CancellationToken ct = default)
    {
        await EnsureSessionAsync(ct);

        var url = $"{BaseUrl}/search?query={Uri.EscapeDataString(query)}&source={source}&type={type}";
        using var req = new HttpRequestMessage(HttpMethod.Get, url);
        req.Headers.Add("HX-Request", "true");

        using var resp = await _http.SendAsync(req, ct);
        resp.EnsureSuccessStatusCode();
        var html = await resp.Content.ReadAsStringAsync(ct);

        return ParseResults(html);
    }

    private static List<SuperflacResult> ParseResults(string html)
    {
        var results = new List<SuperflacResult>();

        foreach (var form in ResultFormRegex().Matches(html).Select(m => m.Groups[1].Value))
        {
            var musicUrl = HiddenInput(form, "music_url");
            if (string.IsNullOrEmpty(musicUrl))
                continue;

            var kind = HiddenInput(form, "resource_kind") is { Length: > 0 } k ? k : "track";
            if (!kind.Equals("track", StringComparison.OrdinalIgnoreCase))
                continue; // álbums/playlists están en pausa en la web; solo tracks.

            var qualities = QualityOptionRegex().Matches(form)
                .Select(m => m.Groups[1].Value)
                .Where(q => q.Length > 0)
                .ToList();

            var provider = ProviderBadgeRegex().Match(form) is { Success: true } pm
                ? pm.Groups[1].Value
                : string.Empty;

            var title = NameSpanRegex().Match(form) is { Success: true } tm
                ? WebUtility.HtmlDecode(tm.Groups[1].Value).Trim()
                : string.Empty;

            var sub = SubSpanRegex().Match(form) is { Success: true } sm
                ? WebUtility.HtmlDecode(sm.Groups[1].Value).Trim()
                : string.Empty;

            results.Add(new SuperflacResult
            {
                Title = title,
                SubLine = sub,
                Provider = provider,
                ResourceKind = kind,
                MusicUrl = musicUrl,
                Qualities = qualities,
                Duration = ParseDurationFromSub(sub),
            });
        }

        return results;
    }

    private static string? HiddenInput(string formHtml, string name)
    {
        var m = Regex.Match(formHtml, $@"name=""{Regex.Escape(name)}""\s+value=""([^""]*)""");
        return m.Success ? m.Groups[1].Value : null;
    }

    private static TimeSpan? ParseDurationFromSub(string sub)
    {
        // "... - 4:27" al final de la línea secundaria.
        var m = SubDurationRegex().Match(sub);
        if (!m.Success)
            return null;

        if (int.TryParse(m.Groups[1].Value, out var minutes) && int.TryParse(m.Groups[2].Value, out var seconds))
            return TimeSpan.FromSeconds(minutes * 60 + seconds);

        return null;
    }

    // ------------------------------------------------------------------
    //  Match de una canción de la app contra los resultados de Superflac
    // ------------------------------------------------------------------

    /// <summary>
    /// Busca la mejor coincidencia FLAC para una canción de FrikiMusic.
    /// Prefiere proveedores con FLAC (Qobuz > Deezer > Apple > Tidal > resto),
    /// y puntúa por título y duración parecidos.
    /// </summary>
    public async Task<SuperflacResult?> FindBestMatchAsync(Song song, CancellationToken ct = default)
    {
        var query = $"{song.ArtistName} {song.Title}".Trim();
        if (query.Length == 0)
            return null;

        var results = await SearchAsync(query, "all", "track", ct);
        return ScoreBest(results, song);
    }

    private static SuperflacResult? ScoreBest(List<SuperflacResult> results, Song song)
    {
        SuperflacResult? best = null;
        var bestScore = 0.0;

        var wantTitle = Normalize(song.Title);
        var wantArtist = Normalize(song.ArtistName);

        foreach (var r in results)
        {
            if (!r.HasFlac)
                continue;

            double score = 0;

            // Preferencia de proveedor con FLAC (calidad/estabilidad del servicio).
            score += r.Provider switch
            {
                "QOBUZ" => 30,
                "DEEZER" => 24,
                "APPLE_MUSIC" => 22,
                "TIDAL" => 18,
                "AMAZON" => 12,
                _ => 0,
            };

            // Hi-Res disponible suma un poco más.
            if (r.Qualities.Any(q => q.Contains("HIRES", StringComparison.OrdinalIgnoreCase)))
                score += 6;

            var gotTitle = Normalize(r.Title);
            if (wantTitle.Length > 0)
            {
                if (gotTitle.Contains(wantTitle, StringComparison.Ordinal) || wantTitle.Contains(gotTitle, StringComparison.Ordinal))
                    score += 45;
                else if (gotTitle.Length > 0 && wantTitle.StartsWith(gotTitle, StringComparison.Ordinal))
                    score += 20;
            }

            var hayArtist = Normalize(r.SubLine);
            if (wantArtist.Length > 0 && hayArtist.Contains(wantArtist, StringComparison.Ordinal))
                score += 20;

            // Duración: diferencia menor a 4 s = match casi seguro.
            if (song.Duration is { } expected && r.Duration is { } actual)
            {
                var diff = Math.Abs((actual - expected).TotalSeconds);
                if (diff <= 2) score += 35;
                else if (diff <= 5) score += 20;
                else if (diff <= 10) score += 8;
                else score -= 15; // versión distinta (live, remix, radio edit...)
            }

            if (score > bestScore)
            {
                bestScore = score;
                best = r;
            }
        }

        // Umbral mínimo: sin señales reales de match no forzamos la descarga.
        return bestScore >= 40 ? best : null;
    }

    private static string Normalize(string text)
    {
        if (string.IsNullOrWhiteSpace(text))
            return string.Empty;

        var formD = text.Trim().Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder();
        foreach (var c in formD)
        {
            if (System.Globalization.CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark)
                sb.Append(c);
        }
        return sb.ToString().Normalize(NormalizationForm.FormC).ToLowerInvariant();
    }

    // ------------------------------------------------------------------
    //  Descarga de un track
    // ------------------------------------------------------------------

    /// <summary>
    /// Descarga una canción en lossless desde Superflac, de forma silenciosa.
    /// Si la canción viene de Deezer (Id numérico) usa el enlace directo;
    /// si no, busca la mejor coincidencia y descarga desde ahí.
    /// </summary>
    /// <returns>Ruta absoluta del archivo guardado.</returns>
    public async Task<string> DownloadAsync(
        Song song,
        string destinationFolder,
        string quality = "FLAC",
        IProgress<string>? status = null,
        CancellationToken ct = default)
    {
        await EnsureSessionAsync(ct);

        // ¿Tenemos URL directa? Deezer numérico → deezer.com/track/{id}
        string musicUrl;
        SuperflacResult? match = null;

        if (long.TryParse(song.Id.Trim(), out var deezerId))
        {
            musicUrl = $"https://www.deezer.com/track/{deezerId}";
        }
        else
        {
            status?.Report("Buscando versión lossless...");
            match = await FindBestMatchAsync(song, ct)
                ?? throw new InvalidOperationException("no hubo coincidencia lossless en Superflac");
            musicUrl = match.MusicUrl;
        }

        var jobId = await CreateJobAsync(musicUrl, "track", quality, ct);

        status?.Report("Preparando archivo lossless...");
        var fileUrl = await PollJobUntilReadyAsync(jobId, ct);

        var extension = quality.StartsWith("FLAC", StringComparison.OrdinalIgnoreCase) ? "flac"
            : quality.StartsWith("MP3", StringComparison.OrdinalIgnoreCase) ? "mp3"
            : "m4a";

        var fileName = SanitizeFileName($"{song.ArtistName} - {song.Title}") + "." + extension;
        Directory.CreateDirectory(destinationFolder);
        var fullPath = Path.Combine(destinationFolder, fileName);

        status?.Report("Descargando lossless...");
        await DownloadFileAsync(fileUrl, fullPath, ct);

        // El FLAC de Superflac suele venir tagueado, pero reforzamos con los
        // datos locales (título, artista, álbum, portada) igual que la vía YouTube.
        await TryTagFileAsync(fullPath, song, ct);

        return fullPath;
    }

    private async Task<string> CreateJobAsync(
        string musicUrl, string resourceKind, string quality, CancellationToken ct)
    {
        var body = new Dictionary<string, string>
        {
            ["_token"] = _csrfToken ?? throw new InvalidOperationException("sin sesión Superflac"),
            ["music_url"] = musicUrl,
            ["resource_kind"] = resourceKind,
            ["quality"] = quality,
        };

        using var req = new HttpRequestMessage(HttpMethod.Post, BaseUrl + "/downloads?inline=1")
        {
            Content = new FormUrlEncodedContent(body),
        };
        req.Headers.Add("HX-Request", "true");
        req.Headers.Add("X-Requested-With", "XMLHttpRequest");

        using var resp = await _http.SendAsync(req, ct);
        resp.EnsureSuccessStatusCode();
        var html = await resp.Content.ReadAsStringAsync(ct);

        var m = JobIdRegex().Match(html);
        if (!m.Success)
        {
            // A veces la web responde con el estado del job ya incrustado (error).
            if (ErrorStateRegex().IsMatch(html))
                throw new InvalidOperationException("Superflac rechazó la descarga");
            throw new InvalidOperationException("Superflac no creó el job de descarga");
        }

        return m.Groups[1].Value;
    }

    private async Task<string> PollJobUntilReadyAsync(string jobId, CancellationToken ct)
    {
        var deadline = DateTime.UtcNow + JobTimeout;

        while (DateTime.UtcNow < deadline)
        {
            ct.ThrowIfCancellationRequested();
            await Task.Delay(PollInterval, ct);

            using var req = new HttpRequestMessage(HttpMethod.Get, $"{BaseUrl}/downloads/{jobId}?inline=1");
            req.Headers.Add("HX-Request", "true");

            using var resp = await _http.SendAsync(req, ct);
            var html = await resp.Content.ReadAsStringAsync(ct);

            var link = FileLinkRegex().Match(html);
            if (link.Success)
            {
                var href = WebUtility.HtmlDecode(link.Groups[1].Value);
                // El href suele venir absoluto (https://superflac.com/...);
                // si viniera relativo, le anteponemos el dominio.
                return href.StartsWith("http", StringComparison.OrdinalIgnoreCase)
                    ? href
                    : BaseUrl + href;
            }

            if (ErrorStateRegex().IsMatch(html))
                throw new InvalidOperationException("la descarga falló en Superflac");
        }

        throw new TimeoutException("Superflac tardó demasiado en preparar el archivo");
    }

    private async Task DownloadFileAsync(string fileUrl, string destinationPath, CancellationToken ct)
    {
        // El endpoint /media-stream es el punto más inestable (pasa por un proxy
        // del lado del servidor): reintentamos unos segundos ante 5xx antes de rendirnos.
        const int maxAttempts = 3;

        for (var attempt = 1; ; attempt++)
        {
            try
            {
                using var resp = await _http.GetAsync(fileUrl, HttpCompletionOption.ResponseHeadersRead, ct);
                if ((int)resp.StatusCode >= 500 && attempt < maxAttempts)
                {
                    await Task.Delay(TimeSpan.FromSeconds(3 * attempt), ct);
                    continue;
                }

                resp.EnsureSuccessStatusCode();

                var totalBytes = resp.Content.Headers.ContentLength;
                await using var httpStream = await resp.Content.ReadAsStreamAsync(ct);
                await using var fileStream = new FileStream(destinationPath, FileMode.Create, FileAccess.Write, FileShare.None);

                var buffer = new byte[81920];
                long totalRead = 0;
                int read;
                while ((read = await httpStream.ReadAsync(buffer, ct)) > 0)
                {
                    await fileStream.WriteAsync(buffer.AsMemory(0, read), ct);
                    totalRead += read;
                }

                if (totalRead == 0)
                    throw new InvalidOperationException("Superflac devolvió un archivo vacío");

                return;
            }
            catch (Exception ex) when (attempt < maxAttempts
                                       && ex is HttpRequestException or IOException or InvalidOperationException
                                       && ex is not OperationCanceledException)
            {
                await Task.Delay(TimeSpan.FromSeconds(3 * attempt), ct);
            }
        }
    }

    // ------------------------------------------------------------------
    //  Tagging (mismo criterio que YoutubeSearchService)
    // ------------------------------------------------------------------

    private async Task TryTagFileAsync(string filePath, Song song, CancellationToken ct)
    {
        try
        {
            using var file = TagLib.File.Create(filePath);
            file.RemoveTags(TagLib.TagTypes.AllTags);
            var tag = file.Tag;

            if (!string.IsNullOrWhiteSpace(song.Title))
                tag.Title = song.Title;

            if (!string.IsNullOrWhiteSpace(song.ArtistName))
            {
                tag.Performers = new[] { song.ArtistName };
                tag.AlbumArtists = new[] { song.ArtistName };
            }

            if (!string.IsNullOrWhiteSpace(song.AlbumName))
                tag.Album = song.AlbumName;

            if (song.TrackNumber is { } track and > 0)
                tag.Track = (uint)track;

            var picture = await TryDownloadCoverAsync(song.ImageUrl, ct);
            if (picture is not null)
                tag.Pictures = new TagLib.IPicture[] { picture };

            file.Save();
        }
        catch
        {
            // El tagging es best-effort: si falla, el archivo igual quedó descargado.
        }
    }

    private async Task<TagLib.Picture?> TryDownloadCoverAsync(string imageUrl, CancellationToken ct)
    {
        if (string.IsNullOrWhiteSpace(imageUrl))
            return null;

        try
        {
            var bytes = await _http.GetByteArrayAsync(imageUrl, ct);
            return bytes.Length == 0
                ? null
                : new TagLib.Picture(new TagLib.ByteVector(bytes))
                {
                    Type = TagLib.PictureType.FrontCover,
                    MimeType = "image/jpeg",
                };
        }
        catch
        {
            return null;
        }
    }

    private static string SanitizeFileName(string name)
    {
        foreach (var invalid in Path.GetInvalidFileNameChars())
            name = name.Replace(invalid, '_');
        return name.Trim();
    }

    // ------------------------------------------------------------------
    //  Regexes del HTML de superflac.com
    // ------------------------------------------------------------------

    [GeneratedRegex(@"name=""_token""\s+value=""([^""]+)""")]
    private static partial Regex CsrfTokenRegex();

    [GeneratedRegex(@"<form class=""result-item[^>]*>(.*?)</form>", RegexOptions.Singleline)]
    private static partial Regex ResultFormRegex();

    [GeneratedRegex(@"<option value=""([^""]+)""")]
    private static partial Regex QualityOptionRegex();

    [GeneratedRegex(@"result-badge--source"">\[([A-Z_]+)\]")]
    private static partial Regex ProviderBadgeRegex();

    [GeneratedRegex(@"class=""result-item__name"">([^<]*)</span>")]
    private static partial Regex NameSpanRegex();

    [GeneratedRegex(@"class=""result-item__sub"">([^<]*)</div>")]
    private static partial Regex SubSpanRegex();

    [GeneratedRegex(@"(\d+):(\d{2})\s*$")]
    private static partial Regex SubDurationRegex();

    [GeneratedRegex(@"/downloads/([a-f0-9-]{36})")]
    private static partial Regex JobIdRegex();

    [GeneratedRegex("""href="([^"]*/downloads/[a-f0-9-]{36}/file[^"]*)""" , RegexOptions.Singleline)]
    private static partial Regex FileLinkRegex();

    [GeneratedRegex(@"(fallid|no disponible|error al)", RegexOptions.IgnoreCase)]
    private static partial Regex ErrorStateRegex();
}
