using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace FrikiMusic.Services;

 
 
 
 
 
public sealed record InnerTubeStreamResult(string Url, string? MimeType);

 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
public sealed class InnerTubeStreamResolver
{
    private const string BaseUrl = "https://music.youtube.com/youtubei/v1/player";
    private const string PipedStreamsUrl = "https://pipedapi.kavin.rocks/streams/";

     
     
     
    private const string VisitorData = "CgtsZG1ySnZiQWtSbyiMjuGSBg%3D%3D";

    private readonly HttpClient _http;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
    };

    public InnerTubeStreamResolver()
    {
        _http = new HttpClient();
        _http.DefaultRequestHeaders.UserAgent.ParseAdd(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
        _http.DefaultRequestHeaders.Add("X-Goog-Api-Format-Version", "1");
        _http.DefaultRequestHeaders.Referrer = new Uri("https://music.youtube.com");
        _http.DefaultRequestHeaders.Add("Origin", "https://music.youtube.com");
        _http.Timeout = TimeSpan.FromSeconds(30);
    }

    public async Task<InnerTubeStreamResult?> ResolveStreamUrlAsync(string videoId, CancellationToken ct = default)
    {
        var androidMusic = await TryPlayerAsync(videoId, ClientProfiles.AndroidMusic, ct);
        if (androidMusic is not null && IsOk(androidMusic))
        {
            var result = ExtractBestAudio(androidMusic);
            if (result is not null)
                return result;
        }

        var tvhtml5 = await TryPlayerAsync(videoId, ClientProfiles.Tvhtml5, ct, embedUrl: $"https://www.youtube.com/watch?v={videoId}");
        if (tvhtml5 is not null && IsOk(tvhtml5))
        {
            var result = ExtractBestAudio(tvhtml5);
            if (result is not null && !result.Url.Contains("signatureCipher"))
                return result;

            var pipedResult = await TryPipedFallbackAsync(videoId, tvhtml5, ct);
            if (pipedResult is not null)
                return pipedResult;
        }

        var webRemix = await TryPlayerAsync(videoId, ClientProfiles.WebRemix, ct);
        if (webRemix is not null && IsOk(webRemix))
        {
            var result = ExtractBestAudio(webRemix);
            if (result is not null)
                return result;
        }

        var ios = await TryPlayerAsync(videoId, ClientProfiles.Ios, ct);
        if (ios is not null && IsOk(ios))
        {
            var result = ExtractBestAudio(ios);
            if (result is not null)
                return result;
        }

        return null;
    }

    private static bool IsOk(JsonDocument response)
    {
        return response.RootElement.TryGetProperty("playabilityStatus", out var status)
            && status.TryGetProperty("status", out var statusValue)
            && statusValue.GetString() == "OK";
    }

    private async Task<JsonDocument?> TryPlayerAsync(string videoId, ClientProfile profile, CancellationToken ct, string? embedUrl = null)
    {
        try
        {
            var request = new PlayerRequestDto
            {
                VideoId = videoId,
                Context = new ClientContextDto
                {
                    Client = new ClientDto
                    {
                        ClientName = profile.ClientName,
                        ClientVersion = profile.ClientVersion,
                        VisitorData = VisitorData,
                        OsVersion = profile.OsVersion,
                        Platform = profile.Platform,
                    },
                    ThirdParty = embedUrl is null ? null : new ThirdPartyDto { EmbedUrl = embedUrl },
                },
            };

            var url = $"{BaseUrl}?key={profile.ApiKey}&prettyPrint=false";
            using var response = await _http.PostAsJsonAsync(url, request, JsonOptions, ct);
            if (!response.IsSuccessStatusCode)
                return null;

            var stream = await response.Content.ReadAsStreamAsync(ct);
            return await JsonDocument.ParseAsync(stream, cancellationToken: ct);
        }
        catch
        {
            return null;
        }
    }

    private async Task<InnerTubeStreamResult?> TryPipedFallbackAsync(string videoId, JsonDocument tvhtml5Response, CancellationToken ct)
    {
        try
        {
            if (!tvhtml5Response.RootElement.TryGetProperty("streamingData", out var streamingData)
                || !streamingData.TryGetProperty("adaptiveFormats", out var adaptiveFormats))
            {
                return null;
            }

            using var pipedResponse = await _http.GetAsync(PipedStreamsUrl + videoId, ct);
            if (!pipedResponse.IsSuccessStatusCode)
                return null;

            var piped = await pipedResponse.Content.ReadFromJsonAsync<PipedResponseDto>(cancellationToken: ct);
            if (piped?.AudioStreams is null)
                return null;

            string? bestUrl = null;
            string? bestMimeType = null;
            long bestBitrate = 0;

            foreach (var format in adaptiveFormats.EnumerateArray())
            {
                var mimeType = format.TryGetProperty("mimeType", out var mt) ? mt.GetString() ?? "" : "";
                var bitrate = GetBitrate(format);

                if (!mimeType.StartsWith("audio"))
                    continue;

                var pipedStream = piped.AudioStreams.FirstOrDefault(s => s.Bitrate == bitrate);
                if (pipedStream is null || string.IsNullOrWhiteSpace(pipedStream.Url))
                    continue;

                if (bitrate > bestBitrate)
                {
                    bestUrl = pipedStream.Url;
                    bestMimeType = mimeType;
                    bestBitrate = bitrate;
                }
            }

            return bestUrl is null ? null : new InnerTubeStreamResult(bestUrl, bestMimeType);
        }
        catch
        {
            return null;
        }
    }

     
     
     
     
     
    private static long GetBitrate(JsonElement format)
    {
        if (!format.TryGetProperty("bitrate", out var br))
            return 0;

        return br.ValueKind switch
        {
            JsonValueKind.Number when br.TryGetInt64(out var n) => n,
            JsonValueKind.String when long.TryParse(br.GetString(), out var parsed) => parsed,
            _ => 0,
        };
    }

    private static InnerTubeStreamResult? ExtractBestAudio(JsonDocument response)
    {
        try
        {
            if (!response.RootElement.TryGetProperty("streamingData", out var streamingData))
                return null;

            string? bestUrl = null;
            string? bestMimeType = null;
            long bestBitrate = 0;

            if (streamingData.TryGetProperty("adaptiveFormats", out var adaptiveFormats))
            {
                foreach (var format in adaptiveFormats.EnumerateArray())
                {
                    var mimeType = format.TryGetProperty("mimeType", out var mt) ? mt.GetString() ?? "" : "";
                    var url = format.TryGetProperty("url", out var u) ? u.GetString() : null;
                    var bitrate = GetBitrate(format);

                    if (mimeType.StartsWith("audio") && url is not null && bitrate > bestBitrate)
                    {
                        bestUrl = url;
                        bestMimeType = mimeType;
                        bestBitrate = bitrate;
                    }
                }
            }

            if (bestUrl is null && streamingData.TryGetProperty("formats", out var formats))
            {
                foreach (var format in formats.EnumerateArray())
                {
                    var url = format.TryGetProperty("url", out var u) ? u.GetString() : null;
                    if (url is not null)
                    {
                        bestUrl = url;
                        bestMimeType = format.TryGetProperty("mimeType", out var mt) ? mt.GetString() : null;
                    }
                }
            }

            return bestUrl is null ? null : new InnerTubeStreamResult(bestUrl, bestMimeType);
        }
        catch
        {
            return null;
        }
    }

     
     

    private sealed record ClientProfile(string ClientName, string ClientVersion, string ApiKey, string? OsVersion = null, string? Platform = null);

    private static class ClientProfiles
    {
        public static readonly ClientProfile AndroidMusic = new(
            "ANDROID_MUSIC", "7.11.52", "AIzaSyAOghZGza2MQSZkY_zfZ370N-PUdXEo8AI");

        public static readonly ClientProfile Tvhtml5 = new(
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "AIzaSyDCU8hByM-4DrUqRUYnGn-3llEO78bcxq8");

        public static readonly ClientProfile WebRemix = new(
            "WEB_REMIX", "1.20260818.08.00", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30");

        public static readonly ClientProfile Ios = new(
            "IOS", "19.29.1", "AIzaSyB-63vPrdThhKuerbB2N_l7Kwwcxj6yUAc",
            OsVersion: "17.5.1.21F90", Platform: "MOBILE");
    }

     
     

    private sealed class PlayerRequestDto
    {
        [JsonPropertyName("context")] public ClientContextDto Context { get; set; } = new();
        [JsonPropertyName("videoId")] public string VideoId { get; set; } = "";
        [JsonPropertyName("playbackContext")] public PlaybackContextDto PlaybackContext { get; set; } = new();
    }

    private sealed class ClientContextDto
    {
        [JsonPropertyName("client")] public ClientDto Client { get; set; } = new();
        [JsonPropertyName("user")] public UserDto User { get; set; } = new();
        [JsonPropertyName("request")] public RequestDto Request { get; set; } = new();
        [JsonPropertyName("thirdParty")] public ThirdPartyDto? ThirdParty { get; set; }
    }

    private sealed class ClientDto
    {
        [JsonPropertyName("clientName")] public string ClientName { get; set; } = "WEB_REMIX";
        [JsonPropertyName("clientVersion")] public string ClientVersion { get; set; } = "";
        [JsonPropertyName("hl")] public string Hl { get; set; } = "es";
        [JsonPropertyName("gl")] public string Gl { get; set; } = "US";
        [JsonPropertyName("utcOffsetMinutes")] public int UtcOffsetMinutes { get; set; } = 0;
        [JsonPropertyName("visitorData")] public string VisitorData { get; set; } = "";
        [JsonPropertyName("osVersion")] public string? OsVersion { get; set; }
        [JsonPropertyName("platform")] public string? Platform { get; set; }
    }

    private sealed class UserDto
    {
        [JsonPropertyName("lockedSafetyMode")] public bool LockedSafetyMode { get; set; } = false;
    }

    private sealed class RequestDto
    {
        [JsonPropertyName("useSsl")] public bool UseSsl { get; set; } = true;
        [JsonPropertyName("internalExperimentFlags")] public List<object> InternalExperimentFlags { get; set; } = new();
        [JsonPropertyName("consistencyTokenJars")] public List<object> ConsistencyTokenJars { get; set; } = new();
    }

    private sealed class ThirdPartyDto
    {
        [JsonPropertyName("embedUrl")] public string EmbedUrl { get; set; } = "";
    }

    private sealed class PlaybackContextDto
    {
        [JsonPropertyName("contentPlaybackContext")] public ContentPlaybackContextDto ContentPlaybackContext { get; set; } = new();
    }

    private sealed class ContentPlaybackContextDto
    {
        [JsonPropertyName("html5Preference")] public string Html5Preference { get; set; } = "HTML5_PREF_WANTS";
    }

     

    private sealed class PipedResponseDto
    {
        [JsonPropertyName("audioStreams")] public List<PipedAudioStreamDto>? AudioStreams { get; set; }
    }

    private sealed class PipedAudioStreamDto
    {
        [JsonPropertyName("url")] public string Url { get; set; } = "";
        [JsonPropertyName("bitrate")] public long Bitrate { get; set; }
        [JsonPropertyName("mimeType")] public string MimeType { get; set; } = "";
    }
}
