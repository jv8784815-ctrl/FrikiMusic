using System.Collections.Concurrent;
using System.IO;
using System.Net.Http;
using System.Text.Json;
using FrikiMusic.Models;
using YoutubeExplode;
using YoutubeExplode.Common;
using YoutubeExplode.Search;
using YoutubeExplode.Videos;
using YoutubeExplode.Videos.Streams;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
public class YoutubeSearchService
{
    private readonly YoutubeClient _youtube = new();
    private readonly HttpClient _http = new();

     
     
     
    private readonly InnerTubeStreamResolver _innerTube = new();

    private readonly ConcurrentDictionary<string, Task<ResolvedStream>> _streamInfoCache = new();

     
     
     
     
     
     
     
    private sealed record ResolvedStream(string Url, string ContainerExtension, IStreamInfo? YoutubeExplodeStream);

     
     
    private readonly ConcurrentDictionary<string, Task<StreamManifest>> _manifestCache = new();

     
     
     
     
     
    private readonly SemaphoreSlim _prefetchThrottle = new(4);

     
    private static readonly string CacheDirPath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic");

    private static readonly string CacheFilePath = Path.Combine(CacheDirPath, "youtube_cache.json");

    private readonly ConcurrentDictionary<string, string> _videoIdCache = LoadVideoIdCache();
    private readonly object _cacheSaveLock = new();

    public async Task<string> ResolveStreamUrlAsync(Song song)
    {
        var info = await ResolveStreamInfoAsync(song);
        return info.Url;
    }

    private Task<ResolvedStream> ResolveStreamInfoAsync(Song song)
    {
        return _streamInfoCache.GetOrAdd(song.Id, _ => ResolveAsync(song));
    }

    public void Prefetch(Song song)
    {
        if (_streamInfoCache.ContainsKey(song.Id))
            return;

        _ = PrefetchThrottledAsync(song);
    }

    private async Task PrefetchThrottledAsync(Song song)
    {
        await _prefetchThrottle.WaitAsync();
        try
        {
            await ResolveStreamInfoAsync(song);
        }
        catch
        {
             
             
        }
        finally
        {
            _prefetchThrottle.Release();
        }
    }

     
     
     
     
     
     
     
    public async Task<Song?> TryResolveSongFromUrlAsync(string input)
    {
        var trimmed = input?.Trim();
        if (string.IsNullOrEmpty(trimmed))
            return null;

        VideoId videoId;
        try
        {
            var parsed = VideoId.TryParse(trimmed);
            if (parsed is null)
                return null;

            videoId = parsed.Value;
        }
        catch
        {
            return null;
        }

        try
        {
            var video = await _youtube.Videos.GetAsync(videoId);

            var song = new Song
            {
                Id = $"yt:{videoId.Value}",
                Title = video.Title,
                ArtistName = video.Author.ChannelTitle,
                AlbumName = string.Empty,
                ImageUrl = video.Thumbnails.GetWithHighestResolution()?.Url ?? string.Empty,
                Duration = video.Duration,
            };

             
             
            CacheVideoId(song.Id, videoId.Value);

            return song;
        }
        catch
        {
             
            return null;
        }
    }

     
     
     
     
     
     
     
     
     
     
    public async Task<string> DownloadAsync(Song song, string destinationFolder, IProgress<double>? progress = null, CancellationToken ct = default)
    {
        var resolved = await ResolveStreamInfoAsync(song);
        var fileName = SanitizeFileName($"{song.ArtistName} - {song.Title}") + "." + resolved.ContainerExtension;

        Directory.CreateDirectory(destinationFolder);
        var fullPath = Path.Combine(destinationFolder, fileName);

        if (resolved.YoutubeExplodeStream is not null)
        {
             
             
            await _youtube.Videos.Streams.DownloadAsync(resolved.YoutubeExplodeStream, fullPath, progress, ct);
        }
        else
        {
             
             
            await DownloadDirectUrlAsync(resolved.Url, fullPath, progress, ct);
        }

        await TryTagFileAsync(fullPath, song, ct);

        return fullPath;
    }

