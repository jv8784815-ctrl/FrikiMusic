//! Motor de salida: cola de audio, mezcla final (volumen y refuerzo), posición y control de reproducción.

use std::collections::VecDeque;
use std::sync::atomic::{AtomicBool, AtomicU32, AtomicU64, Ordering};
use std::sync::Arc;
use std::time::{Duration, Instant};

use crate::convert::to_stereo;
use crate::output::Output;
use crate::resample::StreamResampler;
use crate::ring::Ring;

pub const POSITION_NOT_SET: i64 = i64::MIN;
const RING_SECONDS: usize = 1;
const FADE_SECONDS: f32 = 0.010;

/// Estado compartido entre el hilo de control y el callback de audio.
pub struct Shared {
    pub ring: Ring,
    pub playing: AtomicBool,
    volume_bits: AtomicU32,
    boost_bits: AtomicU32,
    pub frames_played: AtomicU64,
    pub flush_gen: AtomicU64,
    pub applied_gen: AtomicU64,
    pub out_rate: AtomicU32,
    pub underruns: AtomicU32,
    pub needs_reopen: AtomicBool,
}

impl Shared {
    pub fn new(out_rate: u32) -> Arc<Shared> {
        Arc::new(Shared {
            ring: Ring::new(out_rate as usize * 2 * RING_SECONDS),
            playing: AtomicBool::new(false),
            volume_bits: AtomicU32::new(1.0f32.to_bits()),
            boost_bits: AtomicU32::new(1.0f32.to_bits()),
            frames_played: AtomicU64::new(0),
            flush_gen: AtomicU64::new(0),
            applied_gen: AtomicU64::new(0),
            out_rate: AtomicU32::new(out_rate),
            underruns: AtomicU32::new(0),
            needs_reopen: AtomicBool::new(false),
        })
    }
    pub fn volume(&self) -> f32 {
        f32::from_bits(self.volume_bits.load(Ordering::Relaxed))
    }
    pub fn set_volume(&self, v: f32) {
        self.volume_bits.store(v.clamp(0.0, 1.0).to_bits(), Ordering::Relaxed);
    }
    pub fn boost(&self) -> f32 {
        f32::from_bits(self.boost_bits.load(Ordering::Relaxed))
    }
    pub fn set_boost_db(&self, db: f32) {
        let lin = 10f32.powf(db.clamp(0.0, 12.0) / 20.0);
        self.boost_bits.store(lin.to_bits(), Ordering::Relaxed);
    }
    fn played_effective(&self) -> u64 {
        if self.applied_gen.load(Ordering::Acquire) == self.flush_gen.load(Ordering::Acquire) {
            self.frames_played.load(Ordering::Acquire)
        } else {
            0
        }
    }
}

#[inline]
fn soft_clip(x: f32) -> f32 {
    let a = x.abs();
    if a <= 0.9 {
        x
    } else {
        x.signum() * (0.9 + 0.1 * ((a - 0.9) / 0.1).tanh())
    }
}

/// Lado del callback de audio (tiempo real: sin reservas de memoria ni bloqueos).
pub struct Renderer {
    shared: Arc<Shared>,
    gain: f32,
    ramp: f32,
    last_gen: u64,
}

impl Renderer {
    pub fn new(shared: Arc<Shared>) -> Self {
        Renderer { shared, gain: 1.0, ramp: 0.0, last_gen: 0 }
    }

    pub fn shared(&self) -> &Arc<Shared> {
        &self.shared
    }

