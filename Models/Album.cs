namespace FrikiMusic.Models;

public class Album
{
    public string Id { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public string ImageUrl { get; set; } = string.Empty;
    public string ReleaseDate { get; set; } = string.Empty;
    public int TotalTracks { get; set; }
    public string AlbumType { get; set; } = string.Empty;  

    public string YearText => ReleaseDate.Length >= 4 ? ReleaseDate[..4] : "----";
}
