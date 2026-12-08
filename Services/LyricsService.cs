using System.Globalization;
using System.IO;
using System.Text.RegularExpressions;
using FrikiMusic.Models;
using FrikiMusic.Services.Lyrics;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
 
 
 
public class LyricsService
{
    private static readonly Regex LrcLineRegex = new(@"^\[(\d+):(\d+(?:\.\d+)?)\](.*)$", RegexOptions.Compiled);

    private static readonly string OverrideDir = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic", "lyrics");

     
     
     
     
     
     
    public IReadOnlyList<ILyricsProvider> Providers { get; }

    public const string DefaultProviderId = "lrclib";

    public LyricsService(YoutubeSearchService youtube)
    {
        Providers = new List<ILyricsProvider>
        {
            new LrcLibProvider(),
            new KuGouProvider(),
            new SimpMusicLyricsProvider(youtube.TryGetCachedVideoId),
            new PaxsenixNetEaseLyricsProvider(),
            new YouLyPlusProvider(),
        };
    }

    public ILyricsProvider GetProvider(string? providerId) =>
        Providers.FirstOrDefault(p => p.Id == providerId) ?? Providers[0];

     
     
     
     
     
     
    public void SetDiagnosticLogger(Action<string>? log)
    {
        foreach (var provider in Providers)
            provider.Log = log;
    }

    public const string WordByWordProviderId = "youlyplus";

    public async Task<LyricsResult?> GetLyricsAsync(Song song, string? providerId = null, bool preferWordByWord = false, CancellationToken ct = default)
    {
         
         
         
        var overridePath = OverridePathFor(song);
        if (File.Exists(overridePath))
        {
            var raw = await File.ReadAllTextAsync(overridePath, ct);
            return new LyricsResult { RawLrc = raw, Lines = ParseLrc(raw) };
        }

         
         
         
         
         
         
        if (preferWordByWord)
        {
            var wordProvider = GetProvider(WordByWordProviderId);
            var wordRawLrc = await SafeFetchAsync(wordProvider, song, ct);
            if (!string.IsNullOrWhiteSpace(wordRawLrc))
            {
                var wordLines = ParseLrc(wordRawLrc);
                if (wordLines.Any(l => l.Words is { Count: > 0 }))
                    return new LyricsResult { RawLrc = wordRawLrc, Lines = wordLines };
            }
        }

        var provider = GetProvider(providerId);
        var rawLrc = await SafeFetchAsync(provider, song, ct);

        if (string.IsNullOrWhiteSpace(rawLrc))
            return null;

        return new LyricsResult { RawLrc = rawLrc, Lines = ParseLrc(rawLrc) };
    }

     
     
     
     
     
    public void SaveOverride(Song song, string rawLrc)
    {
        try
        {
            Directory.CreateDirectory(OverrideDir);
            File.WriteAllText(OverridePathFor(song), rawLrc);
        }
        catch
        {
             
        }
    }

    private static string OverridePathFor(Song song) => Path.Combine(OverrideDir, $"{song.Id}.lrc");

    private static async Task<string?> SafeFetchAsync(ILyricsProvider provider, Song song, CancellationToken ct)
    {
        try
        {
            return await provider.FetchRawLrcAsync(song, ct);
        }
        catch
        {
            return null;
        }
    }

     
     
     
    private static readonly Regex WordTagRegex = new(@"<(\d+):(\d+(?:\.\d+)?)>", RegexOptions.Compiled);

    public static List<LyricLine> ParseLrc(string lrc)
    {
        var lines = new List<LyricLine>();

        foreach (var rawLine in lrc.Split('\n'))
        {
            var match = LrcLineRegex.Match(rawLine);
            if (!match.Success)
                continue;

            var minutes = int.Parse(match.Groups[1].Value, CultureInfo.InvariantCulture);
            var seconds = double.Parse(match.Groups[2].Value, CultureInfo.InvariantCulture);
            var lineTime = TimeSpan.FromMinutes(minutes) + TimeSpan.FromSeconds(seconds);
            var rest = match.Groups[3].Value;

            var wordMatches = WordTagRegex.Matches(rest);
            List<LyricWord>? words = null;
            string text;

            if (wordMatches.Count > 0)
            {
                 
                 
                 
                 
                 
                words = new List<LyricWord>(wordMatches.Count);
                var plain = new System.Text.StringBuilder();

                for (var i = 0; i < wordMatches.Count; i++)
                {
                    var wordMatch = wordMatches[i];
                    var wMinutes = int.Parse(wordMatch.Groups[1].Value, CultureInfo.InvariantCulture);
                    var wSeconds = double.Parse(wordMatch.Groups[2].Value, CultureInfo.InvariantCulture);
                    var wordStart = wordMatch.Index + wordMatch.Length;
                    var wordEnd = i + 1 < wordMatches.Count ? wordMatches[i + 1].Index : rest.Length;
                    var wordText = rest[wordStart..wordEnd];

                    words.Add(new LyricWord
                    {
                        Time = TimeSpan.FromMinutes(wMinutes) + TimeSpan.FromSeconds(wSeconds),
                        Text = wordText
                    });
                    plain.Append(wordText);
                }

                text = plain.ToString().Trim();
            }
            else
            {
                text = rest.Trim();
            }

            if (text.Length == 0)
                continue;

            lines.Add(new LyricLine
            {
                Time = lineTime,
                Text = text,
                Words = words
            });
        }

        return lines;
    }
}