    /// Rellena `out` (estéreo intercalado).
    pub fn render(&mut self, out: &mut [f32]) {
        let s = &*self.shared;
        let gen = s.flush_gen.load(Ordering::Acquire);
        if gen != self.last_gen {
            s.ring.apply_flush();
            s.frames_played.store(0, Ordering::Release);
            self.last_gen = gen;
            s.applied_gen.store(gen, Ordering::Release);
        }
        let want = s.playing.load(Ordering::Relaxed);
        if !want && self.ramp <= 0.0 {
            out.fill(0.0);
            return;
        }
        let rate_f = s.out_rate.load(Ordering::Relaxed).max(8000) as f32;
        // En pausa solo se consume lo necesario para terminar el fundido de salida; el resto
        // se queda en la cola para cuando se reanude.
        let limit = if want {
            out.len()
        } else {
            let fade_frames = (self.ramp * FADE_SECONDS * rate_f).ceil() as usize + 1;
            (fade_frames * 2).min(out.len())
        };
        let n = s.ring.pop(&mut out[..limit]);
        if n < out.len() {
            out[n..].fill(0.0);
            if want && n == 0 {
                s.underruns.fetch_add(1, Ordering::Relaxed);
            }
        }
        s.frames_played.fetch_add((n / 2) as u64, Ordering::AcqRel);

        let rate = s.out_rate.load(Ordering::Relaxed).max(8000) as f32;
        let ramp_step = 1.0 / (FADE_SECONDS * rate);
        let target_vol = s.volume() * s.boost();
        let boosted = s.boost() > 1.0001;
        let ramp_target = if want { 1.0 } else { 0.0 };
        let coef = 1.0 / (0.010 * rate);

        // Camino exacto: volumen 1, sin refuerzo y sin rampas pendientes => las muestras pasan intactas.
        if self.gain == 1.0 && target_vol == 1.0 && self.ramp == 1.0 && ramp_target == 1.0 {
            return;
        }
        for f in out.chunks_exact_mut(2) {
            self.gain += (target_vol - self.gain) * coef;
            if (self.gain - target_vol).abs() < 1e-5 {
                self.gain = target_vol;
            }
            if self.ramp < ramp_target {
                self.ramp = (self.ramp + ramp_step).min(1.0);
            } else if self.ramp > ramp_target {
                self.ramp = (self.ramp - ramp_step).max(0.0);
            }
            let g = self.gain * self.ramp;
            if boosted {
                f[0] = soft_clip(f[0] * g);
                f[1] = soft_clip(f[1] * g);
            } else {
                f[0] *= g;
                f[1] *= g;
            }
        }
    }
}

/// Lado de control: lo maneja el hilo de reproducción de ExoPlayer.
pub struct Engine {
    pub shared: Arc<Shared>,
    output: Option<Output>,
    usage: i32,
    content_type: i32,
    in_rate: u32,
    in_ch: usize,
    resampler: Option<StreamResampler>,
    start_pts_us: i64,
    have_start: bool,
    rebase_pending: bool,
    pending_out: VecDeque<f32>,
    trim_start: usize,
    trim_end: usize,
    holdback: Vec<f32>,
    finished: bool,
    empty_since: Option<Instant>,
    latency_frames: u32,
    latency_checked: Option<Instant>,
    scratch_f: Vec<f32>,
    scratch_s: Vec<f32>,
    scratch_o: Vec<f32>,
}

impl Engine {
    pub fn new(usage: i32, content_type: i32) -> Self {
        Engine {
            shared: Shared::new(48_000),
            output: None,
            usage,
            content_type,
            in_rate: 0,
            in_ch: 2,
            resampler: None,
            start_pts_us: 0,
            have_start: false,
            rebase_pending: true,
            pending_out: VecDeque::new(),
            trim_start: 0,
            trim_end: 0,
            holdback: Vec::new(),
            finished: false,
            empty_since: None,
            latency_frames: 0,
            latency_checked: None,
            scratch_f: Vec::new(),
            scratch_s: Vec::new(),
            scratch_o: Vec::new(),
        }
    }

    pub fn out_rate(&self) -> u32 {
        self.shared.out_rate.load(Ordering::Relaxed)
    }

