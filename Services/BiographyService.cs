using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json.Serialization;

namespace FrikiMusic.Services;

 
 
 
 
 
public class BiographyService
{
    private readonly HttpClient _http = new();

    public BiographyService()
    {
         
         
        _http.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("FrikiMusic", "1.0"));
        _http.DefaultRequestHeaders.UserAgent.Add(new ProductInfoHeaderValue("(https://github.com/jv8784815-ctrl; personal use desktop app)"));
    }

    public async Task<string?> GetArtistBioAsync(string artistName)
    {
        return await TryFetch("es", artistName) ?? await TryFetch("en", artistName);
    }

    private async Task<string?> TryFetch(string lang, string artistName)
    {
        try
        {
            var url = $"https://{lang}.wikipedia.org/api/rest_v1/page/summary/{Uri.EscapeDataString(artistName)}";
            using var response = await _http.GetAsync(url);

            if (!response.IsSuccessStatusCode)
                return null;

            var data = await response.Content.ReadFromJsonAsync<WikiSummary>();

             
            if (data is null || data.Type == "disambiguation" || string.IsNullOrWhiteSpace(data.Extract))
                return null;

            return data.Extract;
        }
        catch
        {
            return null;
        }
    }

    private class WikiSummary
    {
        [JsonPropertyName("extract")]
        public string? Extract { get; set; }

        [JsonPropertyName("type")]
        public string? Type { get; set; }
    }
}
