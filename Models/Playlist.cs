namespace FrikiMusic.Models;

public class Playlist
{
    public string Id { get; set; } = Guid.NewGuid().ToString("N");
    public string Name { get; set; } = string.Empty;
    public List<Song> Songs { get; set; } = new();

    public string CoverUrl => Songs.Count > 0 ? Songs[0].ImageUrl : string.Empty;

    public string SongCountText => Songs.Count switch
    {
        0 => "Vacía",
        1 => "1 canción",
        _ => $"{Songs.Count} canciones"
    };
}
