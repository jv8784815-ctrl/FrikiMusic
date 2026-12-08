using System.Net.Http;
using System.Net.Http.Json;
using FrikiMusic.Models;
using FrikiMusic.Services.DeezerDtos;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
public class DeezerService
{
    private const string ApiBase = "https://api.deezer.com";
    private readonly HttpClient _http = new();

    public async Task<List<Artist>> SearchArtistsAsync(string query, int limit = 5)
    {
        var url = $"{ApiBase}/search/artist?q={Uri.EscapeDataString(query)}&limit={limit}";
        var data = await _http.GetFromJsonAsync<ArtistSearchResponse>(url);
        return (data?.Data ?? new List<ArtistDto>()).Select(MapArtist).ToList();
    }

     
     
     
     
     
     
     
     
     
     
    public async Task<Artist?> SearchTopArtistAsync(string query, int candidatePoolSize = 15)
    {
        var candidates = await SearchArtistsAsync(query, candidatePoolSize);
        if (candidates.Count == 0)
            return null;

        var normalizedQuery = Normalize(query);

         
        var exact = candidates.FirstOrDefault(a => Normalize(a.Name) == normalizedQuery);
        if (exact is not null)
            return exact;

         
         
         
         
        var closeMatches = candidates
            .Where(a =>
            {
                var name = Normalize(a.Name);
                return name.Contains(normalizedQuery) || normalizedQuery.Contains(name);
            })
            .ToList();

        if (closeMatches.Count > 0)
            return closeMatches.OrderByDescending(a => a.Followers).First();

         
         
         
         
        return null;
    }

     
     
     
     
     
    private static string Normalize(string s)
    {
        if (string.IsNullOrWhiteSpace(s))
            return string.Empty;

        var formD = s.Trim().Normalize(System.Text.NormalizationForm.FormD);
        var sb = new System.Text.StringBuilder();
        foreach (var c in formD)
        {
            if (System.Globalization.CharUnicodeInfo.GetUnicodeCategory(c)
                != System.Globalization.UnicodeCategory.NonSpacingMark)
            {
                sb.Append(c);
            }
        }

        return sb.ToString()
            .Normalize(System.Text.NormalizationForm.FormC)
            .ToLowerInvariant();
    }

    public async Task<List<Song>> SearchTracksAsync(string query, int limit = 15)
    {
        var url = $"{ApiBase}/search/track?q={Uri.EscapeDataString(query)}&limit={limit}";
        var data = await _http.GetFromJsonAsync<TrackListResponse>(url);
        return (data?.Data ?? new List<TrackDto>()).Select(t => MapSong(t)).ToList();
    }

    public async Task<List<Song>> GetArtistTopTracksAsync(Artist artist)
    {
        var url = $"{ApiBase}/artist/{artist.Id}/top?limit=10";
        var data = await _http.GetFromJsonAsync<TrackListResponse>(url);
        return (data?.Data ?? new List<TrackDto>()).Select(t => MapSong(t)).ToList();
    }

    public async Task<List<Album>> GetArtistAlbumsAsync(Artist artist)
    {
        var url = $"{ApiBase}/artist/{artist.Id}/albums?limit=50";
        var data = await _http.GetFromJsonAsync<ArtistAlbumsResponse>(url);

        var albums = (data?.Data ?? new List<AlbumDto>())
            .Where(a => a.RecordType is "album" or "ep")
            .Select(MapAlbum)
            .ToList();

         
        return albums
            .GroupBy(a => a.Name.Trim().ToLowerInvariant())
            .Select(g => g.First())
            .OrderByDescending(a => a.ReleaseDate)
            .ToList();
    }

    public async Task<List<Song>> GetAlbumTracksAsync(Album album)
    {
        var url = $"{ApiBase}/album/{album.Id}/tracks?limit=50";
        var data = await _http.GetFromJsonAsync<TrackListResponse>(url);
        var tracks = data?.Data ?? new List<TrackDto>();

        return tracks
            .OrderBy(t => t.TrackPosition)
            .Select(t => MapSong(t, album))
            .ToList();
    }

     
     
     
     
     
    public async Task<Artist?> GetArtistByIdAsync(string artistId)
    {
        if (string.IsNullOrWhiteSpace(artistId))
            return null;

        try
        {
            var dto = await _http.GetFromJsonAsync<ArtistDto>($"{ApiBase}/artist/{artistId}");
            return dto is null ? null : MapArtist(dto);
        }
        catch
        {
            return null;
        }
    }

     
     
     
     
    public async Task<Album?> GetAlbumByIdAsync(string albumId)
    {
        if (string.IsNullOrWhiteSpace(albumId))
            return null;

        try
        {
            var dto = await _http.GetFromJsonAsync<AlbumDto>($"{ApiBase}/album/{albumId}");
            return dto is null ? null : MapAlbum(dto);
        }
        catch
        {
            return null;
        }
    }

     

    private static Artist MapArtist(ArtistDto dto) => new()
    {
        Id = dto.Id.ToString(),
        Name = dto.Name,
        ImageUrl = string.IsNullOrEmpty(dto.PictureXl) ? dto.PictureBig : dto.PictureXl,
        Followers = dto.NbFan
    };

    private static Album MapAlbum(AlbumDto dto) => new()
    {
        Id = dto.Id.ToString(),
        Name = dto.Title,
        ImageUrl = string.IsNullOrEmpty(dto.CoverXl) ? dto.CoverBig : dto.CoverXl,
        ReleaseDate = dto.ReleaseDate,
        TotalTracks = dto.NbTracks,
        AlbumType = dto.RecordType
    };

    private static Song MapSong(TrackDto dto, Album? albumOverride = null) => new()
    {
        Id = dto.Id.ToString(),
        Title = dto.Title,
        ArtistName = dto.Artist?.Name ?? string.Empty,
        ArtistId = dto.Artist?.Id is > 0 ? dto.Artist.Id.ToString() : string.Empty,
        AlbumName = albumOverride?.Name ?? dto.Album?.Title ?? string.Empty,
        AlbumId = albumOverride?.Id ?? (dto.Album?.Id is > 0 ? dto.Album.Id.ToString() : string.Empty),
        ImageUrl = albumOverride?.ImageUrl
            ?? (string.IsNullOrEmpty(dto.Album?.CoverXl) ? dto.Album?.CoverBig ?? string.Empty : dto.Album!.CoverXl),
        TrackNumber = dto.TrackPosition > 0 ? dto.TrackPosition : null,
        Duration = TimeSpan.FromSeconds(dto.Duration)
    };
}