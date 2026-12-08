namespace FrikiMusic.Models;

 
 
 
 
 
 
 
public class RecentsData
{
    public List<Artist> Artists { get; set; } = new();
    public List<Album> Albums { get; set; } = new();
    public List<Song> Songs { get; set; } = new();
}
