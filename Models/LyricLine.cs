namespace FrikiMusic.Models;

public class LyricLine
{
    public TimeSpan Time { get; set; }
    public string Text { get; set; } = string.Empty;

     
     
     
     
     
     
     
     
    public List<LyricWord>? Words { get; set; }
}

public class LyricWord
{
    public TimeSpan Time { get; set; }
    public string Text { get; set; } = string.Empty;
}
