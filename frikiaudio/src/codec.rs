//! Decodificadores: Opus (libopus en Rust) y AAC-LC / MP3 / FLAC (Symphonia).
//! Entrada: paquetes comprimidos tal como los entrega ExoPlayer. Salida: f32 intercalado.

use symphonia_core::audio::SampleBuffer;
use symphonia_core::codecs::{
    CodecParameters, Decoder as SymDecoder, DecoderOptions, CODEC_TYPE_AAC, CODEC_TYPE_FLAC,
    CODEC_TYPE_MP3,
};
use symphonia_core::formats::Packet;

use unsafe_libopus::{
    opus_decode_float, opus_decoder_create, opus_decoder_ctl, opus_decoder_destroy, OpusDecoder,
    OPUS_RESET_STATE,
};

const OPUS_MAX_FRAME: usize = 5760; // 120 ms a 48 kHz

enum Inner {
    Opus(OpusDec),
    Sym(SymDec),
}

struct OpusDec {
    st: *mut OpusDecoder,
    channels: usize,
    gain: f32,
}

// El decodificador de Opus solo se usa desde un hilo a la vez (lo protege el Mutex del llamador).
unsafe impl Send for OpusDec {}

impl Drop for OpusDec {
    fn drop(&mut self) {
        unsafe { opus_decoder_destroy(self.st) }
    }
}

struct SymDec {
    dec: Box<dyn SymDecoder>,
    track_id: u32,
    buf: Option<SampleBuffer<f32>>,
    ts: u64,
}

pub struct Decoder {
    inner: Inner,
    pub sample_rate: u32,
    pub channels: usize,
    skip_frames: usize,
    pub name: &'static str,
}

/// Tipo de objeto de audio de un AudioSpecificConfig (2 = AAC-LC).
fn aac_object_type(asc: &[u8]) -> Option<u8> {
    let b = *asc.first()?;
    let aot = b >> 3;
    if aot == 31 {
        let b2 = *asc.get(1)?;
        Some(32 + (((b & 0x07) << 3) | (b2 >> 5)))
    } else {
        Some(aot)
    }
}

impl Decoder {
    /// Devuelve `Err` si el formato no está soportado; el llamador cae entonces al decodificador de Android.
    pub fn new(mime: &str, sample_rate: u32, channels: u32, init: &[Vec<u8>]) -> Result<Self, String> {
        let m = mime.to_ascii_lowercase();
        match m.as_str() {
            "audio/opus" => Self::new_opus(init),
            "audio/mp4a-latm" => Self::new_aac(sample_rate, channels, init),
            "audio/mpeg" => Self::new_sym(CODEC_TYPE_MP3, "frikiaudio-mp3", sample_rate, channels, None),
            "audio/flac" => {
                let blob = init.first().ok_or("FLAC sin datos de inicialización")?;
                if blob.len() < 34 {
                    return Err("STREAMINFO de FLAC incompleto".into());
                }
                let info = blob[blob.len() - 34..].to_vec();
                Self::new_sym(CODEC_TYPE_FLAC, "frikiaudio-flac", sample_rate, channels, Some(info))
            }
            other => Err(format!("códec no soportado por el motor Rust: {other}")),
        }
    }

    fn new_opus(init: &[Vec<u8>]) -> Result<Self, String> {
        let head = init.first().ok_or("Opus sin cabecera")?;
        if head.len() < 19 || &head[..8] != b"OpusHead" {
            return Err("cabecera Opus inválida".into());
        }
        let channels = head[9] as usize;
        if !(1..=2).contains(&channels) || head[18] != 0 {
            return Err("Opus con más de 2 canales: lo decodifica Android".into());
        }
        let gain_q8 = i16::from_le_bytes([head[16], head[17]]) as f32;
        let gain = 10f32.powf(gain_q8 / (20.0 * 256.0));
        let mut err = 0i32;
        let st = unsafe { opus_decoder_create(48_000, channels as i32, &mut err) };
        if st.is_null() || err != 0 {
            return Err(format!("no se pudo crear el decodificador Opus ({err})"));
        }
        let pre_skip = u16::from_le_bytes([head[10], head[11]]) as usize;
        Ok(Decoder {
            inner: Inner::Opus(OpusDec { st, channels, gain }),
            sample_rate: 48_000,
            channels,
            skip_frames: pre_skip,
            name: "frikiaudio-opus",
        })
    }

