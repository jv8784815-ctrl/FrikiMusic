//! Decodifica archivos reales (generados con ffmpeg) con los decodificadores del motor y mide la calidad.

use std::fs::File;
use std::path::PathBuf;
use std::process::Command;

use frikiaudio::codec::Decoder;
use symphonia::core::formats::FormatOptions;
use symphonia::core::io::MediaSourceStream;
use symphonia::core::meta::MetadataOptions;
use symphonia::core::probe::Hint;

const RATE: u32 = 44_100;
const SECS: usize = 3;

fn make_file(name: &str, args: &[&str]) -> PathBuf {
    let dir = std::env::temp_dir().join("frikiaudio-tests");
    std::fs::create_dir_all(&dir).unwrap();
    let path = dir.join(name);
    let _ = std::fs::remove_file(&path);
    let rate = RATE.to_string();
    let src = format!("sine=frequency=1000:sample_rate={rate}:duration={SECS}");
    let mut cmd = Command::new("ffmpeg");
    cmd.args(["-v", "error", "-y", "-f", "lavfi", "-i", &src, "-ac", "2"]).args(args).arg(&path);
    let st = cmd.status().expect("ffmpeg no disponible");
    assert!(st.success(), "ffmpeg falló para {name}");
    path
}

/// Devuelve (muestras intercaladas, frecuencia, canales) tras pasar todos los paquetes por `Decoder`.
fn decode_with_engine(path: &PathBuf, mime: &str, flac_like_exo: bool) -> (Vec<f32>, u32, usize) {
    let file = File::open(path).unwrap();
    let mss = MediaSourceStream::new(Box::new(file), Default::default());
    let mut hint = Hint::new();
    if let Some(ext) = path.extension().and_then(|e| e.to_str()) {
        hint.with_extension(ext);
    }
    let probed = symphonia::default::get_probe()
        .format(&hint, mss, &FormatOptions::default(), &MetadataOptions::default())
        .expect("formato no reconocido");
    let mut format = probed.format;
    let track = format.default_track().unwrap().clone();
    let params = track.codec_params.clone();
    let mut init: Vec<Vec<u8>> = Vec::new();
    if let Some(extra) = &params.extra_data {
        if flac_like_exo {
            // ExoPlayer entrega "fLaC" + cabecera de bloque + STREAMINFO.
            let mut v = b"fLaC".to_vec();
            v.extend_from_slice(&[0x00, 0x00, 0x00, 0x22]);
            v.extend_from_slice(extra);
            init.push(v);
        } else {
            init.push(extra.to_vec());
        }
    }
    let sr = params.sample_rate.unwrap_or(0);
    let ch = params.channels.map(|c| c.count() as u32).unwrap_or(2);
    let mut dec = Decoder::new(mime, sr, ch, &init).unwrap_or_else(|e| panic!("Decoder::new({mime}): {e}"));
    let mut out = Vec::new();
    while let Ok(pkt) = format.next_packet() {
        if pkt.track_id() != track.id {
            continue;
        }
        dec.decode(pkt.buf(), &mut out).expect("decode");
    }
    (out, dec.sample_rate, dec.channels)
}

/// SNR (dB) y amplitud de un seno de `hz` ajustado por mínimos cuadrados al canal izquierdo,
/// sobre el tramo [from, to) en frames.
fn tone_snr(samples: &[f32], channels: usize, rate: u32, hz: f64, from: usize, to: usize) -> (f64, f64) {
    let (mut sc, mut ss, mut cc, mut ee) = (0.0f64, 0.0f64, 0.0f64, 0.0f64);
    for n in from..to {
        let t = 2.0 * std::f64::consts::PI * hz * n as f64 / rate as f64;
        let y = samples[n * channels] as f64;
        sc += y * t.sin();
        ss += y * t.cos();
        cc += t.sin() * t.sin();
        ee += y * y;
    }
    let cn = (to - from) as f64 / 2.0;
    let (a, b) = (sc / cc, ss / cn);
    let fit = (a * a + b * b) * 0.5;
    let total = ee / (to - from) as f64;
    let noise = (total - fit).max(1e-20);
    (10.0 * (fit / noise).log10(), (a * a + b * b).sqrt())
}

fn check(name: &str, samples: &[f32], rate: u32, ch: usize, min_snr: f64) {
    let frames = samples.len() / ch;
    let expected = rate as usize * SECS;
    eprintln!("{name}: {frames} frames a {rate} Hz, {ch} canales");
    assert!(
        (frames as i64 - expected as i64).abs() < rate as i64 / 4,
        "{name}: duración {frames} vs {expected}"
    );
    let (snr, amp) = tone_snr(samples, ch, rate, 1000.0, rate as usize / 2, rate as usize * 5 / 2);
    eprintln!("{name}: SNR del tono = {snr:.1} dB, amplitud = {amp:.4}");
    assert!(snr > min_snr, "{name}: SNR {snr:.1} dB < {min_snr}");
    assert!((amp - 0.0884).abs() < 0.006, "{name}: amplitud {amp}");
}

