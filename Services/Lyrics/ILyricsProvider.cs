using FrikiMusic.Models;

namespace FrikiMusic.Services.Lyrics;

 
 
 
 
 
 
 
 
public interface ILyricsProvider
{
     
    string Id { get; }

     
    string DisplayName { get; }

     
     
     
     
     
     
    Action<string>? Log { get; set; }

     
     
     
     
     
     
    Task<string?> FetchRawLrcAsync(Song song, CancellationToken ct);
}
