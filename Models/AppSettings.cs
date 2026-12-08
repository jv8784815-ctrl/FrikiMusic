namespace FrikiMusic.Models;

public class AppSettings
{
    public string AccentColorHex { get; set; } = "#C97D3E";

     
     
     
     
     
     
    public bool DynamicColorEnabled { get; set; } = true;

     
     
     
     
     
    public double LyricsFontSize { get; set; } = 17;

     
    public string LyricsTextPosition { get; set; } = "Center";

     
    public string LyricsAnimationStyle { get; set; } = "Fade";

     
    public double LyricsLineSpacing { get; set; } = 1.2;

     
    public string PlayerSliderStyle { get; set; } = "Standard";

     
    public bool PureBlackEnabled { get; set; } = false;

     
     
     
     
     
     
     
    public bool TrimSilenceEnabled { get; set; } = false;

     
    public double TrimStartSeconds { get; set; } = 6;

     
    public double TrimEndSeconds { get; set; } = 6;

     
    public bool HidePlayerThumbnail { get; set; } = false;

     
     
     
     
     
     
     
    public string PlayerBackgroundStyle { get; set; } = "FollowTheme";

     
     
     
     
     
    public bool InstallCounted { get; set; } = false;

     
     
     
     
     
     
    public double CrossfadeSeconds { get; set; } = 0;

     
     
     
     
    public string LyricsProviderId { get; set; } = "lrclib";

     
     
     
     
     
     
     
    public bool WordByWordLyricsEnabled { get; set; } = false;

    /// <summary>
    /// Cuando está activo, las descargas intentan primero traer el audio lossless
    /// (FLAC / Hi-Res) vía superflac.com de forma silenciosa; si falla, cae a la
    /// descarga normal por YouTube.
    /// </summary>
    public bool LosslessDownloadsEnabled { get; set; } = false;
}