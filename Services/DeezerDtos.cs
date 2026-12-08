using System.Text.Json.Serialization;

namespace FrikiMusic.Services.DeezerDtos;

internal class ArtistDto
{
    [JsonPropertyName("id")]
    public long Id { get; set; }

    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;

    [JsonPropertyName("picture_xl")]
    public string PictureXl { get; set; } = string.Empty;

    [JsonPropertyName("picture_big")]
    public string PictureBig { get; set; } = string.Empty;

    [JsonPropertyName("nb_fan")]
    public long NbFan { get; set; }
}

internal class ArtistSearchResponse
{
    [JsonPropertyName("data")]
    public List<ArtistDto> Data { get; set; } = new();
}

internal class AlbumDto
{
    [JsonPropertyName("id")]
    public long Id { get; set; }

    [JsonPropertyName("title")]
    public string Title { get; set; } = string.Empty;

    [JsonPropertyName("cover_xl")]
    public string CoverXl { get; set; } = string.Empty;

    [JsonPropertyName("cover_big")]
    public string CoverBig { get; set; } = string.Empty;

    [JsonPropertyName("release_date")]
    public string ReleaseDate { get; set; } = string.Empty;

    [JsonPropertyName("nb_tracks")]
    public int NbTracks { get; set; }

    [JsonPropertyName("record_type")]
    public string RecordType { get; set; } = string.Empty;
}

internal class ArtistAlbumsResponse
{
    [JsonPropertyName("data")]
    public List<AlbumDto> Data { get; set; } = new();
}

internal class ArtistRefDto
{
    [JsonPropertyName("id")]
    public long Id { get; set; }

    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;
}

internal class TrackDto
{
    [JsonPropertyName("id")]
    public long Id { get; set; }

    [JsonPropertyName("title")]
    public string Title { get; set; } = string.Empty;

    [JsonPropertyName("duration")]
    public int Duration { get; set; }  

    [JsonPropertyName("track_position")]
    public int TrackPosition { get; set; }

    [JsonPropertyName("artist")]
    public ArtistRefDto? Artist { get; set; }

    [JsonPropertyName("album")]
    public AlbumDto? Album { get; set; }
}

internal class TrackListResponse
{
    [JsonPropertyName("data")]
    public List<TrackDto> Data { get; set; } = new();
}
