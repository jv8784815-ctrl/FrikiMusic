using System.IO;
using System.Text.Json;
using FrikiMusic.Models;

namespace FrikiMusic.Services;

 
 
 
 
 
public class PlaylistService
{
    private static readonly string DirPath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic");

    private static readonly string FilePath = Path.Combine(DirPath, "playlists.json");

    private readonly List<Playlist> _playlists;

    public PlaylistService()
    {
        _playlists = Load();
    }

    public IReadOnlyList<Playlist> GetAll() => _playlists;

    public Playlist Create(string name)
    {
        var playlist = new Playlist { Name = name };
        _playlists.Add(playlist);
        Save();
        return playlist;
    }

    public void Delete(string playlistId)
    {
        _playlists.RemoveAll(p => p.Id == playlistId);
        Save();
    }

     
    public bool AddSong(string playlistId, Song song)
    {
        var playlist = _playlists.FirstOrDefault(p => p.Id == playlistId);
        if (playlist is null)
            return false;

        if (playlist.Songs.Any(s => s.Id == song.Id))
            return false;

        playlist.Songs.Add(song);
        Save();
        return true;
    }

    public void RemoveSong(string playlistId, Song song)
    {
        var playlist = _playlists.FirstOrDefault(p => p.Id == playlistId);
        if (playlist is null)
            return;

        playlist.Songs.RemoveAll(s => s.Id == song.Id);
        Save();
    }

    private static List<Playlist> Load()
    {
        try
        {
            if (File.Exists(FilePath))
            {
                var json = File.ReadAllText(FilePath);
                var data = JsonSerializer.Deserialize<List<Playlist>>(json);
                if (data is not null)
                    return data;
            }
        }
        catch
        {
             
        }

        return new List<Playlist>();
    }

    private void Save()
    {
        try
        {
            Directory.CreateDirectory(DirPath);
            var json = JsonSerializer.Serialize(_playlists);
            File.WriteAllText(FilePath, json);
        }
        catch
        {
             
        }
    }
}
