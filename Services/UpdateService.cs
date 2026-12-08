using System.IO;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json.Serialization;

namespace FrikiMusic.Services;

public class UpdateManifest
{
    [JsonPropertyName("version")]
    public string Version { get; set; } = "";

    [JsonPropertyName("message")]
    public string Message { get; set; } = "";

     
     
     
     
     
    [JsonPropertyName("installerUrl")]
    public string? InstallerUrl { get; set; }
}

 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
public class UpdateService
{
     
    private const string GitHubOwner = "jv8784815-ctrl";
    private const string GitHubRepo = "repositpory-for-apk-3wfqewfd32134";
    private const string GitHubBranch = "main";
    private const string ManifestPath = "update.json";
     

    public const string UpdateChannelUrl = "https://www.whatsapp.com/channel/0029VbBKwI71XquRMXqfBD1R";

    private static string ManifestRawUrl =>
        $"https://raw.githubusercontent.com/{GitHubOwner}/{GitHubRepo}/{GitHubBranch}/{ManifestPath}";

    private static string ManifestApiUrl =>
        $"https://api.github.com/repos/{GitHubOwner}/{GitHubRepo}/contents/{ManifestPath}";

    private static readonly string DevKeyPath = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "FrikiMusic", "devkey.txt");

    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromMinutes(30) };

     
    public static bool IsDeveloperMachine => File.Exists(DevKeyPath) && new FileInfo(DevKeyPath).Length > 0;

    private static string? ReadDevToken()
    {
        try
        {
            var token = File.ReadAllText(DevKeyPath).Trim();
            return string.IsNullOrWhiteSpace(token) ? null : token;
        }
        catch
        {
            return null;
        }
    }

     
     
     
     
     
    public async Task<UpdateManifest?> CheckForUpdateAsync(string currentVersion)
    {
        if (GitHubOwner == "TU_USUARIO_DE_GITHUB")
            return null;  

        try
        {
            _http.DefaultRequestHeaders.CacheControl = new CacheControlHeaderValue { NoCache = true };
            var manifest = await _http.GetFromJsonAsync<UpdateManifest>(ManifestRawUrl);

            if (manifest is null || string.IsNullOrWhiteSpace(manifest.Version))
                return null;

            return IsNewer(manifest.Version, currentVersion) ? manifest : null;
        }
        catch
        {
            return null;  
        }
    }

     
     
     
     
     
     
     
     
     
    public async Task<(bool Ok, string? Error)> PublishUpdateAsync(
        string version, string message, string? installerExePath, IProgress<double>? uploadProgress = null)
    {
        var token = ReadDevToken();
        if (token is null)
            return (false, "No se encontró el token de desarrollador (devkey.txt).");

        string? installerUrl = null;

        if (installerExePath is not null)
        {
            if (!File.Exists(installerExePath))
                return (false, "El instalador que soltaste ya no está en esa ruta.");

            try
            {
                installerUrl = await UploadInstallerAssetAsync(token, version, installerExePath, uploadProgress);
            }
            catch (Exception ex)
            {
                return (false, $"Falló la subida del instalador: {ex.Message}");
            }
        }

        var ok = await WriteManifestAsync(token, version, message, installerUrl);
        return ok ? (true, null) : (false, "No se pudo actualizar el manifest en GitHub.");
    }

     
     
     
     
     
     
    private async Task<string> UploadInstallerAssetAsync(
        string token, string version, string exePath, IProgress<double>? progress)
    {
        var tag = $"v{version}";
        var fileName = Path.GetFileName(exePath);

        var release = await GetOrCreateReleaseAsync(token, tag, version);

        var existingAsset = release.Assets.FirstOrDefault(a => a.Name == fileName);
        if (existingAsset is not null)
            await DeleteAssetAsync(token, existingAsset.Id);

         
        var uploadUrl = release.UploadUrl.Split('{')[0] + $"?name={Uri.EscapeDataString(fileName)}";

        using var fileStream = File.OpenRead(exePath);
        using var content = new ProgressableFileContent(fileStream, progress);
        content.Headers.ContentType = new MediaTypeHeaderValue("application/octet-stream");

        using var request = new HttpRequestMessage(HttpMethod.Post, uploadUrl) { Content = content };
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        request.Headers.UserAgent.ParseAdd("FrikiMusic");

        var response = await _http.SendAsync(request);
        response.EnsureSuccessStatusCode();

        var asset = await response.Content.ReadFromJsonAsync<GitHubAsset>();
        if (asset is null || string.IsNullOrWhiteSpace(asset.BrowserDownloadUrl))
            throw new InvalidOperationException("GitHub no devolvió el link de descarga del instalador.");

        return asset.BrowserDownloadUrl;
    }

    private async Task<GitHubRelease> GetOrCreateReleaseAsync(string token, string tag, string version)
    {
        using (var getRequest = new HttpRequestMessage(HttpMethod.Get,
            $"https://api.github.com/repos/{GitHubOwner}/{GitHubRepo}/releases/tags/{tag}"))
        {
            getRequest.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
            getRequest.Headers.UserAgent.ParseAdd("FrikiMusic");

            var getResponse = await _http.SendAsync(getRequest);
            if (getResponse.IsSuccessStatusCode)
            {
                var existing = await getResponse.Content.ReadFromJsonAsync<GitHubRelease>();
                if (existing is not null)
                    return existing;
            }
        }

        using var createRequest = new HttpRequestMessage(HttpMethod.Post,
            $"https://api.github.com/repos/{GitHubOwner}/{GitHubRepo}/releases");
        createRequest.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        createRequest.Headers.UserAgent.ParseAdd("FrikiMusic");
        createRequest.Content = JsonContent.Create(new
        {
            tag_name = tag,
            name = $"FrikiMusic {version}",
            draft = false,
            prerelease = false
        });

        var createResponse = await _http.SendAsync(createRequest);
        createResponse.EnsureSuccessStatusCode();

        return await createResponse.Content.ReadFromJsonAsync<GitHubRelease>()
            ?? throw new InvalidOperationException("GitHub no devolvió el release creado.");
    }

    private async Task DeleteAssetAsync(string token, long assetId)
    {
        using var request = new HttpRequestMessage(HttpMethod.Delete,
            $"https://api.github.com/repos/{GitHubOwner}/{GitHubRepo}/releases/assets/{assetId}");
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        request.Headers.UserAgent.ParseAdd("FrikiMusic");
        await _http.SendAsync(request);
    }

    private async Task<bool> WriteManifestAsync(string token, string version, string message, string? installerUrl)
    {
        using var request = new HttpRequestMessage(HttpMethod.Get, ManifestApiUrl);
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        request.Headers.UserAgent.ParseAdd("FrikiMusic");

        string? sha = null;
        try
        {
            var getResponse = await _http.SendAsync(request);
            if (getResponse.IsSuccessStatusCode)
            {
                var current = await getResponse.Content.ReadFromJsonAsync<GitHubContentResponse>();
                sha = current?.Sha;
            }
        }
        catch
        {
             
        }

        var manifestJson = System.Text.Json.JsonSerializer.Serialize(
            new UpdateManifest { Version = version, Message = message, InstallerUrl = installerUrl });
        var contentBase64 = Convert.ToBase64String(Encoding.UTF8.GetBytes(manifestJson));

        using var putRequest = new HttpRequestMessage(HttpMethod.Put, ManifestApiUrl);
        putRequest.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
        putRequest.Headers.UserAgent.ParseAdd("FrikiMusic");
        putRequest.Content = JsonContent.Create(new
        {
            message = $"Publicar actualización {version}",
            content = contentBase64,
            branch = GitHubBranch,
            sha
        });

        try
        {
            var putResponse = await _http.SendAsync(putRequest);
            return putResponse.IsSuccessStatusCode;
        }
        catch
        {
            return false;
        }
    }

    private static bool IsNewer(string remote, string current)
    {
        if (Version.TryParse(remote, out var remoteVersion) && Version.TryParse(current, out var currentVersion))
            return remoteVersion > currentVersion;

        return remote != current;  
    }

    private class GitHubContentResponse
    {
        [JsonPropertyName("sha")]
        public string? Sha { get; set; }
    }

    private class GitHubRelease
    {
        [JsonPropertyName("id")]
        public long Id { get; set; }

        [JsonPropertyName("upload_url")]
        public string UploadUrl { get; set; } = "";

        [JsonPropertyName("assets")]
        public List<GitHubAsset> Assets { get; set; } = new();
    }

    private class GitHubAsset
    {
        [JsonPropertyName("id")]
        public long Id { get; set; }

        [JsonPropertyName("name")]
        public string Name { get; set; } = "";

        [JsonPropertyName("browser_download_url")]
        public string BrowserDownloadUrl { get; set; } = "";
    }

     
     
     
     
     
     
    private class ProgressableFileContent : HttpContent
    {
        private const int BufferSize = 81920;
        private readonly Stream _stream;
        private readonly IProgress<double>? _progress;

        public ProgressableFileContent(Stream stream, IProgress<double>? progress)
        {
            _stream = stream;
            _progress = progress;
            Headers.ContentLength = stream.Length;
        }

        protected override async Task SerializeToStreamAsync(Stream stream, TransportContext? context)
        {
            var buffer = new byte[BufferSize];
            long totalRead = 0;
            var total = _stream.Length;
            int read;

            while ((read = await _stream.ReadAsync(buffer)) > 0)
            {
                await stream.WriteAsync(buffer.AsMemory(0, read));
                totalRead += read;
                _progress?.Report(total == 0 ? 1.0 : (double)totalRead / total);
            }
        }

        protected override bool TryComputeLength(out long length)
        {
            length = _stream.Length;
            return true;
        }
    }
}