//! Conversión de formatos de PCM que llegan de ExoPlayer y mezcla de canales a estéreo.

/// PCM de 16 bits little-endian a f32 en [-1, 1).
pub fn pcm16_to_f32(src: &[u8], dst: &mut Vec<f32>) {
    dst.reserve(src.len() / 2);
    for c in src.chunks_exact(2) {
        dst.push(i16::from_le_bytes([c[0], c[1]]) as f32 / 32768.0);
    }
}

/// PCM f32 little-endian a f32.
pub fn pcm_f32_from_bytes(src: &[u8], dst: &mut Vec<f32>) {
    dst.reserve(src.len() / 4);
    for c in src.chunks_exact(4) {
        dst.push(f32::from_le_bytes([c[0], c[1], c[2], c[3]]));
    }
}

/// Convierte audio intercalado de `ch` canales a estéreo intercalado (añade al final de `dst`).
pub fn to_stereo(src: &[f32], ch: usize, dst: &mut Vec<f32>) {
    match ch {
        0 => {}
        1 => {
            dst.reserve(src.len() * 2);
            for &s in src {
                dst.push(s);
                dst.push(s);
            }
        }
        2 => dst.extend_from_slice(src),
        _ => {
            const C: f32 = 0.707_106_8;
            dst.reserve(src.len() / ch * 2);
            for f in src.chunks_exact(ch) {
                // Orden de Android: FL, FR, FC, LFE, BL, BR, (SL, SR)
                let (l, r) = match ch {
                    3 => ((f[0] + C * f[2]) / (1.0 + C), (f[1] + C * f[2]) / (1.0 + C)),
                    4 => ((f[0] + C * f[2]) / (1.0 + C), (f[1] + C * f[3]) / (1.0 + C)),
                    6 => (
                        (f[0] + C * f[2] + C * f[4]) / (1.0 + 2.0 * C),
                        (f[1] + C * f[2] + C * f[5]) / (1.0 + 2.0 * C),
                    ),
                    _ => {
                        let (mut l, mut r) = (0.0, 0.0);
                        for (i, v) in f.iter().enumerate() {
                            if i % 2 == 0 {
                                l += v;
                            } else {
                                r += v;
                            }
                        }
                        let k = 2.0 / ch as f32;
                        (l * k, r * k)
                    }
                };
                dst.push(l);
                dst.push(r);
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pcm16_roundtrip_values() {
        let mut out = Vec::new();
        pcm16_to_f32(&[0x00, 0x80, 0xff, 0x7f, 0x00, 0x00], &mut out);
        assert_eq!(out, vec![-1.0, 32767.0 / 32768.0, 0.0]);
    }

    #[test]
    fn mono_is_duplicated() {
        let mut o = Vec::new();
        to_stereo(&[0.5, -0.25], 1, &mut o);
        assert_eq!(o, vec![0.5, 0.5, -0.25, -0.25]);
    }

    #[test]
    fn stereo_is_untouched() {
        let mut o = Vec::new();
        to_stereo(&[0.1, 0.2, 0.3, 0.4], 2, &mut o);
        assert_eq!(o, vec![0.1, 0.2, 0.3, 0.4]);
    }

    #[test]
    fn surround_downmix_never_exceeds_input_peak() {
        let mut o = Vec::new();
        to_stereo(&[1.0; 6], 6, &mut o);
        assert!(o.iter().all(|v| *v <= 1.0 + 1e-6));
    }
}
