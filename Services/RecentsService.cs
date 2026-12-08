using System.IO;
using System.Text.Json;
using FrikiMusic.Models;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
public class RecentsService
{
    public const int MaxItems = 15;

    private static readonly string DirPath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic");

    private static readonly string FilePath = Path.Combine(DirPath, "recents.json");

    public RecentsData Load()
    {
        try
        {
            if (File.Exists(FilePath))
            {
                var json = File.ReadAllText(FilePath);
                var data = JsonSerializer.Deserialize<RecentsData>(json);
                if (data is not null)
                    return data;
            }
        }
        catch
        {
             
        }

        return new RecentsData();
    }

    public void Save(RecentsData data)
    {
        try
        {
            Directory.CreateDirectory(DirPath);
            var json = JsonSerializer.Serialize(data);
            File.WriteAllText(FilePath, json);
        }
        catch
        {
             
        }
    }

    public void AddArtist(RecentsData data, Artist artist) => AddTo(data.Artists, artist, a => a.Id);

    public void AddAlbum(RecentsData data, Album album) => AddTo(data.Albums, album, a => a.Id);

    public void AddSong(RecentsData data, Song song) => AddTo(data.Songs, song, s => s.Id);

    private static void AddTo<T>(List<T> list, T item, Func<T, string> keySelector)
    {
        var key = keySelector(item);
        if (!string.IsNullOrEmpty(key))
            list.RemoveAll(x => keySelector(x) == key);

        list.Insert(0, item);

        if (list.Count > MaxItems)
            list.RemoveRange(MaxItems, list.Count - MaxItems);
    }
}