    private async Task DownloadDirectUrlAsync(string url, string destinationPath, IProgress<double>? progress, CancellationToken ct)
    {
        using var response = await _http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct);
        response.EnsureSuccessStatusCode();

        var totalBytes = response.Content.Headers.ContentLength;
        await using var httpStream = await response.Content.ReadAsStreamAsync(ct);
        await using var fileStream = new FileStream(destinationPath, FileMode.Create, FileAccess.Write, FileShare.None);

        var buffer = new byte[81920];
        long totalRead = 0;
        int read;
        while ((read = await httpStream.ReadAsync(buffer, ct)) > 0)
        {
            await fileStream.WriteAsync(buffer.AsMemory(0, read), ct);
            totalRead += read;
            if (totalBytes is > 0)
                progress?.Report((double)totalRead / totalBytes.Value);
        }
    }

     
     
     
     
     
     
     
    private async Task TryTagFileAsync(string filePath, Song song, CancellationToken ct)
    {
        try
        {
            using var file = TagLib.File.Create(filePath);

             
             
             
             
             
             
             
             
             
             
             
             
             
             
             
             
             
            TagLib.Tag tag;
            if (file is TagLib.Mpeg4.File mp4File)
            {
                var appleTag = (TagLib.Mpeg4.AppleTag)mp4File.GetTag(TagLib.TagTypes.Apple, true);
                appleTag.Clear();
                tag = appleTag;
            }
            else
            {
                file.RemoveTags(TagLib.TagTypes.AllTags);
                tag = file.Tag;
            }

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
             
             
             
        }
    }

     
     
     
     
     
     
    private async Task<TagLib.Picture?> TryDownloadCoverAsync(string imageUrl, CancellationToken ct)
    {
        if (string.IsNullOrWhiteSpace(imageUrl))
            return null;

        try
        {
            var bytes = File.Exists(imageUrl)
                ? await File.ReadAllBytesAsync(imageUrl, ct)
                : await _http.GetByteArrayAsync(imageUrl, ct);

            if (bytes.Length == 0)
                return null;

            return new TagLib.Picture(new TagLib.ByteVector(bytes))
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

    private async Task<ResolvedStream> ResolveAsync(Song song)
    {
         
         
         
        if (_videoIdCache.TryGetValue(song.Id, out var cachedVideoId))
        {
            try
            {
                return await ResolveAudioStreamAsync(cachedVideoId);
            }
            catch
            {
                 
                 
            }
        }

        return await ResolveFromScratchAsync(song);
    }

     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
    private async Task<ResolvedStream> ResolveFromScratchAsync(Song song)
    {
        var query = $"{song.ArtistName} {song.Title} audio";

        var candidates = new List<VideoSearchResult>();
        await foreach (var result in _youtube.Search.GetVideosAsync(query))
        {
            if (result is VideoSearchResult video)
                candidates.Add(video);

             
             
             
            if (candidates.Count >= 8)
                break;
        }

        if (candidates.Count == 0)
            throw new InvalidOperationException($"No se encontró audio en YouTube para \"{song.Title}\".");

        var ordered = candidates.OrderByDescending(v => ScoreMatch(song, v)).ToList();

        Exception? lastError = null;
        var attempts = 0;

        foreach (var video in ordered)
        {
            attempts++;

            try
            {
                var stream = await ResolveAudioStreamAsync(video.Id.Value);
                CacheVideoId(song.Id, video.Id.Value);
                return stream;
            }
            catch (Exception ex)
            {
                lastError = ex;
            }

             
             
             
            if (attempts >= 3)
                break;
        }

        throw lastError ?? new InvalidOperationException("No se encontró un stream de audio para este video.");
    }

     
     
     
     
     
     
    private static double ScoreMatch(Song song, VideoSearchResult video)
    {
        double score = 0;

        if (song.Duration is { } expected && video.Duration is { } actual)
        {
            var diff = Math.Abs((actual - expected).TotalSeconds);
            score += Math.Max(0, 60 - diff);  
        }

        var normalizedTitle = NormalizeForMatch(song.Title);
        var normalizedVideoTitle = NormalizeForMatch(video.Title);
        if (normalizedTitle.Length > 0 && normalizedVideoTitle.Contains(normalizedTitle))
            score += 40;

        if (!string.IsNullOrWhiteSpace(song.ArtistName))
        {
            var normalizedArtist = NormalizeForMatch(song.ArtistName);
            if (normalizedVideoTitle.Contains(normalizedArtist))
                score += 20;

            var normalizedChannel = NormalizeForMatch(video.Author?.ChannelTitle ?? string.Empty);
            if (normalizedChannel.Contains(normalizedArtist))
                score += 15;
        }

        return score;
    }

    private static string NormalizeForMatch(string text)
    {
        if (string.IsNullOrWhiteSpace(text))
            return string.Empty;

        var formD = text.Trim().Normalize(System.Text.NormalizationForm.FormD);
        var sb = new System.Text.StringBuilder();
        foreach (var c in formD)
        {
            if (System.Globalization.CharUnicodeInfo.GetUnicodeCategory(c)
                != System.Globalization.UnicodeCategory.NonSpacingMark)
            {
                sb.Append(c);
            }
        }

        return sb.ToString().Normalize(System.Text.NormalizationForm.FormC).ToLowerInvariant();
    }

     
     
     
     
     
     
     
    private async Task<ResolvedStream> ResolveAudioStreamAsync(string videoId)
    {
        var innerTubeResult = await _innerTube.ResolveStreamUrlAsync(videoId);
        if (innerTubeResult is not null)
        {
            return new ResolvedStream(innerTubeResult.Url, ExtensionFromMimeType(innerTubeResult.MimeType), null);
        }

        var manifest = await GetManifestAsync(videoId);
        var stream = manifest.GetAudioOnlyStreams().GetWithHighestBitrate()
            ?? throw new InvalidOperationException("No se encontró un stream de audio para este video.");

        var extension = stream.Container.Name.Equals("mp4", StringComparison.OrdinalIgnoreCase) ? "m4a" : stream.Container.Name;
        return new ResolvedStream(stream.Url, extension, stream);
    }

     
     
     
     
     
     
    private static string ExtensionFromMimeType(string? mimeType)
    {
        if (mimeType is not null && mimeType.Contains("webm", StringComparison.OrdinalIgnoreCase))
            return "webm";

        return "m4a";
    }

    private Task<StreamManifest> GetManifestAsync(string videoId)
    {
        return _manifestCache.GetOrAdd(videoId, id => _youtube.Videos.Streams.GetManifestAsync(id).AsTask());
    }

    private void CacheVideoId(string songId, string videoId)
    {
        _videoIdCache[songId] = videoId;
        SaveVideoIdCache();
    }

     
     
     
     
     
     
     
    public string? TryGetCachedVideoId(string songId) =>
        _videoIdCache.TryGetValue(songId, out var videoId) ? videoId : null;

    private static ConcurrentDictionary<string, string> LoadVideoIdCache()
    {
        try
        {
            if (File.Exists(CacheFilePath))
            {
                var json = File.ReadAllText(CacheFilePath);
                var data = JsonSerializer.Deserialize<Dictionary<string, string>>(json);
                if (data is not null)
                    return new ConcurrentDictionary<string, string>(data);
            }
        }
        catch
        {
             
        }

        return new ConcurrentDictionary<string, string>();
    }

    private void SaveVideoIdCache()
    {
        try
        {
            lock (_cacheSaveLock)
            {
                Directory.CreateDirectory(CacheDirPath);
                var json = JsonSerializer.Serialize(new Dictionary<string, string>(_videoIdCache));
                File.WriteAllText(CacheFilePath, json);
            }
        }
        catch
        {
             
             
        }
    }
}