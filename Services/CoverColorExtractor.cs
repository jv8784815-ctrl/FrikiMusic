using System.IO;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace FrikiMusic.Services;

 
 
 
 
 
public static class CoverColorExtractor
{
    private const int SampleSize = 48;  
    private const int HueBucketDegrees = 10;

    public static string? TryExtractAccentHex(byte[] imageBytes)
    {
        try
        {
            var bitmap = new BitmapImage();
            using (var stream = new MemoryStream(imageBytes))
            {
                bitmap.BeginInit();
                bitmap.CacheOption = BitmapCacheOption.OnLoad;
                bitmap.DecodePixelWidth = SampleSize;
                bitmap.StreamSource = stream;
                bitmap.EndInit();
            }
            bitmap.Freeze();

            var converted = new FormatConvertedBitmap(bitmap, PixelFormats.Bgra32, null, 0);
            int width = converted.PixelWidth;
            int height = converted.PixelHeight;
            if (width == 0 || height == 0)
                return null;

            var stride = width * 4;
            var pixels = new byte[height * stride];
            converted.CopyPixels(pixels, stride, 0);

             
             
             
             
             
            var bucketCount = new Dictionary<int, int>();
            var bucketBest = new Dictionary<int, (double Score, byte R, byte G, byte B)>();

            for (int i = 0; i < pixels.Length; i += 4)
            {
                byte b = pixels[i];
                byte g = pixels[i + 1];
                byte r = pixels[i + 2];
                byte a = pixels[i + 3];
                if (a < 200)
                    continue;

                var (h, s, l) = ToHsl(r, g, b);

                 
                 
                if (l < 0.08 || l > 0.92 || s < 0.15)
                    continue;

                int bucket = (int)(h / HueBucketDegrees);
                bucketCount[bucket] = bucketCount.GetValueOrDefault(bucket) + 1;

                var vibrancy = s * (1 - Math.Abs(l - 0.5) * 2);  
                if (!bucketBest.TryGetValue(bucket, out var current) || vibrancy > current.Score)
                    bucketBest[bucket] = (vibrancy, r, g, b);
            }

            if (bucketBest.Count == 0)
                return null;

            var winner = bucketBest
                .OrderByDescending(kv => kv.Value.Score * bucketCount[kv.Key])
                .First();

            return $"#{winner.Value.R:X2}{winner.Value.G:X2}{winner.Value.B:X2}";
        }
        catch
        {
             
            return null;
        }
    }

    private static (double H, double S, double L) ToHsl(byte rb, byte gb, byte bb)
    {
        double r = rb / 255.0, g = gb / 255.0, b = bb / 255.0;
        double max = Math.Max(r, Math.Max(g, b));
        double min = Math.Min(r, Math.Min(g, b));
        double l = (max + min) / 2.0;

        if (max == min)
            return (0, 0, l);

        double d = max - min;
        double s = l > 0.5 ? d / (2.0 - max - min) : d / (max + min);

        double h;
        if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
        else if (max == g) h = (b - r) / d + 2;
        else h = (r - g) / d + 4;
        h *= 60;

        return (h, s, l);
    }
}