    /// Abre (o reabre) el dispositivo de salida si hace falta y deja listo el remuestreador.
    fn ensure_output(&mut self) -> Result<(), String> {
        let reopen = self.shared.needs_reopen.swap(false, Ordering::AcqRel);
        if self.output.is_some() && !reopen {
            return Ok(());
        }
        let was_playing = self.shared.playing.load(Ordering::Relaxed);
        self.output = None; // cierra el anterior
        let out = Output::open(self.shared.clone(), self.usage, self.content_type)?;
        let rate = out.sample_rate();
        self.shared.out_rate.store(rate, Ordering::Release);
        self.output = Some(out);
        if self.in_rate != 0 {
            self.rebuild_resampler()?;
        }
        if was_playing {
            if let Some(o) = self.output.as_mut() {
                o.start();
            }
        }
        Ok(())
    }

    fn rebuild_resampler(&mut self) -> Result<(), String> {
        let out_rate = self.out_rate();
        self.resampler = if self.in_rate == out_rate {
            None
        } else {
            Some(StreamResampler::new(self.in_rate, out_rate)?)
        };
        Ok(())
    }

    pub fn configure(&mut self, in_rate: u32, in_ch: usize, trim_start: usize, trim_end: usize) -> Result<(), String> {
        if in_rate < 8000 || in_ch == 0 {
            return Err("formato de entrada inválido".into());
        }
        self.in_rate = in_rate;
        self.in_ch = in_ch;
        self.trim_start = trim_start;
        self.trim_end = trim_end;
        self.ensure_output()?;
        self.rebuild_resampler()?;
        self.flush();
        Ok(())
    }

    /// Encola PCM f32 intercalado. Devuelve `Ok(false)` si no cabe todo y hay que reintentar luego.
    pub fn write(&mut self, data: &[f32], pts_us: i64) -> Result<bool, String> {
        self.ensure_output()?;
        self.drain_pending();
        if !self.pending_out.is_empty() {
            return Ok(false);
        }
        let frames_in = data.len() / self.in_ch;
        let est = match &self.resampler {
            Some(r) => r.max_output_for(frames_in),
            None => frames_in,
        } + 16;
        if est * 2 > self.shared.ring.free() {
            return Ok(false);
        }

        if self.rebase_pending {
            let rate = self.out_rate() as i64;
            let queued = (self.shared.ring.len() / 2) as i64;
            let played = self.shared.played_effective() as i64;
            self.start_pts_us = pts_us - (played + queued) * 1_000_000 / rate;
            self.have_start = true;
            self.rebase_pending = false;
        }
        self.finished = false;
        self.empty_since = None;

        // Recorte de retardo/relleno del codificador (reproducción sin huecos).
        self.scratch_f.clear();
        self.scratch_f.extend_from_slice(data);
        if self.trim_start > 0 {
            let drop = self.trim_start.min(self.scratch_f.len() / self.in_ch);
            self.scratch_f.drain(..drop * self.in_ch);
            self.trim_start -= drop;
        }
        if self.trim_end > 0 {
            let hold = self.trim_end * self.in_ch;
            self.holdback.extend_from_slice(&self.scratch_f);
            self.scratch_f.clear();
            if self.holdback.len() > hold {
                let emit = self.holdback.len() - hold;
                self.scratch_f.extend(self.holdback.drain(..emit));
            }
        }

        self.scratch_s.clear();
        to_stereo(&self.scratch_f, self.in_ch, &mut self.scratch_s);
        self.scratch_o.clear();
        match self.resampler.as_mut() {
            Some(r) => r.push(&self.scratch_s, &mut self.scratch_o)?,
            None => self.scratch_o.extend_from_slice(&self.scratch_s),
        }
        let pushed = self.shared.ring.push(&self.scratch_o);
        if pushed < self.scratch_o.len() {
            self.pending_out.extend(self.scratch_o[pushed..].iter().copied());
        }
        Ok(true)
    }

    fn drain_pending(&mut self) {
        if self.pending_out.is_empty() {
            return;
        }
        let free = self.shared.ring.free();
        let n = free.min(self.pending_out.len()) & !1;
        if n == 0 {
            return;
        }
        let chunk: Vec<f32> = self.pending_out.drain(..n).collect();
        self.shared.ring.push(&chunk);
    }

