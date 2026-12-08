using System.IO;
using System.Linq;
using FrikiMusic.Models;
using TagLib;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
 
 
 
public class LocalLibraryService
{
    private static readonly string CoverCacheDir = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic", "cache", "local-covers");

     
     
     
     
     
     
     
     
    private static readonly string[] AudioExtensions =
    {
        "*.mp3", "*.m4a", "*.webm", "*.wav", "*.flac", "*.ogg", "*.opus", "*.aac"
    };

     
     
     
     
     
    private static IEnumerable<string> RootFolders()
    {
        yield return Environment.GetFolderPath(Environment.SpecialFolder.MyMusic);
    }

     
     
     
     
     
     
     
    public Task<List<Song>> ScanAsync(CancellationToken ct = default)
    {
        return Task.Run(() =>
        {
            Directory.CreateDirectory(CoverCacheDir);

            var songs = new List<Song>();
            var seenPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

            foreach (var root in RootFolders())
            {
                if (ct.IsCancellationRequested)
                    break;

                if (!Directory.Exists(root))
                    continue;

                foreach (var pattern in AudioExtensions)
                {
                    if (ct.IsCancellationRequested)
                        break;

                     
                     
                     
                     
                     
                     
                     
                    try
                    {
                        foreach (var path in Directory.EnumerateFiles(root, pattern, SearchOption.AllDirectories))
                        {
                            if (ct.IsCancellationRequested)
                                break;

                             
                             
                             
                             
                            if (!seenPaths.Add(Path.GetFullPath(path)))
                                continue;

                            var song = TryReadSong(path);
                            if (song is not null)
                                songs.Add(song);
                        }
                    }
                    catch
                    {
                         
                         
                    }
                }
            }

            return songs.OrderBy(s => s.ArtistName).ThenBy(s => s.Title).ToList();
        }, ct);
    }

    private static Song? TryReadSong(string path)
    {
         
         
         
         
         
         
         
        var (filenameArtist, filenameTitle) = SplitArtistTitleFromFileName(path);

        try
        {
            using var file = TagLib.File.Create(path);
            var tag = file.Tag;

            var title = filenameTitle
                ?? (string.IsNullOrWhiteSpace(tag.Title) ? Path.GetFileNameWithoutExtension(path) : tag.Title);

            var artist = filenameArtist
                ?? (string.IsNullOrWhiteSpace(tag.FirstPerformer) ? "Artista desconocido" : tag.FirstPerformer);

            var song = new Song
            {
                 
                 
                Id = "local:" + path,
                Title = title,
                ArtistName = artist,
                AlbumName = tag.Album ?? string.Empty,
                TrackNumber = tag.Track > 0 ? (int)tag.Track : null,
                Duration = file.Properties?.Duration,
                LocalFilePath = path,
                ImageUrl = TryExtractCoverToCache(tag, path)
            };

            return song;
        }
        catch
        {
             
             
             
             
            return TryBuildFallbackSong(path, filenameArtist, filenameTitle);
        }
    }

     
     
     
     
     
     
     
    private static (string? Artist, string? Title) SplitArtistTitleFromFileName(string path)
    {
        var nameWithoutExt = Path.GetFileNameWithoutExtension(path);
        var separatorIndex = nameWithoutExt.IndexOf(" - ", StringComparison.Ordinal);
        if (separatorIndex <= 0)
            return (null, null);

        var artist = nameWithoutExt[..separatorIndex].Trim();
        var title = nameWithoutExt[(separatorIndex + 3)..].Trim();

        if (string.IsNullOrWhiteSpace(artist) || string.IsNullOrWhiteSpace(title))
            return (null, null);

        return (artist, title);
    }

     
     
     
     
     
     
    private static Song? TryBuildFallbackSong(string path, string? filenameArtist, string? filenameTitle)
    {
        try
        {
            var nameWithoutExt = Path.GetFileNameWithoutExtension(path);

            return new Song
            {
                Id = "local:" + path,
                Title = filenameTitle ?? nameWithoutExt,
                ArtistName = filenameArtist ?? "Artista desconocido",
                AlbumName = string.Empty,
                LocalFilePath = path,
                ImageUrl = string.Empty
            };
        }
        catch
        {
            return null;
        }
    }

     
     
     
     
     
     
    private static string TryExtractCoverToCache(Tag tag, string mp3Path)
    {
        try
        {
            var picture = tag.Pictures?.FirstOrDefault();
            if (picture is null || picture.Data.Data.Length == 0)
                return string.Empty;

            var cacheFileName = Path.GetFileNameWithoutExtension(mp3Path) + "_"
                + Math.Abs(mp3Path.GetHashCode()) + ".jpg";
            var cachePath = Path.Combine(CoverCacheDir, cacheFileName);

            if (!System.IO.File.Exists(cachePath))
                System.IO.File.WriteAllBytes(cachePath, picture.Data.Data);

            return cachePath;
        }
        catch
        {
            return string.Empty;
        }
    }
}