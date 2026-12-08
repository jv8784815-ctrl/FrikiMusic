using System.IO;
using System.Windows.Threading;
using LibVLCSharp.Shared;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
 
 
 
 
 
public class PlayerService : IDisposable
{
    private readonly LibVLC _libVlc;

    private MediaPlayer _active;
    private Media? _activeMedia;

    private MediaPlayer? _incoming;
    private Media? _incomingMedia;
    private DispatcherTimer? _crossfadeTimer;

     
     
     
    private int _targetVolume = 100;

    public event Action? PlaybackStarted;
    public event Action? PlaybackPaused;
    public event Action? PlaybackEnded;  
    public event Action<TimeSpan, TimeSpan>? PositionChanged;  

    public bool IsPlaying => _active.IsPlaying;

     
     
     
     
     
     
    public bool HasIncomingDeck => _incoming is not null;

    public PlayerService()
    {
        Core.Initialize();

         
         
         
         
         
         
         
         
         
         
         
         
         
        _libVlc = new LibVLC("--no-video", "--aout=directsound");

        _active = new MediaPlayer(_libVlc);
        AttachEvents(_active);
    }

    private void AttachEvents(MediaPlayer player)
    {
        player.Playing += OnPlaying;
        player.Paused += OnPaused;
        player.EndReached += OnEndReached;
        player.EncounteredError += OnEndReached;
        player.TimeChanged += OnTimeChanged;
    }

    private void DetachEvents(MediaPlayer player)
    {
        player.Playing -= OnPlaying;
        player.Paused -= OnPaused;
        player.EndReached -= OnEndReached;
        player.EncounteredError -= OnEndReached;
        player.TimeChanged -= OnTimeChanged;
    }

    private void OnPlaying(object? sender, EventArgs e) => PlaybackStarted?.Invoke();

    private void OnPaused(object? sender, EventArgs e) => PlaybackPaused?.Invoke();

    private void OnEndReached(object? sender, EventArgs e) => PlaybackEnded?.Invoke();

    private void OnTimeChanged(object? sender, MediaPlayerTimeChangedEventArgs e)
    {
         
         
         
         
         
         
         
        var total = TimeSpan.FromMilliseconds(_active.Length > 0 ? _active.Length : 0);
        var current = TimeSpan.FromMilliseconds(e.Time);
        PositionChanged?.Invoke(current, total);
    }

     
     
     
     
     
     
    public void PlayUrl(string streamUrlOrLocalPath)
    {
        CancelCrossfade();

        _activeMedia?.Dispose();
        _activeMedia = new Media(_libVlc, streamUrlOrLocalPath, ResolveFromType(streamUrlOrLocalPath));
        _active.Volume = _targetVolume;
        _active.Play(_activeMedia);
    }

     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
     
    public void PrepareNext(string nextUrlOrLocalPath, TimeSpan startAt)
    {
        if (_incoming is not null)
            return;  

        var incoming = new MediaPlayer(_libVlc) { Volume = 0 };
        var incomingMedia = new Media(_libVlc, nextUrlOrLocalPath, ResolveFromType(nextUrlOrLocalPath));

        if (startAt > TimeSpan.Zero)
        {
            void OnIncomingPlaying(object? sender, EventArgs e)
            {
                incoming.Playing -= OnIncomingPlaying;

                 
                 
                 
                 
                 
                 
                 
                Task.Run(async () =>
                {
                    var targetMs = (long)startAt.TotalMilliseconds;

                     
                     
                     
                     
                     
                     
                     
                     
                    for (var attempt = 0; attempt < 10; attempt++)
                    {
                        await Task.Delay(attempt == 0 ? 150 : 400);

                        try
                        {
                            var maxMs = incoming.Length > 0 ? incoming.Length - 500 : long.MaxValue;
                            var clampedTarget = Math.Clamp(targetMs, 0, maxMs);

                            incoming.Time = clampedTarget;
                            await Task.Delay(100);

                             
                             
                             
                            if (Math.Abs(incoming.Time - clampedTarget) < 2000)
                                return;
                        }
                        catch
                        {
                            return;  
                        }
                    }
                });
            }

            incoming.Playing += OnIncomingPlaying;
        }

        incoming.Play(incomingMedia);

        _incoming = incoming;
        _incomingMedia = incomingMedia;
    }

     
     
     
     
     
     
     
     
    public void BeginCrossfade(string nextUrlOrLocalPath, TimeSpan duration, Action onSwapped)
    {
        if (duration <= TimeSpan.Zero)
        {
            CancelCrossfade();
            PlayUrl(nextUrlOrLocalPath);
            onSwapped();
            return;
        }

        if (_incoming is null)
            PrepareNext(nextUrlOrLocalPath, duration);

        var incoming = _incoming!;
        var incomingMedia = _incomingMedia;

        const int steps = 24;
        var stepInterval = duration / steps;
         
         
         
        var fromVolume = _active.Volume > 0 ? _active.Volume : _targetVolume;
        var currentStep = 0;

        var timer = new DispatcherTimer { Interval = stepInterval };
        timer.Tick += (_, _) =>
        {
            currentStep++;
            var t = Math.Clamp((double)currentStep / steps, 0, 1);

            _active.Volume = (int)(fromVolume * (1 - t));
            incoming.Volume = (int)(_targetVolume * t);

            if (currentStep < steps)
                return;

            timer.Stop();
            _crossfadeTimer = null;

             
             
             
             
            var old = _active;
            var oldMedia = _activeMedia;

            DetachEvents(old);
            _active = incoming;
            _activeMedia = incomingMedia;
            AttachEvents(_active);
            _active.Volume = _targetVolume;

            _incoming = null;
            _incomingMedia = null;

            old.Stop();
            old.Dispose();
            oldMedia?.Dispose();

            onSwapped();
        };

        _crossfadeTimer = timer;
        timer.Start();
    }

     
     
     
     
     
     
     
    private void CancelCrossfade()
    {
         
         
         
         
         
        if (_crossfadeTimer is null && _incoming is null)
            return;

        _crossfadeTimer?.Stop();
        _crossfadeTimer = null;

        _incoming?.Stop();
        _incoming?.Dispose();
        _incoming = null;

        _incomingMedia?.Dispose();
        _incomingMedia = null;

        _active.Volume = _targetVolume;
    }

    public void Pause()
    {
         
         
         
         
        CancelCrossfade();
        _active.Pause();
    }

    public void Resume() => _active.Play();

    public void Stop()
    {
        CancelCrossfade();
        _active.Stop();
    }

    public void SetVolume(int volume)
    {
        _targetVolume = Math.Clamp(volume, 0, 100);

         
         
         
         
        if (_incoming is null)
            _active.Volume = _targetVolume;
    }

    public void Seek(TimeSpan position)
    {
         
         
         
         
        CancelCrossfade();
        _active.Time = (long)position.TotalMilliseconds;
    }

    private static FromType ResolveFromType(string streamUrlOrLocalPath)
    {
        return Path.IsPathRooted(streamUrlOrLocalPath) && File.Exists(streamUrlOrLocalPath)
            ? FromType.FromPath
            : FromType.FromLocation;
    }

    public void Dispose()
    {
        CancelCrossfade();
        DetachEvents(_active);
        _activeMedia?.Dispose();
        _active.Dispose();
        _libVlc.Dispose();
        GC.SuppressFinalize(this);
    }
}