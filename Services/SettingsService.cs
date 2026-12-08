using System.IO;
using System.Text.Json;
using FrikiMusic.Models;

namespace FrikiMusic.Services;

 
 
 
 
public class SettingsService
{
    private static readonly string DirPath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic");

    private static readonly string FilePath = Path.Combine(DirPath, "settings.json");

    public AppSettings Load()
    {
        try
        {
            if (File.Exists(FilePath))
            {
                var json = File.ReadAllText(FilePath);
                var settings = JsonSerializer.Deserialize<AppSettings>(json);
                if (settings is not null)
                    return settings;
            }
        }
        catch
        {
             
        }

        return new AppSettings();
    }

    public void Save(AppSettings settings)
    {
        try
        {
            Directory.CreateDirectory(DirPath);
            var json = JsonSerializer.Serialize(settings);
            File.WriteAllText(FilePath, json);
        }
        catch
        {
             
        }
    }
}
