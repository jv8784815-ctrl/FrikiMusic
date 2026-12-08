namespace FrikiMusic.Models;

public class Song
{
    public string Id { get; set; } = string.Empty;
    public string Title { get; set; } = string.Empty;
    public string ArtistName { get; set; } = string.Empty;
    public string AlbumName { get; set; } = string.Empty;

     
    public string ArtistId { get; set; } = string.Empty;

     
    public string AlbumId { get; set; } = string.Empty;
    public string ImageUrl { get; set; } = string.Empty;
    public int? TrackNumber { get; set; }
    public TimeSpan? Duration { get; set; }

     
     
     
     
     
     
    public string? LocalFilePath { get; set; }

    public string DurationText => Duration.HasValue
        ? Duration.Value.ToString(Duration.Value.Hours > 0 ? @"h\:mm\:ss" : @"mm\:ss")
        : "--:--";
}