//! Remuestreo de calidad alta (sinc con ventana Blackman-Harris) en streaming, solo estéreo.

use rubato::{
    Resampler, SincFixedIn, SincInterpolationParameters, SincInterpolationType, WindowFunction,
};

const CHUNK: usize = 1024;

pub struct StreamResampler {
    inner: SincFixedIn<f32>,
    pending: [Vec<f32>; 2],
    pub ratio: f64,
}

impl StreamResampler {
    pub fn new(in_rate: u32, out_rate: u32) -> Result<Self, String> {
        let ratio = out_rate as f64 / in_rate as f64;
        let params = SincInterpolationParameters {
            sinc_len: 256,
            f_cutoff: 0.95,
            oversampling_factor: 256,
            interpolation: SincInterpolationType::Linear,
            window: WindowFunction::BlackmanHarris2,
        };
        let inner = SincFixedIn::<f32>::new(ratio, 1.0, params, CHUNK, 2)
            .map_err(|e| format!("remuestreador: {e}"))?;
        Ok(StreamResampler { inner, pending: [Vec::new(), Vec::new()], ratio })
    }

    /// Cota superior de cuántos frames de salida puede producir `push` con `in_frames` de entrada.
    pub fn max_output_for(&self, in_frames: usize) -> usize {
        let chunks = (self.pending[0].len() + in_frames) / CHUNK + 1;
        (chunks as f64 * (CHUNK as f64 * self.ratio + 2.0)).ceil() as usize
    }

    /// Entrada y salida estéreo intercaladas. Añade la salida al final de `out`.
    pub fn push(&mut self, interleaved: &[f32], out: &mut Vec<f32>) -> Result<(), String> {
        for f in interleaved.chunks_exact(2) {
            self.pending[0].push(f[0]);
            self.pending[1].push(f[1]);
        }
        loop {
            let need = self.inner.input_frames_next();
            if self.pending[0].len() < need {
                return Ok(());
            }
            let chunk = [&self.pending[0][..need], &self.pending[1][..need]];
            let res = self.inner.process(&chunk, None).map_err(|e| format!("remuestreo: {e}"))?;
            for i in 0..res[0].len() {
                out.push(res[0][i]);
                out.push(res[1][i]);
            }
            self.pending[0].drain(..need);
            self.pending[1].drain(..need);
        }
    }

    /// Vacía lo que queda en el remuestreador al final de la pista.
    pub fn finish(&mut self, out: &mut Vec<f32>) -> Result<(), String> {
        if self.pending[0].is_empty() {
            return Ok(());
        }
        let chunk = [&self.pending[0][..], &self.pending[1][..]];
        let res = self
            .inner
            .process_partial(Some(&chunk), None)
            .map_err(|e| format!("remuestreo: {e}"))?;
        for i in 0..res[0].len() {
            out.push(res[0][i]);
            out.push(res[1][i]);
        }
        self.pending[0].clear();
        self.pending[1].clear();
        Ok(())
    }

    pub fn reset(&mut self) {
        self.inner.reset();
        self.pending[0].clear();
        self.pending[1].clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sine(rate: u32, hz: f64, frames: usize, amp: f32) -> Vec<f32> {
        let mut v = Vec::with_capacity(frames * 2);
        for n in 0..frames {
            let s = (2.0 * std::f64::consts::PI * hz * n as f64 / rate as f64).sin() as f32 * amp;
            v.push(s);
            v.push(s);
        }
        v
    }

    #[test]
    fn upsample_44k1_to_48k_keeps_tone_clean() {
        let mut rs = StreamResampler::new(44_100, 48_000).unwrap();
        let input = sine(44_100, 1000.0, 44_100, 0.5);
        let mut out = Vec::new();
        for c in input.chunks(2 * 700) {
            rs.push(c, &mut out).unwrap();
        }
        rs.finish(&mut out).unwrap();
        let frames = out.len() / 2;
        assert!((frames as i64 - 48_000).abs() < 1200, "frames={frames}");

        // Ajuste por mínimos cuadrados de un seno de 1 kHz sobre un tramo estable.
        let (a, b) = (8000usize, 8000usize + 24_000); // 500 ciclos exactos
        let (mut sc, mut ss, mut cc, mut sn, mut cn, mut ee) = (0.0f64, 0.0, 0.0, 0.0, 0.0, 0.0);
        for n in a..b {
            let t = 2.0 * std::f64::consts::PI * 1000.0 * n as f64 / 48_000.0;
            let y = out[n * 2] as f64;
            sc += y * t.sin();
            ss += y * t.cos();
            cc += t.sin() * t.sin();
            sn += t.cos() * t.cos();
            cn += t.sin() * t.cos();
            ee += y * y;
        }
        let _ = cn;
        let amp_s = sc / cc;
        let amp_c = ss / sn;
        let fit_power = (amp_s * amp_s + amp_c * amp_c) * 0.5;
        let total_power = ee / (b - a) as f64;
        let noise = (total_power - fit_power).max(1e-20);
        let snr_db = 10.0 * (fit_power / noise).log10();
        eprintln!("SNR remuestreo 44.1k->48k = {snr_db:.1} dB, amplitud = {:.4}", (amp_s * amp_s + amp_c * amp_c).sqrt());
        assert!(snr_db > 90.0, "SNR demasiado baja: {snr_db}");
        assert!(((amp_s * amp_s + amp_c * amp_c).sqrt() - 0.5).abs() < 0.002);
    }
}