#[test]
fn flac_is_lossless_quality() {
    let p = make_file("t.flac", &["-c:a", "flac", "-sample_fmt", "s16"]);
    let (s, r, c) = decode_with_engine(&p, "audio/flac", true);
    // La fuente de 16 bits tiene un suelo de ~77 dB para un tono a -21 dBFS: 75 dB es decodificación sin pérdida.
    check("flac", &s, r, c, 70.0);
}

#[test]
fn mp3_decodes() {
    let p = make_file("t.mp3", &["-c:a", "libmp3lame", "-b:a", "192k"]);
    let (s, r, c) = decode_with_engine(&p, "audio/mpeg", false);
    check("mp3", &s, r, c, 35.0);
}

#[test]
fn aac_lc_decodes() {
    let p = make_file("t.m4a", &["-c:a", "aac", "-b:a", "128k"]);
    let (s, r, c) = decode_with_engine(&p, "audio/mp4a-latm", false);
    check("aac", &s, r, c, 30.0);
}

#[test]
fn opus_decodes_and_applies_preskip() {
    let p = make_file("t.opus", &["-c:a", "libopus", "-b:a", "160k", "-ar", "48000"]);
    let (s, r, c) = decode_with_engine(&p, "audio/opus", false);
    assert_eq!(r, 48_000);
    // El ogg->opus de Symphonia pasa OpusHead como extra_data.
    check("opus", &s, r, c, 30.0);
}

#[test]
fn unsupported_codecs_are_rejected_so_android_decodes_them() {
    assert!(Decoder::new("audio/vorbis", 44100, 2, &[]).is_err());
    assert!(Decoder::new("audio/ac3", 48000, 6, &[]).is_err());
    // HE-AAC (tipo de objeto 5) lo sigue decodificando Android.
    assert!(Decoder::new("audio/mp4a-latm", 44100, 2, &[vec![0x2B, 0x92, 0x08, 0x00]]).is_err());
}

/// Referencia: ffmpeg decodifica el mismo archivo a f32 estéreo.
fn ffmpeg_reference(path: &PathBuf, rate: u32) -> Vec<f32> {
    let out = Command::new("ffmpeg")
        .args(["-v", "error", "-i"])
        .arg(path)
        .args(["-f", "f32le", "-ac", "2", "-ar", &rate.to_string(), "-"])
        .output()
        .expect("ffmpeg");
    assert!(out.status.success());
    out.stdout.chunks_exact(4).map(|b| f32::from_le_bytes([b[0], b[1], b[2], b[3]])).collect()
}

/// Diferencia eficaz (dB respecto al nivel de la señal) tras alinear con el mejor desfase.
fn diff_db_best_lag(a: &[f32], b: &[f32], ch: usize) -> (f64, i64, f32) {
    let n = 40_000usize;
    let start = 20_000usize;
    let mut best = (f64::MAX, 0i64, 0f32);
    for lag in -3000i64..=3000 {
        let (mut e, mut p, mut maxd) = (0.0f64, 0.0f64, 0f32);
        for i in start..start + n {
            let j = i as i64 + lag;
            if j < 0 || (j as usize + 1) * 2 > b.len() {
                continue;
            }
            let x = a[i * ch];
            let y = b[j as usize * 2];
            e += ((x - y) as f64).powi(2);
            p += (y as f64).powi(2);
            maxd = maxd.max((x - y).abs());
        }
        let db = 10.0 * (e.max(1e-30) / p.max(1e-30)).log10();
        if db < best.0 {
            best = (db, lag, maxd);
        }
    }
    best
}

#[test]
fn flac_is_bit_exact_against_ffmpeg() {
    let p = make_file("ref.flac", &["-c:a", "flac", "-sample_fmt", "s16"]);
    let (s, r, c) = decode_with_engine(&p, "audio/flac", true);
    let reference = ffmpeg_reference(&p, r);
    assert_eq!(s.len() / c, reference.len() / 2, "misma cantidad de frames");
    let maxd = s.iter().zip(reference.iter().step_by(1)).enumerate().map(|(i, (a, _))| {
        let f = i / c;
        (a - reference[f * 2 + (i % c)]).abs()
    }).fold(0f32, f32::max);
    eprintln!("FLAC vs ffmpeg: diferencia máxima = {maxd:e}");
    assert!(maxd < 1.0 / 65536.0, "FLAC no es idéntico a la referencia: {maxd}");
}

#[test]
fn lossy_codecs_match_ffmpeg_reference() {
    for (name, mime, args) in [
        ("cmp.m4a", "audio/mp4a-latm", vec!["-c:a", "aac", "-b:a", "128k"]),
        ("cmp.mp3", "audio/mpeg", vec!["-c:a", "libmp3lame", "-b:a", "192k"]),
        ("cmp.opus", "audio/opus", vec!["-c:a", "libopus", "-b:a", "160k", "-ar", "48000"]),
    ] {
        let p = make_file(name, &args);
        let (s, r, c) = decode_with_engine(&p, mime, false);
        let reference = ffmpeg_reference(&p, r);
        let (db, lag, maxd) = diff_db_best_lag(&s, &reference, c);
        eprintln!("{name}: diferencia con ffmpeg = {db:.1} dB (desfase {lag} frames, máx {maxd:e})");
        assert!(db < -60.0, "{name}: se aleja de la referencia ({db:.1} dB)");
    }
}
