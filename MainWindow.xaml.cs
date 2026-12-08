using System.IO;
using System.Diagnostics;
using System.Net.Http;
using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Controls.Primitives;
using System.Windows.Data;
using System.Windows.Documents;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Media.Effects;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using FrikiMusic.Models;
using FrikiMusic.Services;

namespace FrikiMusic;

public partial class MainWindow : Window
{
    private readonly DeezerService _deezer = new();
    private readonly LocalLibraryService _localLibrary = new();
    private readonly InstallTrackingService _installTracking = new();
    private readonly BiographyService _biography = new();
    private readonly YoutubeSearchService _youtube = new();
    private readonly SuperflacService _superflac = new();
    private readonly LyricsService _lyrics;
    private readonly SettingsService _settings = new();
    private readonly UpdateService _updates = new();
    private readonly RecentsService _recentsSvc = new();

     
    public const string AppVersion = "1.5.0.2";
    private readonly PlaylistService _playlists = new();
    private readonly PlayerService _player = new();
    private readonly Random _rng = new();
    private readonly HttpClient _coverHttp = new();

     
     
    private readonly HttpClient _updateHttp = new() { Timeout = TimeSpan.FromMinutes(30) };

     
     
     
    private string? _pendingInstallerUrl;


    private AppSettings _appSettings = new();
    private readonly ScrollViewerOffsetMediator _lyricsScrollMediator = new();
    private bool _isReady;
    private bool _bioExpanded;
    private string _currentArtistBio = string.Empty;
    private const int BioPreviewLength = 220;

    private enum View { Search, Artist, Album, Playlists, PlaylistDetail }
    private View _view = View.Search;
    private Playlist? _currentPlaylist;

    private Artist? _currentArtist;
    private Album? _currentAlbum;
    private Song? _currentSong;
    private ImageSource? _currentCoverImage;

     
    private RecentsData _recentsData = new();

    private Artist? _lastTopArtist;
    private List<Song> _lastSearchSongs = new();

    private List<Song> _currentTopTracks = new();
    private List<Song> _currentAlbumTracks = new();

     
    private List<Song> _queue = new();
    private int _queueIndex = -1;
    private bool _shuffle;
    private bool _repeatOne;

     
    private LyricsResult? _currentLyricsResult;
    private int _lastLyricIndex = -1;

     
     
     
     
    private List<Run>? _activeWordRuns;
    private List<LyricWord>? _activeWordTimes;
    private int _lastHighlightedWordIndex = -1;
    private bool _suppressLyricsSelection;
    private bool _isEditingLyrics;

     
    private bool _isFullScreen;
    private WindowState _previousWindowState;
    private WindowStyle _previousWindowStyle;
    private ResizeMode _previousResizeMode;

    private bool _isDraggingSlider;
    private CancellationTokenSource? _playCts;

     
     
    private bool _hasAppliedStartTrim;
    private bool _hasAppliedEndTrim;

     
     
     
     
     
     
    private bool _isCrossfading;

    private const string PlayGeometry = "M 0,0 L 0,12 L 10,6 Z";
    private const string PauseGeometry = "M 0,0 H 3 V 12 H 0 Z M 7,0 H 10 V 12 H 7 Z";

     
     
     
    private const int PrefetchAheadCount = 15;

    public MainWindow()
    {
        InitializeComponent();

        _lyrics = new LyricsService(_youtube);
         
         
         
        _player.PositionChanged += OnPositionChanged;
        _player.PlaybackStarted += () => Dispatcher.BeginInvoke(() =>
        {
            SetPlayIcon(isPlaying: true);
            TryApplyStartTrim();
        });
        _player.PlaybackPaused += () => Dispatcher.BeginInvoke(() => SetPlayIcon(isPlaying: false));
        _player.PlaybackEnded += () => Dispatcher.BeginInvoke(() =>
        {
            if (_repeatOne && _currentSong is not null)
            {
                 
                 
                 
                 
                 
                 
                 
                 
                 
                 
                 
                 
                 
                _ = PlaySongAsync(_currentSong);
                return;
            }

            SetPlayIcon(isPlaying: false);
            _ = PlayNextInQueueAsync();
        });

        _player.SetVolume((int)VolumeSlider.Value);
        Closed += (_, _) =>
        {
            _player.Dispose();
            _coverHttp.Dispose();
            _updateHttp.Dispose();
        };

        _appSettings = _settings.Load();
        _recentsData = _recentsSvc.Load();
        ApplyAccentColor(_appSettings.AccentColorHex, persist: false);
        UpdateDynamicColorToggleLabel();

        VersionText.Text = $"Versión: {AppVersion}";

        _lyricsScrollMediator.ScrollViewer = LyricsScrollViewer;
        ApplyLyricsTextAlignment(_appSettings.LyricsTextPosition);
        SetLyricsPositionButtonsState(_appSettings.LyricsTextPosition);
        SelectAnimationComboItem(_appSettings.LyricsAnimationStyle);
        LyricsFontSizeSlider.Value = _appSettings.LyricsFontSize;
        LyricsLineSpacingSlider.Value = _appSettings.LyricsLineSpacing;
        ApplyPlayerSliderStyle(_appSettings.PlayerSliderStyle);
        SetPlayerSliderStyleButtonsState(_appSettings.PlayerSliderStyle);
        ApplyPureBlack(_appSettings.PureBlackEnabled);
        ApplyTrimSilenceText(_appSettings.TrimSilenceEnabled);
        ApplyLosslessText(_appSettings.LosslessDownloadsEnabled);
        TrimStartSlider.Value = _appSettings.TrimStartSeconds;
        TrimEndSlider.Value = _appSettings.TrimEndSeconds;
        CrossfadeSlider.Value = _appSettings.CrossfadeSeconds;
        BuildLyricsProviderPicker();
        ApplyWordByWordText(_appSettings.WordByWordLyricsEnabled);
        _lyrics.SetDiagnosticLogger(msg => Dispatcher.BeginInvoke(() => ShowToast(msg)));
        ApplyHidePlayerThumbnail(_appSettings.HidePlayerThumbnail);
        ApplyPlayerBackgroundStyle(_appSettings.PlayerBackgroundStyle);
        _isReady = true;

        UpdateCoverArtSize();

        DeveloperSectionPanel.Visibility = UpdateService.IsDeveloperMachine ? Visibility.Visible : Visibility.Collapsed;
        _ = CheckForUpdatesAsync();

        if (!_appSettings.InstallCounted)
        {
            _appSettings.InstallCounted = true;
            _settings.Save(_appSettings);
            _ = _installTracking.ReportInstallAsync();
        }

        if (UpdateService.IsDeveloperMachine)
            _ = RefreshInstallCountAsync();

        ShowIdleHome();
    }

     
     
     
     
     
     
     

    private async Task CheckForUpdatesAsync()
    {
        var manifest = await _updates.CheckForUpdateAsync(AppVersion);
        if (manifest is null)
            return;

        var message = string.IsNullOrWhiteSpace(manifest.Message)
            ? "Salió una versión nueva de FrikiMusic."
            : manifest.Message;

        SetBoldedText(UpdateMessageText, message);

        _pendingInstallerUrl = manifest.InstallerUrl;
        var hasInstaller = !string.IsNullOrWhiteSpace(_pendingInstallerUrl);

         
         
        UpdateChannelButton.Visibility = hasInstaller ? Visibility.Collapsed : Visibility.Visible;
        InstallUpdateButton.Visibility = hasInstaller ? Visibility.Visible : Visibility.Collapsed;
        LaterButtonText.Text = hasInstaller ? "MÁS LUEGO" : "DESPUÉS";

        UpdateOverlay.Visibility = Visibility.Visible;
    }

     
     
     
     
     
     
    private static void SetBoldedText(TextBlock target, string text)
    {
        target.Inlines.Clear();
        var parts = text.Split('*');

        for (var i = 0; i < parts.Length; i++)
        {
            if (parts[i].Length == 0)
                continue;

             
             
            target.Inlines.Add(i % 2 == 1 ? new Bold(new Run(parts[i])) : new Run(parts[i]));
        }
    }

    private void DismissUpdate_Click(object sender, RoutedEventArgs e)
    {
        UpdateOverlay.Visibility = Visibility.Collapsed;
    }

    private void OpenUpdateChannel_Click(object sender, RoutedEventArgs e)
    {
        try
        {
            Process.Start(new ProcessStartInfo(UpdateService.UpdateChannelUrl) { UseShellExecute = true });
        }
        catch
        {
             
        }

        DismissUpdate_Click(sender, e);
    }

     
     
     
     
     
     
    private async void InstallUpdate_Click(object sender, RoutedEventArgs e)
    {
        var installerUrl = _pendingInstallerUrl;
        if (string.IsNullOrWhiteSpace(installerUrl))
            return;

        InstallUpdateButton.IsEnabled = false;
        ShowToast("Descargando actualización... puede tardar unos minutos.", holdOpen: true);

        try
        {
            var tempPath = Path.Combine(Path.GetTempPath(), $"FrikiMusic_Update_{Guid.NewGuid():N}.exe");

            await using (var responseStream = await _updateHttp.GetStreamAsync(installerUrl))
            await using (var fileStream = File.Create(tempPath))
            {
                await responseStream.CopyToAsync(fileStream);
            }

            ShowToast("Abriendo instalador...");
            Process.Start(new ProcessStartInfo(tempPath) { UseShellExecute = true });
            Application.Current.Shutdown();
        }
        catch
        {
            InstallUpdateButton.IsEnabled = true;
            ShowToast("No se pudo descargar el instalador. Probá de nuevo o desde el canal de WhatsApp.");
        }
    }

    private async Task RefreshInstallCountAsync()
    {
        InstallCountText.Text = "Instalaciones: consultando...";
        var count = await _installTracking.GetInstallCountAsync();
        InstallCountText.Text = count is null
            ? "Instalaciones: no se pudo consultar"
            : $"Instalaciones: {count}";
    }

    private async void RefreshInstallCountButton_Click(object sender, RoutedEventArgs e) =>
        await RefreshInstallCountAsync();

    private async void PublishUpdateButton_Click(object sender, RoutedEventArgs e)
    {
        var result = PublishUpdateWindow.Ask(this);
        if (result is null)
            return;

        var (message, installerPath) = result.Value;

        var progress = new Progress<double>(p => ShowToast($"Subiendo instalador... {p:P0}", holdOpen: true));
        ShowToast(installerPath is null
            ? "Publicando actualización..."
            : "Subiendo instalador... puede tardar varios minutos con un archivo grande.", holdOpen: true);

        var (ok, error) = await _updates.PublishUpdateAsync(AppVersion, message, installerPath, progress);

        ShowToast(ok
            ? $"Listo: se avisará la versión {AppVersion} a todos."
            : $"No se pudo publicar. {error}");
    }

     

    private void MinimizeButton_Click(object sender, RoutedEventArgs e)
    {
        WindowState = WindowState.Minimized;
    }

    private void MaximizeRestoreButton_Click(object sender, RoutedEventArgs e)
    {
        WindowState = WindowState == WindowState.Maximized ? WindowState.Normal : WindowState.Maximized;
    }

    private void CloseButton_Click(object sender, RoutedEventArgs e)
    {
        Close();
    }

    private void MainWindow_StateChanged(object sender, EventArgs e)
    {
        MaximizeRestoreIcon.Data = WindowState == WindowState.Maximized
            ? Geometry.Parse("M 2,0 H 10 V 8 M 0,2 H 8 V 10 H 0 Z")
            : Geometry.Parse("M 0,0 H 10 V 10 H 0 Z");
    }

     