    /// Fin de pista: vacía el remuestreador y descarta el relleno final.
    pub fn finish(&mut self) -> Result<(), String> {
        self.drain_pending();
        if !self.finished {
            self.holdback.clear();
            if let Some(r) = self.resampler.as_mut() {
                let mut tail = Vec::new();
                r.finish(&mut tail)?;
                let pushed = self.shared.ring.push(&tail);
                self.pending_out.extend(tail[pushed..].iter().copied());
            }
            self.finished = true;
        }
        Ok(())
    }

    pub fn is_ended(&mut self) -> bool {
        self.drain_pending();
        if !self.finished || !self.pending_out.is_empty() || self.shared.ring.len() > 0 {
            self.empty_since = None;
            return false;
        }
        let since = *self.empty_since.get_or_insert_with(Instant::now);
        let lat_ms = (self.latency_frames as u64 * 1000 / self.out_rate().max(1) as u64) + 10;
        since.elapsed() >= Duration::from_millis(lat_ms)
    }

    pub fn has_pending_data(&mut self) -> bool {
        self.drain_pending();
        self.shared.ring.len() > 0 || !self.pending_out.is_empty()
    }

    pub fn position_us(&mut self) -> i64 {
        if !self.have_start {
            return POSITION_NOT_SET;
        }
        let rate = self.out_rate().max(1) as i64;
        let lat = self.refresh_latency() as u64;
        let played = self.shared.played_effective().saturating_sub(lat) as i64;
        self.start_pts_us + played * 1_000_000 / rate
    }

    fn refresh_latency(&mut self) -> u32 {
        let due = match self.latency_checked {
            Some(t) => t.elapsed() > Duration::from_millis(500),
            None => true,
        };
        if due {
            if let Some(o) = self.output.as_mut() {
                self.latency_frames = o.latency_frames();
            }
            self.latency_checked = Some(Instant::now());
        }
        self.latency_frames
    }

    pub fn play(&mut self) -> Result<(), String> {
        self.ensure_output()?;
        self.shared.playing.store(true, Ordering::Release);
        if let Some(o) = self.output.as_mut() {
            if !o.start() {
                self.shared.needs_reopen.store(true, Ordering::Release);
            }
        }
        Ok(())
    }

    pub fn pause(&mut self) {
        self.shared.playing.store(false, Ordering::Release);
        // Deja que el callback termine el fundido de salida antes de pausar el dispositivo.
        std::thread::sleep(Duration::from_millis(14));
        if let Some(o) = self.output.as_mut() {
            o.pause();
        }
    }

    /// El siguiente buffer no continúa al anterior: la posición se reancla a su marca de tiempo.
    pub fn mark_discontinuity(&mut self) {
        self.rebase_pending = true;
    }

    pub fn flush(&mut self) {
        self.shared.ring.discard_all();
        self.shared.flush_gen.fetch_add(1, Ordering::AcqRel);
        self.pending_out.clear();
        self.holdback.clear();
        if let Some(r) = self.resampler.as_mut() {
            r.reset();
        }
        self.have_start = false;
        self.rebase_pending = true;
        self.finished = false;
        self.empty_since = None;
        let playing = self.shared.playing.load(Ordering::Relaxed);
        if let Some(o) = self.output.as_mut() {
            o.flush_device(playing);
        }
    }

    /// Suelta el dispositivo de audio (se reabre solo al volver a configurar).
    pub fn reset(&mut self) {
        self.shared.playing.store(false, Ordering::Release);
        self.shared.ring.discard_all();
        self.shared.flush_gen.fetch_add(1, Ordering::AcqRel);
        self.pending_out.clear();
        self.holdback.clear();
        self.have_start = false;
        self.rebase_pending = true;
        self.finished = false;
        self.output = None;
    }

    pub fn info(&self) -> String {
        match &self.output {
            Some(o) => o.describe(),
            None => "sin salida".to_string(),
        }
    }
}

impl Drop for Engine {
    fn drop(&mut self) {
        self.shared.playing.store(false, Ordering::Release);
        self.output = None;
    }
}
