using System.Net.Http;
using System.Net.Http.Json;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
public class InstallTrackingService
{
     
     
    private const string CounterKey = "josexo-frikimusic-installs";
    private const string HitUrl = $"https://countapi.mileshilliard.com/api/v1/hit/{CounterKey}";
    private const string GetUrl = $"https://countapi.mileshilliard.com/api/v1/get/{CounterKey}";

    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromSeconds(8) };

    private class CounterResponse
    {
        public long Value { get; set; }
    }

     
    public async Task<long?> ReportInstallAsync()
    {
        try
        {
            var result = await _http.GetFromJsonAsync<CounterResponse>(HitUrl);
            return result?.Value;
        }
        catch
        {
             
             
            return null;
        }
    }

     
    public async Task<long?> GetInstallCountAsync()
    {
        try
        {
            var result = await _http.GetFromJsonAsync<CounterResponse>(GetUrl);
            return result?.Value;
        }
        catch
        {
            return null;
        }
    }
}