    private void MainWindow_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.F11)
        {
            ToggleFullScreen();
            e.Handled = true;
            return;
        }

        if (e.Key == Key.Escape && _isFullScreen)
        {
            ToggleFullScreen();
            return;
        }

         
         
        if (e.Key == Key.Escape)
        {
            BackButton_Click(sender, e);
            return;
        }

         
         
         
        if ((e.Key == Key.Back || e.Key == Key.Delete) && Keyboard.FocusedElement is not TextBox)
        {
            BackButton_Click(sender, e);
        }
    }

     
     
     
     
     
    private void MainWindow_MouseDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ChangedButton == MouseButton.XButton1)
        {
            BackButton_Click(sender, e);
            e.Handled = true;
        }
    }

    private void ToggleFullScreen()
    {
        if (!_isFullScreen)
        {
            _previousWindowState = WindowState;
            _previousWindowStyle = WindowStyle;
            _previousResizeMode = ResizeMode;

            WindowStyle = WindowStyle.None;
            ResizeMode = ResizeMode.NoResize;
            WindowState = WindowState.Maximized;
            _isFullScreen = true;

            HideControlsToggleButton.Visibility = Visibility.Visible;
        }
        else
        {
            WindowStyle = _previousWindowStyle;
            ResizeMode = _previousResizeMode;
            WindowState = _previousWindowState;
            _isFullScreen = false;

             
             
             
            HideControlsToggleButton.Visibility = Visibility.Collapsed;
            ApplyHideOverlayControls(false);
        }
    }

     
     
     
     
     
    private bool _overlayControlsHidden;

    private void ApplyHideOverlayControls(bool hidden)
    {
        _overlayControlsHidden = hidden;
        HighlightChoiceButton(HideControlsToggleButton, hidden);
        HideControlsToggleText.Text = hidden ? "MOSTRAR CONTROLES" : "OCULTAR CONTROLES";

         
         
         
         
        OverlayTopBar.Visibility = hidden ? Visibility.Collapsed : Visibility.Visible;
        OverlayProgressPanel.Visibility = hidden ? Visibility.Collapsed : Visibility.Visible;
        OverlayControlsPanel.Visibility = hidden ? Visibility.Collapsed : Visibility.Visible;
    }

    private void HideControlsToggleButton_Click(object sender, RoutedEventArgs e)
    {
        ApplyHideOverlayControls(!_overlayControlsHidden);
    }

     
     
     
     
     
     
     
     
    private void NowPlayingOverlay_PreviewMouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (_overlayControlsHidden)
            ApplyHideOverlayControls(false);
    }

     

    private void OpenSettings_Click(object sender, RoutedEventArgs e)
    {
        SettingsOverlay.Visibility = Visibility.Visible;
    }

    private void CloseSettings_Click(object sender, RoutedEventArgs e)
    {
        SettingsOverlay.Visibility = Visibility.Collapsed;
    }

    private void AccentSwatch_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not Button { Tag: string hex })
            return;

         
         
        _appSettings.DynamicColorEnabled = false;
        UpdateDynamicColorToggleLabel();
        ApplyAccentColor(hex, persist: true);
    }

    private void DynamicColorToggle_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.DynamicColorEnabled = !_appSettings.DynamicColorEnabled;
        UpdateDynamicColorToggleLabel();
        _settings.Save(_appSettings);

        if (_appSettings.DynamicColorEnabled && _currentSong is not null)
            _ = ApplyCoverArtAsync(_currentSong, _playCts?.Token ?? CancellationToken.None);
    }

    private void UpdateDynamicColorToggleLabel()
    {
        DynamicColorToggleText.Text = _appSettings.DynamicColorEnabled
            ? "COLOR DINÁMICO: ACTIVADO"
            : "COLOR DINÁMICO: DESACTIVADO";
    }

    private void LyricsFontSizeSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        ApplyLyricsFontSize(e.NewValue);

         
         
         
        if (!_isReady || Math.Abs(_appSettings.LyricsFontSize - e.NewValue) < 0.01)
            return;

        _appSettings.LyricsFontSize = e.NewValue;
        _settings.Save(_appSettings);

         
        if (_lastLyricIndex >= 0)
            CenterActiveLyricLine(animate: false);
    }

    private void ApplyLyricsFontSize(double size)
    {
        Application.Current.Resources["LyricsBaseFontSize"] = size;
        Application.Current.Resources["LyricsActiveFontSize"] = size * 1.35;
        LyricsFontSizeValueText.Text = $"{(int)Math.Round(size)} px";
        RecalculateLyricsLineHeights(size, _appSettings.LyricsLineSpacing);
    }

    private void LyricsLineSpacingSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        RecalculateLyricsLineHeights(_appSettings.LyricsFontSize, e.NewValue);
        LyricsLineSpacingValueText.Text = $"{e.NewValue:0.0}x";

        if (!_isReady || Math.Abs(_appSettings.LyricsLineSpacing - e.NewValue) < 0.01)
            return;

        _appSettings.LyricsLineSpacing = e.NewValue;
        _settings.Save(_appSettings);

        if (_lastLyricIndex >= 0)
            CenterActiveLyricLine(animate: false);
    }

    private static void RecalculateLyricsLineHeights(double baseFontSize, double spacing)
    {
        const double lineHeightFactor = 1.25;  
        Application.Current.Resources["LyricsBaseLineHeight"] = baseFontSize * lineHeightFactor * spacing;
        Application.Current.Resources["LyricsActiveLineHeight"] = baseFontSize * 1.35 * lineHeightFactor * spacing;
    }

    private void ApplyLyricsTextAlignment(string position)
    {
        var alignment = position switch
        {
            "Left" => TextAlignment.Left,
            "Right" => TextAlignment.Right,
            _ => TextAlignment.Center
        };
        Application.Current.Resources["LyricsTextAlignmentValue"] = alignment;
    }

    private void LyricsPositionButton_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not Button { Tag: string position })
            return;

        _appSettings.LyricsTextPosition = position;
        _settings.Save(_appSettings);
        ApplyLyricsTextAlignment(position);
        SetLyricsPositionButtonsState(position);

        if (_lastLyricIndex >= 0)
            CenterActiveLyricLine(animate: false);
    }

    private void SetLyricsPositionButtonsState(string position)
    {
        HighlightChoiceButton(LyricsPositionLeftButton, position == "Left");
        HighlightChoiceButton(LyricsPositionCenterButton, position == "Center");
        HighlightChoiceButton(LyricsPositionRightButton, position == "Right");
    }

    private static void HighlightChoiceButton(Button button, bool active)
    {
        if (button.Content is TextBlock text)
            text.Foreground = (Brush)Application.Current.Resources[active ? "TextPrimaryBrush" : "TextSecondaryBrush"];

        button.Opacity = active ? 1.0 : 0.6;
    }

    private void SelectAnimationComboItem(string styleName)
    {
        foreach (var obj in LyricsAnimationCombo.Items)
        {
            if (obj is ComboBoxItem { Tag: string tag } item && tag == styleName)
            {
                LyricsAnimationCombo.SelectedItem = item;
                return;
            }
        }

        LyricsAnimationCombo.SelectedIndex = 1;  
    }

    private void LyricsAnimationCombo_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (LyricsAnimationCombo.SelectedItem is not ComboBoxItem { Tag: string tag })
            return;

        UpdateLyricsAnimationDescription(tag);

        if (!_isReady)
            return;

        _appSettings.LyricsAnimationStyle = tag;
        _settings.Save(_appSettings);
    }

    private void UpdateLyricsAnimationDescription(string style)
    {
        LyricsAnimationDescriptionText.Text = style switch
        {
            "None" => "La línea activa cambia al instante, sin transición.",
            "Fade" => "La línea activa aparece con un fundido suave.",
            "Glow" => "La línea activa se resalta con un brillo que crece.",
            "Slide" => "La línea activa entra deslizándose desde abajo.",
            "Karaoke" => "Barrido de brillo sobre la línea activa. Al basarse en letras LRC (con tiempo por línea, no por palabra), es una aproximación.",
            "AppleMusic" => "La línea activa aparece con un rebote elástico.",
            _ => ""
        };
    }

    private void ApplyPlayerSliderStyle(string styleName)
    {
        var key = styleName switch
        {
            "Thick" => "PlayerSliderThick",
            "Wavy" => "PlayerSliderWavy",
            "Simple" => "PlayerSliderSimple",
            "Circular" => "PlayerSliderCircular",
            _ => "PlayerSliderStandard"
        };

        if (Application.Current.Resources[key] is Style style)
            Application.Current.Resources["PlayerSliderStyle"] = style;
    }

    private void PlayerSliderStyleButton_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not Button { Tag: string styleName })
            return;

        _appSettings.PlayerSliderStyle = styleName;
        _settings.Save(_appSettings);
        ApplyPlayerSliderStyle(styleName);
        SetPlayerSliderStyleButtonsState(styleName);
    }

    private void SetPlayerSliderStyleButtonsState(string styleName)
    {
        HighlightChoiceButton(SliderStyleStandardButton, styleName == "Standard");
        HighlightChoiceButton(SliderStyleThickButton, styleName == "Thick");
        HighlightChoiceButton(SliderStyleWavyButton, styleName == "Wavy");
        HighlightChoiceButton(SliderStyleSimpleButton, styleName == "Simple");
        HighlightChoiceButton(SliderStyleCircularButton, styleName == "Circular");

        SliderStyleDescriptionText.Text = styleName switch
        {
            "Thick" => "Barra más gruesa, con las puntas redondeadas.",
            "Wavy" => "Onda animada que fluye mientras suena la canción.",
            "Simple" => "Línea mínima; el control solo aparece al pasar el mouse.",
            "Circular" => "Thumb circular grande con un anillo alrededor.",
            _ => "Línea fina clásica, con un thumb circular simple."
        };
    }

    private void ApplyPureBlack(bool enabled)
    {
        var color = enabled ? Colors.Black : (Color)Application.Current.Resources["BgDarkColor"];
        Application.Current.Resources["BgDarkBrush"] = new SolidColorBrush(color);
        PureBlackToggleText.Text = enabled ? "NEGRO PURO: ACTIVADO" : "NEGRO PURO: DESACTIVADO";
    }

    private void PureBlackToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.PureBlackEnabled = !_appSettings.PureBlackEnabled;
        _settings.Save(_appSettings);
        ApplyPureBlack(_appSettings.PureBlackEnabled);
    }

    private void ApplyTrimSilenceText(bool enabled)
    {
        TrimSilenceToggleText.Text = enabled ? "RECORTAR SILENCIOS: ACTIVADO" : "RECORTAR SILENCIOS: DESACTIVADO";
    }

    private void TrimSilenceToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.TrimSilenceEnabled = !_appSettings.TrimSilenceEnabled;
        _settings.Save(_appSettings);
        ApplyTrimSilenceText(_appSettings.TrimSilenceEnabled);
    }

    private void ApplyLosslessText(bool enabled)
    {
        LosslessToggleText.Text = enabled ? "DESCARGAS LOSSLESS: ACTIVADAS" : "DESCARGAS LOSSLESS: DESACTIVADAS";
    }

    private void LosslessToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.LosslessDownloadsEnabled = !_appSettings.LosslessDownloadsEnabled;
        _settings.Save(_appSettings);
        ApplyLosslessText(_appSettings.LosslessDownloadsEnabled);
    }

    private void TrimStartSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        TrimStartValueText.Text = $"{(int)e.NewValue} s";

        if (!_isReady)
            return;

        _appSettings.TrimStartSeconds = e.NewValue;
        _settings.Save(_appSettings);
    }

    private void TrimEndSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        TrimEndValueText.Text = $"{(int)e.NewValue} s";

        if (!_isReady)
            return;

        _appSettings.TrimEndSeconds = e.NewValue;
        _settings.Save(_appSettings);
    }

    private void CrossfadeSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        CrossfadeValueText.Text = $"{(int)e.NewValue} s";

        if (!_isReady)
            return;

        _appSettings.CrossfadeSeconds = e.NewValue;
        _settings.Save(_appSettings);
    }

     
     
     
     
     
     
    private void BuildLyricsProviderPicker()
    {
        LyricsProviderPanel.Children.Clear();

        foreach (var provider in _lyrics.Providers)
        {
            var text = new TextBlock
            {
                Text = provider.DisplayName.ToUpperInvariant(),
                FontFamily = (FontFamily)FindResource("DisplayFont"),
                FontSize = 11,
            };

            var button = new Button
            {
                Style = (Style)FindResource("GhostButton"),
                Padding = new Thickness(12, 8, 12, 8),
                Margin = new Thickness(0, 0, 8, 0),
                Content = text,
            };

            button.Click += (_, _) => SelectLyricsProvider(provider.Id);
            HighlightChoiceButton(button, provider.Id == _appSettings.LyricsProviderId);

            LyricsProviderPanel.Children.Add(button);
        }
    }

    private void SelectLyricsProvider(string providerId)
    {
        if (_appSettings.LyricsProviderId == providerId)
            return;

        _appSettings.LyricsProviderId = providerId;
        _settings.Save(_appSettings);
        BuildLyricsProviderPicker();

         
         
         
        if (_currentSong is not null)
            _ = LoadLyricsAsync(_currentSong, _playCts?.Token ?? CancellationToken.None);
    }

    private void ApplyWordByWordText(bool enabled)
    {
        WordByWordToggleText.Text = enabled ? "PALABRA POR PALABRA: ACTIVADO" : "PALABRA POR PALABRA: DESACTIVADO";
        HighlightChoiceButton(WordByWordToggleButton, enabled);
    }

    private void WordByWordToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.WordByWordLyricsEnabled = !_appSettings.WordByWordLyricsEnabled;
        _settings.Save(_appSettings);
        ApplyWordByWordText(_appSettings.WordByWordLyricsEnabled);

         
         
         
        if (_currentSong is not null)
            _ = LoadLyricsAsync(_currentSong, _playCts?.Token ?? CancellationToken.None);
    }

     
     
     
     
     
     
     
    private void ApplyHidePlayerThumbnail(bool enabled)
    {
        HighlightChoiceButton(HideThumbnailToggleButton, enabled);

        NormalCoverPanel.Visibility = enabled ? Visibility.Collapsed : Visibility.Visible;
        CompactHeaderPanel.Visibility = enabled ? Visibility.Visible : Visibility.Collapsed;
        CompactHeaderRow.Height = enabled ? GridLength.Auto : new GridLength(0);
        CoverColumnDef.Width = enabled ? new GridLength(0) : new GridLength(1, GridUnitType.Star);

        Grid.SetColumn(LyricsColumnGrid, enabled ? 0 : 1);
        Grid.SetColumnSpan(LyricsColumnGrid, enabled ? 2 : 1);
        LyricsColumnGrid.Margin = enabled ? new Thickness(36, 0, 36, 10) : new Thickness(10, 10, 32, 10);

        if (enabled)
            Application.Current.Resources["LyricsTextAlignmentValue"] = TextAlignment.Center;
        else
        {
            ApplyLyricsTextAlignment(_appSettings.LyricsTextPosition);
            UpdateCoverArtSize();
        }
    }

     

     
     
     
     
     
     
     
    private void ApplyPlayerBackgroundStyle(string style)
    {
        _appSettings.PlayerBackgroundStyle = style switch
        {
            "Gradient" or "Coloring" or "Blur" or "Glow" => style,
            _ => "FollowTheme"
        };
        SetPlayerBackgroundStyleButtonsState(_appSettings.PlayerBackgroundStyle);

        var accent = (Color)Application.Current.Resources["AccentColor"];
        var bgDark = ((SolidColorBrush)Application.Current.Resources["BgDarkBrush"]).Color;

        NowPlayingBackgroundImage.Opacity = 0;

        switch (_appSettings.PlayerBackgroundStyle)
        {
            case "Gradient":
                NowPlayingBackgroundOverlay.Background = new LinearGradientBrush(DarkenColor(accent, 0.25), bgDark, 135);
                break;

            case "Coloring":
                NowPlayingBackgroundOverlay.Background = new SolidColorBrush(DarkenColor(accent, 0.72));
                break;

            case "Glow":
                var glow = new RadialGradientBrush
                {
                    GradientOrigin = new Point(0.5, 0.24),
                    Center = new Point(0.5, 0.24),
                    RadiusX = 0.9,
                    RadiusY = 0.75
                };
                glow.GradientStops.Add(new GradientStop(Color.FromArgb(150, accent.R, accent.G, accent.B), 0));
                glow.GradientStops.Add(new GradientStop(bgDark, 1));
                NowPlayingBackgroundOverlay.Background = glow;
                break;

            case "Blur":
                NowPlayingBackgroundImage.Source = _currentCoverImage;
                NowPlayingBackgroundImage.Opacity = _currentCoverImage is null ? 0 : 0.5;
                NowPlayingBackgroundBlur.Radius = 50;
                NowPlayingBackgroundOverlay.Background = new SolidColorBrush(Color.FromArgb(175, 0, 0, 0));
                break;

            default:  
                NowPlayingBackgroundOverlay.Background = new SolidColorBrush(bgDark);
                break;
        }
    }

     
    private void RefreshPlayerBackground() => ApplyPlayerBackgroundStyle(_appSettings.PlayerBackgroundStyle);

    private static Color DarkenColor(Color color, double factor)
    {
        factor = Math.Clamp(factor, 0, 1);
        return Color.FromRgb(
            (byte)(color.R * (1 - factor)),
            (byte)(color.G * (1 - factor)),
            (byte)(color.B * (1 - factor)));
    }

    private void PlayerBackgroundStyleButton_Click(object sender, RoutedEventArgs e)
    {
        if (sender is not Button { Tag: string style })
            return;

        ApplyPlayerBackgroundStyle(style);
        _settings.Save(_appSettings);
    }

    private void SetPlayerBackgroundStyleButtonsState(string style)
    {
        HighlightChoiceButton(BgStyleFollowThemeButton, style == "FollowTheme");
        HighlightChoiceButton(BgStyleGradientButton, style == "Gradient");
        HighlightChoiceButton(BgStyleColoringButton, style == "Coloring");
        HighlightChoiceButton(BgStyleBlurButton, style == "Blur");
        HighlightChoiceButton(BgStyleGlowButton, style == "Glow");

        PlayerBackgroundDescriptionText.Text = style switch
        {
            "Gradient" => "Degradado diagonal desde el acento de la carátula hacia el fondo oscuro.",
            "Coloring" => "Un solo color sólido, derivado del acento de la carátula.",
            "Blur" => "La carátula agrandada de fondo, con un desenfoque encima.",
            "Glow" => "Un resplandor del acento arriba de la pantalla, que se apaga hacia el fondo.",
            _ => "El fondo oscuro plano de siempre, igual al resto de la app."
        };
    }

    private void HideThumbnailToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _appSettings.HidePlayerThumbnail = !_appSettings.HidePlayerThumbnail;
        _settings.Save(_appSettings);
        ApplyHidePlayerThumbnail(_appSettings.HidePlayerThumbnail);
    }

    private void ApplyAccentColor(string hex, bool persist)
    {
        try
        {
            var color = (Color)ColorConverter.ConvertFromString(hex)!;

            Application.Current.Resources["AccentColor"] = color;
            Application.Current.Resources["AccentBrush"] = new SolidColorBrush(color);

            if (Application.Current.Resources["LyricGlowEffect"] is DropShadowEffect glow)
                glow.Color = color;

            UpdateShuffleIcon();
            RefreshPlayerBackground();

            if (persist)
            {
                _appSettings.AccentColorHex = hex;
                _settings.Save(_appSettings);
            }
        }
        catch
        {
             
        }
    }

     
     
     
     
     
     
    private const string DefaultAccentHex = "#C97D3E";

    private async Task ApplyCoverArtAsync(Song song, CancellationToken ct)
    {
        if (string.IsNullOrWhiteSpace(song.ImageUrl))
        {
             
             
             
             
             
             
            if (_appSettings.DynamicColorEnabled)
                Dispatcher.Invoke(() =>
                {
                    ApplyAccentColor(DefaultAccentHex, persist: false);
                    RefreshPlayerBackground();
                });

            return;
        }

        byte[] bytes;
        try
        {
             
             
             
            bytes = File.Exists(song.ImageUrl)
                ? await File.ReadAllBytesAsync(song.ImageUrl, ct)
                : await _coverHttp.GetByteArrayAsync(song.ImageUrl, ct);
        }
        catch
        {
             
             
            if (_appSettings.DynamicColorEnabled && !ct.IsCancellationRequested && ReferenceEquals(song, _currentSong))
                Dispatcher.Invoke(() =>
                {
                    ApplyAccentColor(DefaultAccentHex, persist: false);
                    RefreshPlayerBackground();
                });

            return;
        }

        if (ct.IsCancellationRequested || !ReferenceEquals(song, _currentSong))
            return;

        BitmapImage? bitmap = null;
        try
        {
            bitmap = new BitmapImage();
            using var stream = new MemoryStream(bytes);
            bitmap.BeginInit();
            bitmap.CacheOption = BitmapCacheOption.OnLoad;
            bitmap.StreamSource = stream;
            bitmap.EndInit();
            bitmap.Freeze();
        }
        catch
        {
             
        }

        var hex = _appSettings.DynamicColorEnabled ? CoverColorExtractor.TryExtractAccentHex(bytes) : null;

        if (ct.IsCancellationRequested || !ReferenceEquals(song, _currentSong))
            return;

        Dispatcher.Invoke(() =>
        {
            if (bitmap is not null)
            {
                OverlayImage.Source = bitmap;
                CompactOverlayImage.Source = bitmap;
                _currentCoverImage = bitmap;
            }

            if (_appSettings.DynamicColorEnabled)
            {
                 
                 
                 
                 
                ApplyAccentColor(hex ?? DefaultAccentHex, persist: false);
            }

             
             
             
             
             
             
             
            if (bitmap is not null)
                RefreshPlayerBackground();
        });
    }

     

    private void MainWindow_SizeChanged(object sender, SizeChangedEventArgs e)
    {
        UpdateCoverArtSize();

         
         
         
         
         
        if (_lastLyricIndex >= 0)
            CenterActiveLyricLine(animate: false);
    }

    private void UpdateCoverArtSize()
    {
        var size = Math.Clamp(Math.Min(ActualWidth * 0.32, ActualHeight * 0.34), 130, 260);
        CoverArtBorder.Width = size;
        CoverArtBorder.Height = size;

         
         
         
         
         
        OverlayImageClip.Rect = new Rect(0, 0, size, size);
    }

     

    private void SearchBox_TextChanged(object sender, TextChangedEventArgs e)
    {
        SearchPlaceholder.Visibility = string.IsNullOrEmpty(SearchBox.Text)
            ? Visibility.Visible
            : Visibility.Collapsed;
    }

    private async void SearchBox_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Enter)
            await SearchAsync();
    }

    private async void LocalSongsButton_Click(object sender, RoutedEventArgs e)
    {
        ShowSearchState("Buscando canciones locales en Escritorio, Música y Descargas...");
        LocalSongsButton.IsEnabled = false;

        try
        {
            var songs = await _localLibrary.ScanAsync();

            if (songs.Count == 0)
            {
                ShowSearchState("No encontramos archivos .mp3 en Escritorio, Música ni Descargas.");
                return;
            }

            _lastTopArtist = null;
            _lastSearchSongs = songs;
            ShowSearchHome(null, songs, isLocal: true);
        }
        catch
        {
            ShowSearchState("No se pudo escanear la PC en busca de canciones locales.");
        }
        finally
        {
            LocalSongsButton.IsEnabled = true;
        }
    }

    private async Task SearchAsync()
    {
        var query = SearchBox.Text?.Trim();
        if (string.IsNullOrWhiteSpace(query))
            return;

        ShowSearchState("Buscando...");

        try
        {
             
             
            var linkedSong = await _youtube.TryResolveSongFromUrlAsync(query);
            if (linkedSong is not null)
            {
                _lastTopArtist = null;
                _lastSearchSongs = new List<Song> { linkedSong };
                ShowSearchHome(null, _lastSearchSongs);
                return;
            }

            var artistTask = _deezer.SearchTopArtistAsync(query);
            var songsTask = _deezer.SearchTracksAsync(query, limit: 15);
            await Task.WhenAll(artistTask, songsTask);

            var artist = artistTask.Result;
            var songs = songsTask.Result;

            if (artist is null && songs.Count == 0)
            {
                ShowSearchState($"No encontramos resultados para \"{query}\"");
                return;
            }

            _lastTopArtist = artist;
            _lastSearchSongs = songs;
            ShowSearchHome(artist, songs);
        }
        catch (Exception ex)
        {
            ShowSearchState($"Error al buscar: {ex.Message}");
        }
    }

     

    private void HideAllContentPanels()
    {
        StatusText.Visibility = Visibility.Collapsed;
        RecentsHomePanel.Visibility = Visibility.Collapsed;
        SearchHomePanel.Visibility = Visibility.Collapsed;
        ArtistPanel.Visibility = Visibility.Collapsed;
        AlbumPanel.Visibility = Visibility.Collapsed;
        PlaylistsPanel.Visibility = Visibility.Collapsed;
        PlaylistDetailPanel.Visibility = Visibility.Collapsed;

         
         
         
         
        ExitLocalSongsButton.Visibility = Visibility.Collapsed;
    }

    private void ShowSearchState(string message)
    {
        _view = View.Search;
        HideAllContentPanels();
        StatusText.Text = message;
        StatusText.Visibility = Visibility.Visible;
        BackButton.Visibility = Visibility.Collapsed;
    }

     
     
     
     
     
     
     
     

    private void ShowIdleHome()
    {
        _view = View.Search;
        HideAllContentPanels();
        BackButton.Visibility = Visibility.Collapsed;

        bool hasRecents = _recentsData.Artists.Count > 0
            || _recentsData.Albums.Count > 0
            || _recentsData.Songs.Count > 0;

        if (!hasRecents)
        {
            StatusText.Text = "Buscá un artista o canción para empezar";
            StatusText.Visibility = Visibility.Visible;
            return;
        }

        RefreshRecentsUi();
        RecentsHomePanel.Visibility = Visibility.Visible;
    }

    private void RefreshRecentsUi()
    {
        RecentArtistsSection.Visibility = _recentsData.Artists.Count > 0 ? Visibility.Visible : Visibility.Collapsed;
        RecentAlbumsSection.Visibility = _recentsData.Albums.Count > 0 ? Visibility.Visible : Visibility.Collapsed;
        RecentSongsSection.Visibility = _recentsData.Songs.Count > 0 ? Visibility.Visible : Visibility.Collapsed;

         
         
        RecentArtistsList.ItemsSource = _recentsData.Artists;
        RecentAlbumsList.ItemsSource = _recentsData.Albums;
        RecentSongsList.ItemsSource = _recentsData.Songs;

        foreach (var song in _recentsData.Songs.Take(PrefetchAheadCount))
            _youtube.Prefetch(song);
    }

    private async void RecentArtistsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (RecentArtistsList.SelectedItem is not Artist artist)
            return;

         
         
         
        RecentArtistsList.SelectedItem = null;
        await OpenArtistAsync(artist);
    }

    private async void RecentAlbumsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (RecentAlbumsList.SelectedItem is not Album album)
            return;

         
         
        RecentAlbumsList.SelectedItem = null;

         
         
         
        _currentArtist = null;
        await OpenAlbumAsync(album);
    }

    private async void RecentSongsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (RecentSongsList.SelectedItem is not Song song)
            return;

        RecentSongsList.SelectedItem = null;
        await PlayFromListAsync(_recentsData.Songs, song);
    }

     
     
     
     
    private async Task RecordRecentAsync(Song song)
    {
        _recentsSvc.AddSong(_recentsData, song);

        Artist? artist = null;
        if (!string.IsNullOrEmpty(song.ArtistId))
        {
            if (_currentArtist?.Id == song.ArtistId)
                artist = _currentArtist;
            else if (_lastTopArtist?.Id == song.ArtistId)
                artist = _lastTopArtist;
            else
                artist = _recentsData.Artists.FirstOrDefault(a => a.Id == song.ArtistId)
                    ?? await _deezer.GetArtistByIdAsync(song.ArtistId);
        }

        if (artist is not null)
            _recentsSvc.AddArtist(_recentsData, artist);

        Album? album = null;
        if (!string.IsNullOrEmpty(song.AlbumId))
        {
            if (_currentAlbum?.Id == song.AlbumId)
                album = _currentAlbum;
            else
                album = _recentsData.Albums.FirstOrDefault(a => a.Id == song.AlbumId)
                    ?? await _deezer.GetAlbumByIdAsync(song.AlbumId);
        }

        if (album is not null)
            _recentsSvc.AddAlbum(_recentsData, album);

        _recentsSvc.Save(_recentsData);

        if (_view == View.Search && RecentsHomePanel.Visibility == Visibility.Visible)
            RefreshRecentsUi();
    }

    private void ShowSearchHome(Artist? artist, List<Song> songs, bool isLocal = false)
    {
        _view = View.Search;
        HideAllContentPanels();
        BackButton.Visibility = Visibility.Collapsed;

         
         
         
         
         
        ExitLocalSongsButton.Visibility = isLocal ? Visibility.Visible : Visibility.Collapsed;

        TopArtistSection.Visibility = artist is null ? Visibility.Collapsed : Visibility.Visible;
        if (artist is not null)
        {
            TopArtistName.Text = artist.Name;
            TopArtistFollowers.Text = artist.FollowersText;
            TopArtistImage.Source = TryLoadImage(artist.ImageUrl);
        }

        SearchSongsList.ItemsSource = songs;
        SearchHomePanel.Visibility = Visibility.Visible;

        foreach (var song in songs.Take(PrefetchAheadCount))
        {
            if (song.LocalFilePath is null)
                _youtube.Prefetch(song);
        }
    }

    private void ExitLocalSongsButton_Click(object sender, RoutedEventArgs e)
    {
        _lastTopArtist = null;
        _lastSearchSongs = new List<Song>();
        ShowIdleHome();
    }

    private async void TopArtistCard_MouseLeftButtonUp(object sender, MouseButtonEventArgs e)
    {
        if (_lastTopArtist is not null)
            await OpenArtistAsync(_lastTopArtist);
    }

    private async Task OpenArtistAsync(Artist artist)
    {
        _currentArtist = artist;
        _view = View.Artist;

        HideAllContentPanels();
        ArtistPanel.Visibility = Visibility.Visible;
        BackButton.Visibility = Visibility.Visible;

        ArtistNameText.Text = artist.Name;
        ArtistFollowersText.Text = artist.FollowersText;
        ArtistImage.Source = TryLoadImage(artist.ImageUrl);
        ArtistBannerImage.Source = TryLoadImage(artist.ImageUrl);
        TopTracksList.ItemsSource = null;
        AlbumsList.ItemsSource = null;

         
         
        _bioExpanded = false;
        _currentArtistBio = string.Empty;
        ArtistBioToggleText.Text = "Más";
        ArtistBioToggleButton.Visibility = Visibility.Collapsed;
        ArtistBioText.Text = "";
        ArtistBioText.Visibility = Visibility.Collapsed;
        _ = LoadArtistBioAsync(artist);

        try
        {
            var topTracksTask = _deezer.GetArtistTopTracksAsync(artist);
            var albumsTask = _deezer.GetArtistAlbumsAsync(artist);
            await Task.WhenAll(topTracksTask, albumsTask);

            _currentTopTracks = topTracksTask.Result;
            TopTracksList.ItemsSource = _currentTopTracks;
            AlbumsList.ItemsSource = albumsTask.Result;

            foreach (var song in _currentTopTracks.Take(PrefetchAheadCount))
                _youtube.Prefetch(song);
        }
        catch (Exception ex)
        {
            StatusText.Text = $"Error al cargar el artista: {ex.Message}";
            StatusText.Visibility = Visibility.Visible;
        }
    }

    private async Task LoadArtistBioAsync(Artist artist)
    {
        var bio = await _biography.GetArtistBioAsync(artist.Name);

         
        if (_currentArtist?.Id != artist.Id)
            return;

        if (string.IsNullOrWhiteSpace(bio))
            return;

        _currentArtistBio = bio;
        ArtistBioText.Visibility = Visibility.Visible;
        ArtistBioToggleButton.Visibility = bio.Length > BioPreviewLength ? Visibility.Visible : Visibility.Collapsed;
        UpdateBioDisplay();
    }

     
     
     
     
     
     
    private void UpdateBioDisplay()
    {
        if (string.IsNullOrEmpty(_currentArtistBio))
            return;

        if (_bioExpanded || _currentArtistBio.Length <= BioPreviewLength)
        {
            ArtistBioText.Text = _currentArtistBio;
            return;
        }

         
        var cut = _currentArtistBio.LastIndexOf(' ', Math.Min(BioPreviewLength, _currentArtistBio.Length - 1));
        if (cut <= 0)
            cut = BioPreviewLength;

        ArtistBioText.Text = _currentArtistBio[..cut].TrimEnd() + "…";
    }

    private void ArtistBioToggle_Click(object sender, RoutedEventArgs e)
    {
        _bioExpanded = !_bioExpanded;
        ArtistBioToggleText.Text = _bioExpanded ? "Menos" : "Más";
        UpdateBioDisplay();
    }

    private async void PlayArtistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentTopTracks.Count == 0)
            return;

        _queue = _currentTopTracks;
        _queueIndex = 0;
        _shuffle = false;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private async void ShuffleArtistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentTopTracks.Count == 0)
            return;

        _queue = ShuffleList(_currentTopTracks);
        _queueIndex = 0;
        _shuffle = true;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private async void AlbumsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (AlbumsList.SelectedItem is not Album album)
            return;

        AlbumsList.SelectedItem = null;
        await OpenAlbumAsync(album);
    }

    private async Task OpenAlbumAsync(Album album)
    {
        _view = View.Album;
        _currentAlbum = album;

        HideAllContentPanels();
        AlbumPanel.Visibility = Visibility.Visible;
        BackButton.Visibility = Visibility.Visible;

        AlbumNameText.Text = album.Name;
        AlbumMetaText.Text = $"{album.YearText} · {album.TotalTracks} canciones";
        AlbumImage.Source = TryLoadImage(album.ImageUrl);
        AlbumTracksList.ItemsSource = null;
        _currentAlbumTracks = new List<Song>();

        try
        {
            var tracks = await _deezer.GetAlbumTracksAsync(album);
            _currentAlbumTracks = tracks;
            AlbumTracksList.ItemsSource = tracks;

            foreach (var song in tracks.Take(PrefetchAheadCount))
                _youtube.Prefetch(song);
        }
        catch (Exception ex)
        {
            AlbumMetaText.Text = $"Error al cargar el álbum: {ex.Message}";
        }
    }

     

    private void OpenPlaylists_Click(object sender, RoutedEventArgs e) => ShowPlaylistsView();

    private void ShowPlaylistsView()
    {
        _view = View.Playlists;
        HideAllContentPanels();
        PlaylistsPanel.Visibility = Visibility.Visible;
        BackButton.Visibility = Visibility.Visible;
        RefreshPlaylistsList();
    }

    private void RefreshPlaylistsList()
    {
        var all = _playlists.GetAll();
        PlaylistsList.ItemsSource = null;
        PlaylistsList.ItemsSource = all;
        PlaylistsEmptyText.Visibility = all.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
    }

    private void NewPlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        var name = PromptWindow.Ask(this, "Nombre de la playlist", "");
        if (string.IsNullOrWhiteSpace(name))
            return;

        _playlists.Create(name);
        RefreshPlaylistsList();
    }

    private void PlaylistsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (PlaylistsList.SelectedItem is not Playlist playlist)
            return;

        PlaylistsList.SelectedItem = null;
        OpenPlaylistDetail(playlist);
    }

    private void OpenPlaylistDetail(Playlist playlist)
    {
        _currentPlaylist = playlist;
        _view = View.PlaylistDetail;

        HideAllContentPanels();
        PlaylistDetailPanel.Visibility = Visibility.Visible;
        BackButton.Visibility = Visibility.Visible;

        PlaylistNameText.Text = playlist.Name;
        PlaylistMetaText.Text = playlist.SongCountText;
        PlaylistImage.Source = TryLoadImage(playlist.CoverUrl);
        PlaylistTracksList.ItemsSource = playlist.Songs;
        PlaylistEmptyText.Visibility = playlist.Songs.Count == 0 ? Visibility.Visible : Visibility.Collapsed;

        foreach (var song in playlist.Songs.Take(PrefetchAheadCount))
            _youtube.Prefetch(song);
    }

    private void RefreshCurrentPlaylistDetail()
    {
        if (_currentPlaylist is null)
            return;

        PlaylistMetaText.Text = _currentPlaylist.SongCountText;
        PlaylistImage.Source = TryLoadImage(_currentPlaylist.CoverUrl);
        PlaylistTracksList.ItemsSource = null;
        PlaylistTracksList.ItemsSource = _currentPlaylist.Songs;
        PlaylistEmptyText.Visibility = _currentPlaylist.Songs.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
    }

    private async void PlaylistTracksList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (_currentPlaylist is null || PlaylistTracksList.SelectedItem is not Song song)
            return;

        PlaylistTracksList.SelectedItem = null;
        await PlayFromListAsync(_currentPlaylist.Songs, song);
    }

    private async void PlayPlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentPlaylist is null || _currentPlaylist.Songs.Count == 0)
            return;

        _queue = _currentPlaylist.Songs;
        _queueIndex = 0;
        _shuffle = false;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private async void ShufflePlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentPlaylist is null || _currentPlaylist.Songs.Count == 0)
            return;

        _queue = ShuffleList(_currentPlaylist.Songs);
        _queueIndex = 0;
        _shuffle = true;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private void DeletePlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentPlaylist is null)
            return;

        _playlists.Delete(_currentPlaylist.Id);
        _currentPlaylist = null;
        ShowPlaylistsView();
    }

    private void PlaylistTracksList_ContextMenuOpening(object sender, ContextMenuEventArgs e)
    {
        if (_currentPlaylist is null || PlaylistTracksList.SelectedItem is not Song song)
        {
            e.Handled = true;
            return;
        }

        var menu = new ContextMenu();
        var playlistId = _currentPlaylist.Id;
        var removeItem = new MenuItem { Header = "Quitar de esta playlist" };
        removeItem.Click += (_, _) =>
        {
            _playlists.RemoveSong(playlistId, song);
            RefreshCurrentPlaylistDetail();
        };
        menu.Items.Add(removeItem);

        PlaylistTracksList.ContextMenu = menu;
    }

     

    private void SongList_PreviewMouseRightButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (sender is not ListBox)
            return;

        var element = e.OriginalSource as DependencyObject;
        while (element is not null && element is not ListBoxItem)
            element = VisualTreeHelper.GetParent(element);

        if (element is ListBoxItem item)
            item.IsSelected = true;
    }

    private void SongList_ContextMenuOpening(object sender, ContextMenuEventArgs e)
    {
        if (sender is not ListBox { SelectedItem: Song song } listBox)
        {
            e.Handled = true;
            return;
        }

        listBox.ContextMenu = BuildAddToPlaylistMenu(song);
    }

    private ContextMenu BuildAddToPlaylistMenu(Song song)
    {
        var menu = new ContextMenu();
        var header = new MenuItem { Header = "AGREGAR A PLAYLIST", IsEnabled = false };
        menu.Items.Add(header);

        foreach (var playlist in _playlists.GetAll())
        {
            var item = new MenuItem { Header = playlist.Name };
            item.Click += (_, _) =>
            {
                if (_playlists.AddSong(playlist.Id, song) && _currentPlaylist?.Id == playlist.Id)
                    RefreshCurrentPlaylistDetail();

                if (playlist.Name == LikedPlaylistName)
                    UpdateLikeButtonState();
            };
            menu.Items.Add(item);
        }

        menu.Items.Add(new Separator());
        var newItem = new MenuItem { Header = "+ Nueva playlist" };
        newItem.Click += (_, _) =>
        {
            var name = PromptWindow.Ask(this, "Nombre de la playlist", "");
            if (string.IsNullOrWhiteSpace(name))
                return;

            var playlist = _playlists.Create(name);
            _playlists.AddSong(playlist.Id, song);
        };
        menu.Items.Add(newItem);

        return menu;
    }

     
     
    private void AddCurrentSongToPlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null || sender is not Button button)
            return;

        var menu = BuildAddToPlaylistMenu(_currentSong);
        button.ContextMenu = menu;
        menu.PlacementTarget = button;
        menu.Placement = System.Windows.Controls.Primitives.PlacementMode.Top;
        menu.IsOpen = true;
    }

     

    private const string LikedPlaylistName = "Me gusta";

    private Playlist GetOrCreateLikedPlaylist()
    {
        var existing = _playlists.GetAll().FirstOrDefault(p => p.Name == LikedPlaylistName);
        return existing ?? _playlists.Create(LikedPlaylistName);
    }

    private bool IsSongLiked(Song? song)
    {
        if (song is null)
            return false;

        var liked = _playlists.GetAll().FirstOrDefault(p => p.Name == LikedPlaylistName);
        return liked is not null && liked.Songs.Any(s => s.Id == song.Id);
    }

    private void LikeButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        var liked = GetOrCreateLikedPlaylist();

        if (liked.Songs.Any(s => s.Id == _currentSong.Id))
            _playlists.RemoveSong(liked.Id, _currentSong);
        else
            _playlists.AddSong(liked.Id, _currentSong);

        UpdateLikeButtonState();

        if (_currentPlaylist?.Id == liked.Id)
            RefreshCurrentPlaylistDetail();

        RefreshPlaylistsList();
    }

    private void UpdateLikeButtonState()
    {
        var liked = IsSongLiked(_currentSong);
        var likedBrush = (Brush)Application.Current.Resources["AccentBrush"];
        var miniStroke = (Brush)Application.Current.Resources[liked ? "AccentBrush" : "TextSecondaryBrush"];
        var overlayStroke = (Brush)Application.Current.Resources[liked ? "AccentBrush" : "TextPrimaryBrush"];

        LikeIcon.Fill = liked ? likedBrush : Brushes.Transparent;
        LikeIcon.Stroke = miniStroke;

        OverlayLikeIcon.Fill = liked ? likedBrush : Brushes.Transparent;
        OverlayLikeIcon.Stroke = overlayStroke;
    }

     

    private static string GetDownloadsRootFolder()
    {
        var music = Environment.GetFolderPath(Environment.SpecialFolder.MyMusic);
        return Path.Combine(music, "FrikiMusic");
    }

    private async void DownloadSongButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        var song = _currentSong;
        ShowToast($"Descargando \"{song.Title}\"...");

        try
        {
            var path = await DownloadWithOptionalLosslessAsync(song, GetDownloadsRootFolder());
            ShowToast($"Guardado en Música/FrikiMusic/{Path.GetFileName(path)}");
        }
        catch (Exception ex)
        {
            ShowToast($"No se pudo descargar: {ex.Message}");
        }
    }

    /// <summary>
    /// Con las descargas lossless activadas intenta primero traer el FLAC vía
    /// superflac.com de forma silenciosa; si no hay coincidencia, la web está
    /// caída o falla algo, cae a la descarga normal por YouTube sin avisar.
    /// </summary>
    private async Task<string> DownloadWithOptionalLosslessAsync(Song song, string folder)
    {
        if (_appSettings.LosslessDownloadsEnabled)
        {
            try
            {
                var progress = new Progress<string>(status => ShowToast($"{status} \"{song.Title}\"...", holdOpen: true));
                return await _superflac.DownloadAsync(song, folder, "FLAC", progress);
            }
            catch
            {
                // Silencioso: superflac no pudo (sin match, web caída, etc.)
                // → seguimos con la vía de siempre.
            }
        }

        return await _youtube.DownloadAsync(song, folder);
    }

     
     
     
     
     
     
     
    private void ShareLyricsButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        var lines = _currentLyricsResult?.Lines;
        if (lines is null || lines.Count == 0)
        {
            ShowToast("Esta canción no tiene letra sincronizada para compartir.");
            return;
        }

         
         
         
        var activeIndex = _lastLyricIndex >= 0 ? _lastLyricIndex : 0;

        var accentColor = Application.Current.Resources["AccentColor"] is Color color
            ? color
            : (Color)ColorConverter.ConvertFromString(DefaultAccentHex)!;

        try
        {
            var bitmap = LyricsShareImageService.Build(_currentSong, lines, activeIndex, accentColor, _currentCoverImage);
            Clipboard.SetImage(bitmap);

            var savedPath = LyricsShareImageService.SaveToDisk(bitmap, _currentSong.Title);
            ShowToast($"Imagen copiada — pegala donde quieras. También se guardó en {Path.GetFileName(savedPath)}");
        }
        catch (Exception ex)
        {
            ShowToast($"No se pudo armar la imagen: {ex.Message}");
        }
    }


    private async void DownloadPlaylistButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentPlaylist is null || _currentPlaylist.Songs.Count == 0)
            return;

        var folder = Path.Combine(GetDownloadsRootFolder(), SanitizeFolderName(_currentPlaylist.Name));
        await DownloadAllAsync(_currentPlaylist.Songs, folder);
    }

    private async void DownloadAlbumButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentAlbumTracks.Count == 0)
            return;

        var folder = Path.Combine(GetDownloadsRootFolder(), SanitizeFolderName(AlbumNameText.Text));
        await DownloadAllAsync(_currentAlbumTracks, folder);
    }

    private async Task DownloadAllAsync(IReadOnlyList<Song> songs, string folder)
    {
        var total = songs.Count;
        var done = 0;
        var failed = 0;

        foreach (var song in songs)
        {
            ShowToast($"Descargando {done + 1}/{total}: \"{song.Title}\"...", holdOpen: true);

            try
            {
                await DownloadWithOptionalLosslessAsync(song, folder);
            }
            catch
            {
                failed++;
            }

            done++;
        }

        ShowToast(failed == 0
            ? $"Listo: {total} canciones descargadas en Música/FrikiMusic."
            : $"Listo con errores: {total - failed}/{total} descargadas.");
    }

    private static string SanitizeFolderName(string name)
    {
        foreach (var invalid in Path.GetInvalidFileNameChars())
            name = name.Replace(invalid, '_');

        return string.IsNullOrWhiteSpace(name) ? "Playlist" : name.Trim();
    }

     

    private DispatcherTimer? _toastTimer;

    private void ShowToast(string message, bool holdOpen = false)
    {
        ToastText.Text = message;
        ToastBorder.Visibility = Visibility.Visible;

        _toastTimer?.Stop();

        if (holdOpen)
            return;

        _toastTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(2600) };
        _toastTimer.Tick += (_, _) =>
        {
            _toastTimer!.Stop();
            ToastBorder.Visibility = Visibility.Collapsed;
        };
        _toastTimer.Start();
    }

    private async void BackButton_Click(object sender, RoutedEventArgs e)
    {
        if (_view == View.Album && _currentArtist is not null)
        {
            await OpenArtistAsync(_currentArtist);
        }
        else if (_view == View.PlaylistDetail)
        {
            ShowPlaylistsView();
        }
        else if (_view == View.Playlists)
        {
            if (_lastTopArtist is not null || _lastSearchSongs.Count > 0)
                ShowSearchHome(_lastTopArtist, _lastSearchSongs);
            else
                ShowIdleHome();
        }
        else if (_lastTopArtist is not null || _lastSearchSongs.Count > 0)
        {
            ShowSearchHome(_lastTopArtist, _lastSearchSongs);
        }
        else
        {
            ShowIdleHome();
        }
    }

    private static BitmapImage? TryLoadImage(string url)
    {
        if (string.IsNullOrWhiteSpace(url))
            return null;

        try
        {
            return new BitmapImage(new Uri(url));
        }
        catch
        {
            return null;
        }
    }

     

    private void ChildList_PreviewMouseWheel(object sender, MouseWheelEventArgs e)
    {
        if (e.Handled)
            return;

        e.Handled = true;
        var forwarded = new MouseWheelEventArgs(e.MouseDevice, e.Timestamp, e.Delta)
        {
            RoutedEvent = MouseWheelEvent,
            Source = sender
        };
        MainScrollViewer.RaiseEvent(forwarded);
    }

     
     
     
     
     
     
    private void RecentsCarousel_PreviewMouseWheel(object sender, MouseWheelEventArgs e)
    {
        if (sender is not DependencyObject source)
            return;

        var scrollViewer = FindVisualChild<ScrollViewer>(source);
        if (scrollViewer is null)
            return;

        scrollViewer.ScrollToHorizontalOffset(scrollViewer.HorizontalOffset - e.Delta);
        e.Handled = true;
    }

     

    private async void SearchSongsList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (SearchSongsList.SelectedItem is not Song song)
            return;

        SearchSongsList.SelectedItem = null;
        await PlayFromListAsync(_lastSearchSongs, song);
    }

    private async void TopTracksList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (TopTracksList.SelectedItem is not Song song)
            return;

        TopTracksList.SelectedItem = null;
        await PlayFromListAsync(_currentTopTracks, song);
    }

    private async void AlbumTracksList_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (AlbumTracksList.SelectedItem is not Song song)
            return;

        AlbumTracksList.SelectedItem = null;
        await PlayFromListAsync(_currentAlbumTracks, song);
    }

    private async Task PlayFromListAsync(List<Song> list, Song startSong)
    {
        _queue = list;
        _queueIndex = list.IndexOf(startSong);

         
         
         
        _shuffle = true;
        if (_queueIndex >= 0)
        {
            var played = _queue.Take(_queueIndex + 1).ToList();
            var remaining = ShuffleList(_queue.Skip(_queueIndex + 1).ToList());
            _queue = played.Concat(remaining).ToList();
        }

        UpdateShuffleIcon();
        await PlaySongAsync(startSong);
    }

    private async void PlayAlbumButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentAlbumTracks.Count == 0)
            return;

        _queue = _currentAlbumTracks;
        _queueIndex = 0;
        _shuffle = false;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private async void ShuffleAlbumButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentAlbumTracks.Count == 0)
            return;

        _queue = ShuffleList(_currentAlbumTracks);
        _queueIndex = 0;
        _shuffle = true;
        UpdateShuffleIcon();
        await PlaySongAsync(_queue[0]);
    }

    private void ShuffleToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _shuffle = !_shuffle;

        if (_shuffle && _queue.Count > 0 && _queueIndex >= 0)
        {
            var played = _queue.Take(_queueIndex + 1).ToList();
            var remaining = ShuffleList(_queue.Skip(_queueIndex + 1).ToList());
            _queue = played.Concat(remaining).ToList();
        }

        UpdateShuffleIcon();
    }

    private List<Song> ShuffleList(List<Song> source)
    {
        var list = source.ToList();
        for (var i = list.Count - 1; i > 0; i--)
        {
            var j = _rng.Next(i + 1);
            (list[i], list[j]) = (list[j], list[i]);
        }
        return list;
    }

    private void UpdateShuffleIcon()
    {
        ShuffleToggleIcon.Stroke = _shuffle
            ? (Brush)FindResource("AccentBrush")
            : (Brush)FindResource("TextSecondaryBrush");
    }

    private void RepeatToggleButton_Click(object sender, RoutedEventArgs e)
    {
        _repeatOne = !_repeatOne;
        UpdateRepeatIcon();
    }

    private void UpdateRepeatIcon()
    {
        RepeatToggleIcon.Fill = _repeatOne
            ? (Brush)FindResource("AccentBrush")
            : (Brush)FindResource("TextSecondaryBrush");
    }

    private async Task PlayNextInQueueAsync()
    {
        if (_queue.Count == 0 || _queueIndex + 1 >= _queue.Count)
            return;

        _queueIndex++;
        await PlaySongAsync(_queue[_queueIndex]);
    }

    private async Task PlayPrevInQueueAsync()
    {
        if (_queue.Count == 0 || _queueIndex - 1 < 0)
            return;

        _queueIndex--;
        await PlaySongAsync(_queue[_queueIndex]);
    }

    private async void NextButton_Click(object sender, RoutedEventArgs e) => await PlayNextInQueueAsync();

    private async void PrevButton_Click(object sender, RoutedEventArgs e) => await PlayPrevInQueueAsync();

    private async Task PlaySongAsync(Song song, bool alreadyPlayingViaCrossfade = false)
    {
        _playCts?.Cancel();
        var cts = new CancellationTokenSource();
        _playCts = cts;

         
         
         
        _isCrossfading = false;

        _currentSong = song;
        _hasAppliedStartTrim = false;
        _hasAppliedEndTrim = false;
        UpdateLikeButtonState();
        _ = RecordRecentAsync(song);
        PrefetchUpcomingQueue();
        UpdateNowPlayingHeader(song, loading: !alreadyPlayingViaCrossfade);
        _ = ApplyCoverArtAsync(song, cts.Token);

        if (alreadyPlayingViaCrossfade)
        {
             
             
             
            _ = LoadLyricsAsync(song, cts.Token);
            return;
        }

        try
        {
             
             
             
            var url = song.LocalFilePath is not null
                ? song.LocalFilePath
                : await _youtube.ResolveStreamUrlAsync(song);

            if (cts.IsCancellationRequested)
                return;

            _player.PlayUrl(url);
            UpdateNowPlayingHeader(song, loading: false);
            _ = LoadLyricsAsync(song, cts.Token);
        }
        catch (Exception ex)
        {
            if (cts.IsCancellationRequested)
                return;

            NowPlayingTitle.Text = "Error al reproducir";
            NowPlayingAuthor.Text = ex.Message;
            OverlayTitle.Text = "Error al reproducir";
            OverlayArtist.Text = ex.Message;
            CompactOverlayTitle.Text = "Error al reproducir";
            CompactOverlayArtist.Text = ex.Message;
        }
    }

     
     
     
     
     
    private void PrefetchUpcomingQueue()
    {
        if (_queueIndex < 0)
            return;

        for (var i = _queueIndex + 1; i < _queue.Count && i <= _queueIndex + PrefetchAheadCount; i++)
            _youtube.Prefetch(_queue[i]);
    }

    private void UpdateNowPlayingHeader(Song song, bool loading)
    {
        NowPlayingTitle.Text = song.Title;
        NowPlayingAuthor.Text = loading ? "Cargando..." : song.ArtistName;
        OverlayTitle.Text = song.Title;
        OverlayArtist.Text = loading ? "Cargando..." : song.ArtistName;
        CompactOverlayTitle.Text = song.Title;
        CompactOverlayArtist.Text = loading ? "Cargando..." : song.ArtistName;

        var image = TryLoadImage(song.ImageUrl);
        OverlayImage.Source = image;
        CompactOverlayImage.Source = image;
        _currentCoverImage = image;
        RefreshPlayerBackground();
    }

     

    private async Task LoadLyricsAsync(Song song, CancellationToken ct)
    {
        _currentLyricsResult = null;
        _lastLyricIndex = -1;
        LyricsListBox.ItemsSource = null;
        LyricsStatusText.Text = "Buscando letra...";
        LyricsStatusText.Visibility = Visibility.Visible;
        CancelLyricsEditIfOpen();

         
         
         
         
        _lyricsScrollMediator.BeginAnimation(ScrollViewerOffsetMediator.VerticalOffsetProperty, null);
        _lyricsScrollMediator.VerticalOffset = 0;
        LyricsScrollViewer.ScrollToVerticalOffset(0);

        try
        {
            var result = await _lyrics.GetLyricsAsync(song, _appSettings.LyricsProviderId, _appSettings.WordByWordLyricsEnabled, ct);

            if (ct.IsCancellationRequested)
                return;

            if (result is null || result.Lines.Count == 0)
            {
                LyricsStatusText.Text = "Letra no disponible. Podés escribirla con \"EDITAR LETRA\".";
                return;
            }

            _currentLyricsResult = result;
            LyricsListBox.ItemsSource = result.Lines;
            LyricsStatusText.Visibility = Visibility.Collapsed;
        }
        catch
        {
            if (!ct.IsCancellationRequested)
                LyricsStatusText.Text = "No se pudo cargar la letra";
        }
    }

    private void EditLyrics_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        _isEditingLyrics = true;
        LyricsEditBox.Text = _currentLyricsResult?.RawLrc ?? "[00:00.00] Escribí acá la letra, una línea por timestamp\n[00:05.00] Formato LRC: [mm:ss.xx] texto";
        LyricsEditPanel.Visibility = Visibility.Visible;
        LyricsScrollViewer.Visibility = Visibility.Collapsed;
        LyricsStatusText.Visibility = Visibility.Collapsed;
    }

    private void CancelLyricsEdit_Click(object sender, RoutedEventArgs e) => CancelLyricsEditIfOpen();

    private void CancelLyricsEditIfOpen()
    {
        if (!_isEditingLyrics)
            return;

        _isEditingLyrics = false;
        LyricsEditPanel.Visibility = Visibility.Collapsed;
        LyricsScrollViewer.Visibility = Visibility.Visible;
        LyricsStatusText.Visibility = (_currentLyricsResult?.Lines.Count ?? 0) == 0
            ? Visibility.Visible
            : Visibility.Collapsed;
    }

    private void SaveLyricsEdit_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        var rawLrc = LyricsEditBox.Text;
        var lines = LyricsService.ParseLrc(rawLrc);

        _lyrics.SaveOverride(_currentSong, rawLrc);
        _currentLyricsResult = new LyricsResult { RawLrc = rawLrc, Lines = lines };
        _lastLyricIndex = -1;

        LyricsListBox.ItemsSource = lines;
        LyricsStatusText.Visibility = lines.Count == 0 ? Visibility.Visible : Visibility.Collapsed;
        LyricsStatusText.Text = "La letra no tiene ninguna línea con timestamp válido";

        _isEditingLyrics = false;
        LyricsEditPanel.Visibility = Visibility.Collapsed;
        LyricsScrollViewer.Visibility = Visibility.Visible;
    }

    private void LyricsListBox_SelectionChanged(object sender, SelectionChangedEventArgs e)
    {
        if (_suppressLyricsSelection)
            return;

        if (LyricsListBox.SelectedItem is LyricLine line)
            _player.Seek(line.Time);
    }

    private void UpdateLyricsHighlight(TimeSpan current)
    {
        var lines = _currentLyricsResult?.Lines;
        if (lines is null || lines.Count == 0)
            return;

        var index = -1;
        for (var i = 0; i < lines.Count; i++)
        {
            if (lines[i].Time <= current)
                index = i;
            else
                break;
        }

        if (index < 0 || index == _lastLyricIndex)
            return;

        var previousIndex = _lastLyricIndex;
        _lastLyricIndex = index;
        _suppressLyricsSelection = true;
        LyricsListBox.SelectedIndex = index;
        CenterActiveLyricLine(animate: true);
        _suppressLyricsSelection = false;

        if (previousIndex >= 0 && previousIndex != index)
            ResetLyricLineVisuals(previousIndex);

        AnimateActiveLyricLine(index, lines);
        ApplyLyricsDepthGradient(index, lines);
    }

     
     
     
     
     
     
     
     
    private void ApplyLyricsDepthGradient(int activeIndex, IReadOnlyList<LyricLine> lines)
    {
        var baseSize = Application.Current.Resources["LyricsBaseFontSize"] as double? ?? 17.0;

        for (var i = 0; i < lines.Count; i++)
        {
            if (i == activeIndex)
                continue;

             
             
             
             
             
            if (LyricsListBox.ItemContainerGenerator.ContainerFromIndex(i) is not FrameworkElement container)
                continue;

            var baseText = FindTemplateChild<TextBlock>(container, "BaseLyricText");
            if (baseText is null)
                continue;

            var distance = Math.Abs(i - activeIndex);
            var opacity = distance switch
            {
                1 => 0.75,
                2 => 0.55,
                3 => 0.40,
                4 => 0.28,
                _ => 0.18,
            };
             
             
             
            var sizeFactor = distance == 1 ? 1.12 : 1.0;

             
             
             
             
             
            var blurRadius = distance switch
            {
                1 => 1.5,
                2 => 3.0,
                3 => 5.0,
                4 => 7.0,
                _ => 9.0,
            };

            var duration = TimeSpan.FromMilliseconds(280);
            baseText.BeginAnimation(UIElement.OpacityProperty,
                new DoubleAnimation(opacity, duration) { EasingFunction = new SineEase() });
            baseText.BeginAnimation(TextBlock.FontSizeProperty,
                new DoubleAnimation(baseSize * sizeFactor, duration) { EasingFunction = new SineEase() });

            if (baseText.Effect is not BlurEffect blur)
            {
                blur = new BlurEffect { Radius = 0, KernelType = KernelType.Gaussian };
                baseText.Effect = blur;
            }
            blur.BeginAnimation(BlurEffect.RadiusProperty,
                new DoubleAnimation(blurRadius, duration) { EasingFunction = new SineEase() });
        }
    }

     
     
     
     
     
     
    private void CenterActiveLyricLine(bool animate)
    {
        LyricsListBox.UpdateLayout();

        if (LyricsListBox.ItemContainerGenerator.ContainerFromIndex(_lastLyricIndex) is not FrameworkElement container)
            return;

        var viewportHeight = LyricsScrollViewer.ViewportHeight > 0
            ? LyricsScrollViewer.ViewportHeight
            : LyricsScrollViewer.ActualHeight;

        var positionInList = container.TranslatePoint(new Point(0, 0), LyricsListBox);
        var itemCenter = positionInList.Y + container.ActualHeight / 2.0;

        var maxOffset = Math.Max(0, LyricsScrollViewer.ExtentHeight - viewportHeight);
        var target = Math.Clamp(itemCenter - viewportHeight / 2.0, 0, maxOffset);

        if (!animate)
        {
            _lyricsScrollMediator.BeginAnimation(ScrollViewerOffsetMediator.VerticalOffsetProperty, null);
            _lyricsScrollMediator.VerticalOffset = target;
            LyricsScrollViewer.ScrollToVerticalOffset(target);
            return;
        }

        var animation = new DoubleAnimation
        {
            From = _lyricsScrollMediator.VerticalOffset,
            To = target,
            Duration = TimeSpan.FromMilliseconds(420),
            EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut }
        };
        _lyricsScrollMediator.BeginAnimation(ScrollViewerOffsetMediator.VerticalOffsetProperty, animation);
    }

     
     
     
     
     
    private static T? FindTemplateChild<T>(FrameworkElement? container, string name) where T : FrameworkElement
    {
        if (container is null)
            return null;

        var presenter = FindVisualChild<ContentPresenter>(container);
        if (presenter?.ContentTemplate is null)
            return null;

        presenter.ApplyTemplate();
        return presenter.ContentTemplate.FindName(name, presenter) as T;
    }

    private static T? FindVisualChild<T>(DependencyObject? parent) where T : DependencyObject
    {
        if (parent is null)
            return null;

        for (int i = 0; i < VisualTreeHelper.GetChildrenCount(parent); i++)
        {
            var child = VisualTreeHelper.GetChild(parent, i);
            if (child is T typed)
                return typed;

            var descendant = FindVisualChild<T>(child);
            if (descendant is not null)
                return descendant;
        }

        return null;
    }

     
    private void ResetLyricLineVisuals(int index)
    {
        if (LyricsListBox.ItemContainerGenerator.ContainerFromIndex(index) is not FrameworkElement container)
            return;

        var baseText = FindTemplateChild<TextBlock>(container, "BaseLyricText");
        if (baseText is not null)
        {
            baseText.BeginAnimation(UIElement.OpacityProperty, null);
            baseText.BeginAnimation(TextBlock.FontSizeProperty, null);
            baseText.RenderTransform = Transform.Identity;
            baseText.Effect = null;

             
             
             
             
             
            BindingOperations.GetBindingExpression(baseText, TextBlock.TextProperty)?.UpdateTarget();
        }

        var overlay = FindTemplateChild<TextBlock>(container, "KaraokeOverlayText");
        if (overlay is not null)
        {
            overlay.BeginAnimation(UIElement.OpacityProperty, null);
            overlay.Clip = null;
            overlay.Visibility = Visibility.Collapsed;
        }
    }

     
     
     
     
     
     
    private void AnimateActiveLyricLine(int index, IReadOnlyList<LyricLine> lines)
    {
        if (LyricsListBox.ItemContainerGenerator.ContainerFromIndex(index) is not FrameworkElement container)
            return;

        var baseText = FindTemplateChild<TextBlock>(container, "BaseLyricText");
        if (baseText is null)
            return;

        baseText.BeginAnimation(UIElement.OpacityProperty, null);
        baseText.RenderTransformOrigin = new Point(0.5, 0.5);
        baseText.Effect = null;

         
         
         
         
         
         
         
        var activeLine = lines[index];
        if (_appSettings.WordByWordLyricsEnabled && activeLine.Words is { Count: > 0 } words)
        {
            SetupWordByWordLine(baseText, activeLine, words);
            var karaokeOverlay = FindTemplateChild<TextBlock>(container, "KaraokeOverlayText");
            if (karaokeOverlay is not null)
                karaokeOverlay.Visibility = Visibility.Collapsed;
            return;
        }

        _activeWordRuns = null;
        _activeWordTimes = null;
        _lastHighlightedWordIndex = -1;

        if (!Enum.TryParse<LyricsAnimationStyle>(_appSettings.LyricsAnimationStyle, out var style))
            style = LyricsAnimationStyle.Fade;

        baseText.BeginAnimation(TextBlock.FontSizeProperty, null);

        var baseSize = Application.Current.Resources["LyricsBaseFontSize"] as double? ?? 17.0;
        var activeSize = Application.Current.Resources["LyricsActiveFontSize"] as double? ?? 23.0;

         
         
         
         
         
        switch (style)
        {
            case LyricsAnimationStyle.None:
                baseText.RenderTransform = Transform.Identity;
                break;

            case LyricsAnimationStyle.Fade:
            {
                baseText.RenderTransform = Transform.Identity;
                baseText.BeginAnimation(TextBlock.FontSizeProperty,
                    new DoubleAnimation(baseSize, activeSize, TimeSpan.FromMilliseconds(420)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseOut } });
                baseText.BeginAnimation(UIElement.OpacityProperty,
                    new DoubleAnimation(0.45, 1, TimeSpan.FromMilliseconds(420)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseOut } });
                break;
            }

            case LyricsAnimationStyle.Glow:
            {
                baseText.RenderTransform = Transform.Identity;
                baseText.BeginAnimation(TextBlock.FontSizeProperty,
                    new DoubleAnimation(baseSize, activeSize, TimeSpan.FromMilliseconds(420)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseOut } });

                if (baseText.Effect is DropShadowEffect baseGlow)
                {
                    var glow = new DropShadowEffect { Color = baseGlow.Color, ShadowDepth = 0, BlurRadius = 0, Opacity = 0 };
                    baseText.Effect = glow;
                    glow.BeginAnimation(DropShadowEffect.BlurRadiusProperty,
                        new DoubleAnimation(0, 28, TimeSpan.FromMilliseconds(600)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseOut } });
                    glow.BeginAnimation(DropShadowEffect.OpacityProperty,
                        new DoubleAnimation(0, 0.95, TimeSpan.FromMilliseconds(600)));
                }
                break;
            }

            case LyricsAnimationStyle.Slide:
            {
                var slide = new TranslateTransform(0, 22);
                baseText.RenderTransform = slide;
                baseText.Opacity = 0;
                slide.BeginAnimation(TranslateTransform.YProperty,
                    new DoubleAnimation(22, 0, TimeSpan.FromMilliseconds(380)) { EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut } });
                baseText.BeginAnimation(UIElement.OpacityProperty,
                    new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(320)));
                baseText.BeginAnimation(TextBlock.FontSizeProperty,
                    new DoubleAnimation(baseSize, activeSize, TimeSpan.FromMilliseconds(380)) { EasingFunction = new CubicEase { EasingMode = EasingMode.EaseOut } });
                break;
            }

            case LyricsAnimationStyle.AppleMusic:
            {
                var scale = new ScaleTransform(0.8, 0.8);
                baseText.RenderTransform = scale;
                var bounce = new DoubleAnimation(0.8, 1.0, TimeSpan.FromMilliseconds(500))
                {
                    EasingFunction = new BackEase { EasingMode = EasingMode.EaseOut, Amplitude = 0.7 }
                };
                scale.BeginAnimation(ScaleTransform.ScaleXProperty, bounce);
                scale.BeginAnimation(ScaleTransform.ScaleYProperty, bounce);
                break;
            }

            case LyricsAnimationStyle.Karaoke:
            {
                baseText.RenderTransform = Transform.Identity;
                var overlay = FindTemplateChild<TextBlock>(container, "KaraokeOverlayText");
                if (overlay is not null)
                {
                    overlay.Visibility = Visibility.Visible;
                    overlay.Opacity = 1;

                    var width = Math.Max(container.ActualWidth, 200);
                    var height = Math.Max(baseText.ActualHeight, baseText.FontSize * 3);
                    var clip = new RectangleGeometry(new Rect(0, -4, 0, height + 8));
                    overlay.Clip = clip;

                    var line = lines[index];
                    if (line.Words is { Count: > 0 } karaokeWords)
                    {
                         
                         
                         
                         
                         
                        var reveal = BuildWordByWordRevealAnimation(line, karaokeWords, width, height);
                        clip.BeginAnimation(RectangleGeometry.RectProperty, reveal);
                    }
                    else
                    {
                        var durationMs = EstimateLineDurationMs(index, lines);
                        var reveal = new RectAnimation(
                            new Rect(0, -4, 0, height + 8),
                            new Rect(0, -4, width, height + 8),
                            TimeSpan.FromMilliseconds(durationMs))
                        {
                            EasingFunction = new SineEase { EasingMode = EasingMode.EaseInOut }
                        };
                        clip.BeginAnimation(RectangleGeometry.RectProperty, reveal);
                    }
                }
                break;
            }
        }
    }

     
     
     
     
     
     
     
     
     
     
     
     
     
    private void SetupWordByWordLine(TextBlock baseText, LyricLine line, List<LyricWord> words)
    {
        baseText.Inlines.Clear();

        var runs = new List<Run>(words.Count);
        var fullText = line.Text;
        var searchFrom = 0;

        for (var i = 0; i < words.Count; i++)
        {
            var wordText = words[i].Text;
            var trimmed = wordText.Trim();

             
             
             
             
            var idx = trimmed.Length == 0
                ? searchFrom
                : fullText.IndexOf(trimmed, Math.Min(searchFrom, fullText.Length), StringComparison.Ordinal);
            if (idx < 0)
                idx = searchFrom;

            if (idx > searchFrom)
            {
                 
                 
                baseText.Inlines.Add(new Run(fullText[searchFrom..idx]));
            }

            var endOfWord = Math.Min(idx + Math.Max(trimmed.Length, wordText.Length), fullText.Length);
            var displayText = fullText[idx..endOfWord];
            searchFrom = endOfWord;

            var run = new Run(displayText);
            baseText.Inlines.Add(run);
            runs.Add(run);
        }

        if (searchFrom < fullText.Length)
            baseText.Inlines.Add(new Run(fullText[searchFrom..]));

        _activeWordRuns = runs;
        _activeWordTimes = words;
        _lastHighlightedWordIndex = -1;

         
         
         
         
    }

     
     
     
     
     
     
     
    private void UpdateActiveWordHighlight(TimeSpan current)
    {
        var runs = _activeWordRuns;
        var times = _activeWordTimes;
        if (runs is null || times is null || runs.Count == 0)
            return;

        var wordIndex = -1;
        for (var i = 0; i < times.Count; i++)
        {
            if (times[i].Time <= current)
                wordIndex = i;
            else
                break;
        }

        if (wordIndex < 0 || wordIndex == _lastHighlightedWordIndex)
            return;

        var normalBrush = (Brush)Application.Current.Resources["TextSecondaryBrush"];
        var highlightBrush = (Brush)Application.Current.Resources["AccentBrush"];

        if (_lastHighlightedWordIndex >= 0 && _lastHighlightedWordIndex < runs.Count)
            runs[_lastHighlightedWordIndex].Foreground = normalBrush;

        runs[wordIndex].Foreground = highlightBrush;

        _lastHighlightedWordIndex = wordIndex;
    }

    private static int EstimateLineDurationMs(int index, IReadOnlyList<LyricLine> lines)
    {
        if (index + 1 >= lines.Count)
            return 2500;

        var gap = lines[index + 1].Time - lines[index].Time;
        var ms = gap.TotalMilliseconds;
        return (int)Math.Clamp(ms <= 0 ? 2500 : ms, 800, 8000);
    }

     
     
     
     
     
     
     
     
     
    private static RectAnimationUsingKeyFrames BuildWordByWordRevealAnimation(LyricLine line, IReadOnlyList<LyricWord> words, double width, double height)
    {
        var fullText = line.Text;
        var totalChars = Math.Max(fullText.Length, 1);

        var animation = new RectAnimationUsingKeyFrames();
        animation.KeyFrames.Add(new LinearRectKeyFrame(
            new Rect(0, -4, 0, height + 8), KeyTime.FromTimeSpan(TimeSpan.Zero)));

         
         
         
         
        var searchFrom = 0;
        foreach (var word in words)
        {
            var wordText = word.Text.Trim();
            var idx = wordText.Length == 0
                ? searchFrom
                : fullText.IndexOf(wordText, Math.Min(searchFrom, fullText.Length), StringComparison.Ordinal);
            if (idx < 0)
                idx = searchFrom;

            var endOfWord = Math.Min(idx + Math.Max(wordText.Length, 1), fullText.Length);
            searchFrom = endOfWord;

            var fraction = Math.Clamp((double)endOfWord / totalChars, 0, 1);
            var offset = word.Time - line.Time;
            if (offset < TimeSpan.Zero)
                offset = TimeSpan.Zero;

            animation.KeyFrames.Add(new LinearRectKeyFrame(
                new Rect(0, -4, width * fraction, height + 8),
                KeyTime.FromTimeSpan(offset)));
        }

        return animation;
    }

     

    private void ExpandNowPlaying_Click(object sender, MouseButtonEventArgs e)
    {
        if (_currentSong is null)
            return;

        NowPlayingOverlay.Visibility = Visibility.Visible;
    }

    private void CollapseNowPlaying_Click(object sender, RoutedEventArgs e)
    {
        NowPlayingOverlay.Visibility = Visibility.Collapsed;
    }

     

    private void PlayPauseButton_Click(object sender, RoutedEventArgs e)
    {
        if (_currentSong is null)
            return;

        if (_player.IsPlaying)
            _player.Pause();
        else
            _player.Resume();
    }

    private void SetPlayIcon(bool isPlaying)
    {
        var data = Geometry.Parse(isPlaying ? PauseGeometry : PlayGeometry);

        PlayIcon.Data = data;
        PlayIcon.Margin = isPlaying ? new Thickness(0) : new Thickness(2, 0, 0, 0);

        OverlayPlayIcon.Data = data;
        OverlayPlayIcon.Margin = isPlaying ? new Thickness(0) : new Thickness(3, 0, 0, 0);
    }

    private void VolumeSlider_ValueChanged(object sender, RoutedPropertyChangedEventArgs<double> e)
    {
        _player.SetVolume((int)e.NewValue);
    }

    private void ProgressSlider_DragStarted(object sender, DragStartedEventArgs e) => _isDraggingSlider = true;

    private void ProgressSlider_DragCompleted(object sender, DragCompletedEventArgs e)
    {
        _isDraggingSlider = false;

         
         
         
         
         
         
        if (sender is not Slider slider)
            return;

        var target = TimeSpan.FromSeconds(slider.Value);
        var total = TimeSpan.FromSeconds(slider.Maximum);
        _player.Seek(target);

         
         
         
         
         
         
        ProgressSlider.Value = slider.Value;
        OverlayProgressSlider.Value = slider.Value;

        var currentText = target.ToString(@"mm\:ss");
        var totalText = total.ToString(@"mm\:ss");
        CurrentTimeText.Text = currentText;
        TotalTimeText.Text = totalText;
        OverlayCurrentTimeText.Text = currentText;
        OverlayTotalTimeText.Text = totalText;

        UpdateLyricsHighlight(target);
    }

    private void OnPositionChanged(TimeSpan current, TimeSpan total)
    {
         
        Dispatcher.BeginInvoke(() =>
        {
            if (!_isDraggingSlider)
            {
                var max = total.TotalSeconds > 0 ? total.TotalSeconds : 1;
                ProgressSlider.Maximum = max;
                ProgressSlider.Value = current.TotalSeconds;
                OverlayProgressSlider.Maximum = max;
                OverlayProgressSlider.Value = current.TotalSeconds;
            }

            var currentText = current.ToString(@"mm\:ss");
            var totalText = total.ToString(@"mm\:ss");

            CurrentTimeText.Text = currentText;
            TotalTimeText.Text = totalText;
            OverlayCurrentTimeText.Text = currentText;
            OverlayTotalTimeText.Text = totalText;

            UpdateLyricsHighlight(current);
            UpdateActiveWordHighlight(current);

             
             
             
             
            if (_appSettings.CrossfadeSeconds > 0)
            {
                TryPrepareCrossfade(current, total);
                TryStartCrossfade(current, total);
            }
            else
            {
                TryApplyEndTrim(current, total);
            }
        });
    }

     
     
     
     
     
     
     
     
    private double CrossfadePrepareLeadSeconds => Math.Max(15, _appSettings.CrossfadeSeconds + 3);

     
     
     
     
     
     
     
    private void TryPrepareCrossfade(TimeSpan current, TimeSpan total)
    {
        if (_isCrossfading || _repeatOne || _player.HasIncomingDeck)
            return;

        if (_currentSong is null || _queue.Count == 0 || _queueIndex + 1 >= _queue.Count)
            return;  

        if (total.TotalSeconds <= 0)
            return;

        if ((total - current).TotalSeconds > CrossfadePrepareLeadSeconds)
            return;

        var song = _currentSong;
        var nextSong = _queue[_queueIndex + 1];
        ShowToast($"Precargando \"{nextSong.Title}\" para el fundido...");
        _ = PrepareCrossfadeAsync(song, nextSong);
    }

    private async Task PrepareCrossfadeAsync(Song forSong, Song nextSong)
    {
        try
        {
            var nextUrl = nextSong.LocalFilePath is not null
                ? nextSong.LocalFilePath
                : await _youtube.ResolveStreamUrlAsync(nextSong);

             
             
            if (!ReferenceEquals(_currentSong, forSong))
                return;

            _player.PrepareNext(nextUrl, TimeSpan.FromSeconds(_appSettings.CrossfadeSeconds));
        }
        catch
        {
             
             
             
             
             
        }
    }

     
     
     
     
     
    private void TryStartCrossfade(TimeSpan current, TimeSpan total)
    {
        if (_isCrossfading || _repeatOne)
            return;

        if (_currentSong is null || _queue.Count == 0 || _queueIndex + 1 >= _queue.Count)
            return;  

        if (total.TotalSeconds <= 0)
            return;

        if ((total - current).TotalSeconds > _appSettings.CrossfadeSeconds)
            return;

        _isCrossfading = true;
        var song = _currentSong;
        var nextSong = _queue[_queueIndex + 1];
        ShowToast($"Fundiendo hacia \"{nextSong.Title}\"...");
        _ = StartCrossfadeAsync(song, nextSong);
    }

    private async Task StartCrossfadeAsync(Song forSong, Song nextSong)
    {
        try
        {
             
             
             
             
            var nextUrl = nextSong.LocalFilePath is not null
                ? nextSong.LocalFilePath
                : await _youtube.ResolveStreamUrlAsync(nextSong);

             
             
             
            if (!ReferenceEquals(_currentSong, forSong))
            {
                _isCrossfading = false;
                return;
            }

            _player.BeginCrossfade(nextUrl, TimeSpan.FromSeconds(_appSettings.CrossfadeSeconds), () =>
                Dispatcher.BeginInvoke(() => FinishCrossfadeAdvance(nextSong)));
        }
        catch
        {
             
             
             
            _isCrossfading = false;
            _ = PlayNextInQueueAsync();
        }
    }

     
     
     
     
     
    private void FinishCrossfadeAdvance(Song nextSong)
    {
        _isCrossfading = false;
        _queueIndex++;
        _ = PlaySongAsync(nextSong, alreadyPlayingViaCrossfade: true);
    }

    private void TryApplyStartTrim()
    {
        if (!_appSettings.TrimSilenceEnabled || _hasAppliedStartTrim)
            return;

         
         
         
        if (_currentSong?.Duration is not { } duration || duration.TotalSeconds <= _appSettings.TrimStartSeconds * 3)
            return;

        _hasAppliedStartTrim = true;
        _player.Seek(TimeSpan.FromSeconds(_appSettings.TrimStartSeconds));
    }

    private void TryApplyEndTrim(TimeSpan current, TimeSpan total)
    {
        if (!_appSettings.TrimSilenceEnabled || _hasAppliedEndTrim)
            return;

        if (total.TotalSeconds <= _appSettings.TrimEndSeconds * 3)
            return;

        if ((total - current).TotalSeconds > _appSettings.TrimEndSeconds)
            return;

        _hasAppliedEndTrim = true;
        _ = PlayNextInQueueAsync();
    }

     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
    protected override void OnSourceInitialized(EventArgs e)
    {
        base.OnSourceInitialized(e);

        var handle = new WindowInteropHelper(this).Handle;
        HwndSource.FromHwnd(handle)?.AddHook(WindowProc);
    }

    private static IntPtr WindowProc(IntPtr hwnd, int msg, IntPtr wParam, IntPtr lParam, ref bool handled)
    {
        const int WM_GETMINMAXINFO = 0x0024;

        if (msg == WM_GETMINMAXINFO)
        {
            ApplyWorkAreaToMinMaxInfo(hwnd, lParam);
            handled = true;
        }

        return IntPtr.Zero;
    }

    private static void ApplyWorkAreaToMinMaxInfo(IntPtr hwnd, IntPtr lParam)
    {
        var minMaxInfo = Marshal.PtrToStructure<MinMaxInfo>(lParam);

        var monitor = MonitorFromWindow(hwnd, MonitorDefaultToNearest);
        if (monitor != IntPtr.Zero)
        {
            var monitorInfo = new MonitorInfo { cbSize = Marshal.SizeOf(typeof(MonitorInfo)) };
            GetMonitorInfo(monitor, ref monitorInfo);

            var workArea = monitorInfo.rcWork;
            var monitorArea = monitorInfo.rcMonitor;

             
             
             
             
            minMaxInfo.ptMaxPosition.X = Math.Abs(workArea.Left - monitorArea.Left);
            minMaxInfo.ptMaxPosition.Y = Math.Abs(workArea.Top - monitorArea.Top);
            minMaxInfo.ptMaxSize.X = Math.Abs(workArea.Right - workArea.Left);
            minMaxInfo.ptMaxSize.Y = Math.Abs(workArea.Bottom - workArea.Top);
        }

        Marshal.StructureToPtr(minMaxInfo, lParam, true);
    }

    private const uint MonitorDefaultToNearest = 0x00000002;

    [DllImport("user32.dll")]
    private static extern IntPtr MonitorFromWindow(IntPtr handle, uint flags);

    [DllImport("user32.dll")]
    private static extern bool GetMonitorInfo(IntPtr hMonitor, ref MonitorInfo lpmi);

    [StructLayout(LayoutKind.Sequential)]
    private struct NativePoint
    {
        public int X;
        public int Y;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct NativeRect
    {
        public int Left;
        public int Top;
        public int Right;
        public int Bottom;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct MinMaxInfo
    {
        public NativePoint ptReserved;
        public NativePoint ptMaxSize;
        public NativePoint ptMaxPosition;
        public NativePoint ptMinTrackSize;
        public NativePoint ptMaxTrackSize;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct MonitorInfo
    {
        public int cbSize;
        public NativeRect rcMonitor;
        public NativeRect rcWork;
        public uint dwFlags;
    }
}