    fn new_aac(sample_rate: u32, channels: u32, init: &[Vec<u8>]) -> Result<Self, String> {
        let asc = init.first().ok_or("AAC sin AudioSpecificConfig")?;
        match aac_object_type(asc) {
            Some(2) => {}
            other => return Err(format!("AAC no LC (tipo {other:?}): lo decodifica Android")),
        }
        Self::new_sym(CODEC_TYPE_AAC, "frikiaudio-aac", sample_rate, channels, Some(asc.clone()))
    }

    fn new_sym(
        codec: symphonia_core::codecs::CodecType,
        name: &'static str,
        sample_rate: u32,
        channels: u32,
        extra: Option<Vec<u8>>,
    ) -> Result<Self, String> {
        let mut p = CodecParameters::new();
        p.for_codec(codec);
        if sample_rate > 0 {
            p.with_sample_rate(sample_rate);
        }
        if let Some(e) = extra {
            p.with_extra_data(e.into_boxed_slice());
        }
        let opts = DecoderOptions::default();
        let dec: Box<dyn SymDecoder> = match codec {
            CODEC_TYPE_AAC => Box::new(
                symphonia_codec_aac::AacDecoder::try_new(&p, &opts).map_err(|e| format!("AAC: {e}"))?,
            ),
            CODEC_TYPE_MP3 => Box::new(
                symphonia_bundle_mp3::MpaDecoder::try_new(&p, &opts).map_err(|e| format!("MP3: {e}"))?,
            ),
            CODEC_TYPE_FLAC => Box::new(
                symphonia_bundle_flac::FlacDecoder::try_new(&p, &opts).map_err(|e| format!("FLAC: {e}"))?,
            ),
            _ => return Err("códec desconocido".into()),
        };
        Ok(Decoder {
            inner: Inner::Sym(SymDec { dec, track_id: 0, buf: None, ts: 0 }),
            sample_rate,
            channels: channels as usize,
            skip_frames: 0,
            name,
        })
    }

    /// Decodifica un paquete y añade las muestras f32 intercaladas al final de `out`.
    pub fn decode(&mut self, packet: &[u8], out: &mut Vec<f32>) -> Result<(), String> {
        let start = out.len();
        match &mut self.inner {
            Inner::Opus(o) => {
                let mut tmp = vec![0f32; OPUS_MAX_FRAME * o.channels];
                let n = unsafe {
                    opus_decode_float(
                        o.st,
                        packet.as_ptr(),
                        packet.len() as i32,
                        tmp.as_mut_ptr(),
                        OPUS_MAX_FRAME as i32,
                        0,
                    )
                };
                if n < 0 {
                    return Err(format!("error de Opus {n}"));
                }
                let samples = n as usize * o.channels;
                if (o.gain - 1.0).abs() > 1e-6 {
                    for v in &mut tmp[..samples] {
                        *v *= o.gain;
                    }
                }
                out.extend_from_slice(&tmp[..samples]);
            }
            Inner::Sym(s) => {
                let pkt = Packet::new_from_slice(s.track_id, s.ts, 0, packet);
                let decoded = s.dec.decode(&pkt).map_err(|e| format!("decodificación: {e}"))?;
                let spec = *decoded.spec();
                let frames = decoded.frames();
                s.ts += frames as u64;
                self.sample_rate = spec.rate;
                self.channels = spec.channels.count();
                let needed = frames * self.channels;
                let realloc = match &s.buf {
                    Some(b) => b.capacity() < needed,
                    None => true,
                };
                if realloc {
                    s.buf = Some(SampleBuffer::<f32>::new(frames as u64, spec));
                }
                let buf = s.buf.as_mut().unwrap();
                buf.copy_interleaved_ref(decoded);
                out.extend_from_slice(buf.samples());
            }
        }
        // Descarte inicial (pre-skip de Opus o pre-roll tras un salto).
        if self.skip_frames > 0 {
            let produced = (out.len() - start) / self.channels.max(1);
            let drop = produced.min(self.skip_frames);
            out.drain(start..start + drop * self.channels);
            self.skip_frames -= drop;
        }
        Ok(())
    }

    /// Tras un salto en la pista. `skip_frames` son los frames de salida a descartar al reanudar.
    pub fn reset(&mut self, skip_frames: usize) {
        match &mut self.inner {
            Inner::Opus(o) => unsafe {
                opus_decoder_ctl!(o.st, OPUS_RESET_STATE);
            },
            Inner::Sym(s) => s.dec.reset(),
        }
        self.skip_frames = skip_frames;
    }
}
