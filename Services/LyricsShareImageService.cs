using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using FrikiMusic.Models;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
public static class LyricsShareImageService
{
    private const int Size = 1080;

     
     
     
     
     
    private const int LinesBefore = 1;
    private const int LinesAfter = 2;

    public static BitmapSource Build(Song song, IReadOnlyList<LyricLine> lines, int activeIndex, Color accentColor, ImageSource? coverImage)
    {
        var root = new Grid { Width = Size, Height = Size };

         
         
         
        var dark = Darken(accentColor, 0.72);
        root.Background = new LinearGradientBrush
        {
            StartPoint = new Point(0, 0),
            EndPoint = new Point(1, 1),
            GradientStops =
            {
                new GradientStop(accentColor, 0.0),
                new GradientStop(dark, 1.0),
            }
        };

        var content = new Grid { Margin = new Thickness(72) };
        content.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        content.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        content.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        root.Children.Add(content);

         
        if (coverImage is not null)
        {
            var coverBorder = new Border
            {
                Width = 96,
                Height = 96,
                CornerRadius = new CornerRadius(8),
                ClipToBounds = true,
                HorizontalAlignment = HorizontalAlignment.Left,
                Margin = new Thickness(0, 0, 0, 48),
                Child = new Image { Source = coverImage, Stretch = Stretch.UniformToFill }
            };
            Grid.SetRow(coverBorder, 0);
            content.Children.Add(coverBorder);
        }

         
        var lyricsPanel = new StackPanel { VerticalAlignment = VerticalAlignment.Center };
        Grid.SetRow(lyricsPanel, 1);
        content.Children.Add(lyricsPanel);

        var from = Math.Max(0, activeIndex - LinesBefore);
        var to = Math.Min(lines.Count - 1, activeIndex + LinesAfter);

        for (var i = from; i <= to; i++)
        {
            var isActive = i == activeIndex;
            var text = new TextBlock
            {
                Text = lines[i].Text,
                FontFamily = new FontFamily("Bahnschrift SemiBold"),
                FontSize = 52,
                LineHeight = 62,
                Foreground = new SolidColorBrush(Color.FromArgb((byte)(isActive ? 255 : 150), 255, 255, 255)),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 0, 14),
            };
            lyricsPanel.Children.Add(text);
        }

         
        var footer = new Grid();
        footer.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        footer.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        Grid.SetRow(footer, 2);
        content.Children.Add(footer);

        var songInfo = new StackPanel();
        Grid.SetColumn(songInfo, 0);
        songInfo.Children.Add(new TextBlock
        {
            Text = song.Title.ToUpperInvariant(),
            FontFamily = new FontFamily("Bahnschrift SemiBold"),
            FontSize = 30,
            Foreground = Brushes.White,
        });
        songInfo.Children.Add(new TextBlock
        {
            Text = song.ArtistName,
            FontFamily = new FontFamily("Segoe UI"),
            FontSize = 22,
            Margin = new Thickness(0, 4, 0, 0),
            Foreground = new SolidColorBrush(Color.FromArgb(190, 255, 255, 255)),
        });
        footer.Children.Add(songInfo);

        var brand = new TextBlock
        {
            Text = "FRIKIMUSIC",
            FontFamily = new FontFamily("Bahnschrift SemiBold"),
            FontSize = 20,
            VerticalAlignment = VerticalAlignment.Bottom,
            Foreground = new SolidColorBrush(Color.FromArgb(160, 255, 255, 255)),
        };
        Grid.SetColumn(brand, 1);
        footer.Children.Add(brand);

         
         
        var size = new Size(Size, Size);
        root.Measure(size);
        root.Arrange(new Rect(size));
        root.UpdateLayout();

        var bitmap = new RenderTargetBitmap(Size, Size, 96, 96, PixelFormats.Pbgra32);
        bitmap.Render(root);
        bitmap.Freeze();
        return bitmap;
    }

     
    public static string SaveToDisk(BitmapSource bitmap, string songTitle)
    {
        var folder = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.MyPictures), "FrikiMusic", "Letras");
        Directory.CreateDirectory(folder);

        var safeName = string.Join("_", songTitle.Split(Path.GetInvalidFileNameChars()));
        var fileName = $"{safeName}_{DateTime.Now:yyyyMMdd_HHmmss}.png";
        var fullPath = Path.Combine(folder, fileName);

        var encoder = new PngBitmapEncoder();
        encoder.Frames.Add(BitmapFrame.Create(bitmap));
        using var stream = new FileStream(fullPath, FileMode.Create);
        encoder.Save(stream);

        return fullPath;
    }

    private static Color Darken(Color color, double amount)
    {
         
        byte Scale(byte channel) => (byte)(channel * (1 - amount));
        return Color.FromRgb(Scale(color.R), Scale(color.G), Scale(color.B));
    }
}
