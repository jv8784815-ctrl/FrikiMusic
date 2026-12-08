namespace FrikiMusic.Models;

public class Artist
{
    public string Id { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public string ImageUrl { get; set; } = string.Empty;
    public long Followers { get; set; }

    public string FollowersText => Followers switch
    {
        >= 1_000_000 => $"{Followers / 1_000_000.0:0.#}M fans",
        >= 1_000 => $"{Followers / 1_000.0:0.#}K fans",
        _ => $"{Followers} fans"
    };
}
