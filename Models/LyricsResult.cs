namespace FrikiMusic.Models;

public class LyricsResult
{
    public List<LyricLine> Lines { get; set; } = new();
    public string RawLrc { get; set; } = string.Empty;
}
