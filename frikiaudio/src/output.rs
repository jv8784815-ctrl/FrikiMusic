//! Salida de audio. En Android usa Oboe (AAudio) con un flujo f32 estéreo propio;
//! en el resto de plataformas es un simulacro sin dispositivo para poder probar el motor.

#[cfg(target_os = "android")]
mod imp {
    use std::sync::Arc;
    use std::time::Duration;

    use oboe::{
        AudioOutputCallback, AudioOutputStream, AudioOutputStreamSafe, AudioStream, AudioStreamAsync,
        AudioStreamBase, AudioStreamBuilder, AudioStreamSafe, ContentType, DataCallbackResult, Error,
        Output as OboeOutput, PerformanceMode, SharingMode, Stereo, StreamState, Usage,
    };

    use crate::engine::{Renderer, Shared};

    const MAX_CHUNK_FRAMES: usize = 8192;

    struct Callback {
        renderer: Renderer,
        scratch: Vec<f32>,
    }

    impl AudioOutputCallback for Callback {
        type FrameType = (f32, Stereo);

        fn on_audio_ready(
            &mut self,
            _stream: &mut dyn AudioOutputStreamSafe,
            frames: &mut [(f32, f32)],
        ) -> DataCallbackResult {
            let mut done = 0;
            while done < frames.len() {
                let n = (frames.len() - done).min(MAX_CHUNK_FRAMES);
                self.renderer.render(&mut self.scratch[..n * 2]);
                for i in 0..n {
                    frames[done + i] = (self.scratch[i * 2], self.scratch[i * 2 + 1]);
                }
                done += n;
            }
            DataCallbackResult::Continue
        }

        fn on_error_after_close(&mut self, _stream: &mut dyn AudioOutputStreamSafe, error: Error) {
            log::warn!("flujo de audio cerrado por error: {error:?}");
            self.renderer.shared().needs_reopen.store(true, std::sync::atomic::Ordering::Release);
        }
    }

    pub struct Output {
        stream: AudioStreamAsync<OboeOutput, Callback>,
        rate: u32,
    }

    // El flujo solo se toca desde el hilo de reproducción, serializado por el Mutex del motor.
    unsafe impl Send for Output {}

    fn usage_of(v: i32) -> Usage {
        match v {
            14 => Usage::Game,
            _ => Usage::Media,
        }
    }

    fn content_of(v: i32) -> ContentType {
        match v {
            1 => ContentType::Speech,
            3 => ContentType::Movie,
            _ => ContentType::Music,
        }
    }

    impl Output {
        pub fn open(shared: Arc<Shared>, usage: i32, content_type: i32) -> Result<Output, String> {
            let cb = Callback {
                renderer: Renderer::new(shared),
                scratch: vec![0.0; MAX_CHUNK_FRAMES * 2],
            };
            // Sin fijar la frecuencia: se abre a la nativa del dispositivo y el remuestreo lo hacemos
            // nosotros, así el mezclador de Android no vuelve a remuestrear.
            let stream = AudioStreamBuilder::default()
                .set_performance_mode(PerformanceMode::PowerSaving)
                .set_sharing_mode(SharingMode::Shared)
                .set_usage(usage_of(usage))
                .set_content_type(content_of(content_type))
                .set_format::<f32>()
                .set_channel_count::<Stereo>()
                .set_callback(cb)
                .open_stream()
                .map_err(|e| format!("no se pudo abrir la salida de audio: {e:?}"))?;
            let rate = stream.get_sample_rate().max(8000) as u32;
            Ok(Output { stream, rate })
        }

        pub fn sample_rate(&self) -> u32 {
            self.rate
        }

        pub fn start(&mut self) -> bool {
            match self.stream.get_state() {
                StreamState::Started | StreamState::Starting => true,
                _ => self.stream.request_start().is_ok(),
            }
        }

        pub fn pause(&mut self) {
            if matches!(self.stream.get_state(), StreamState::Started | StreamState::Starting) {
                let _ = self.stream.pause_with_timeout(Duration::from_millis(100).as_nanos() as i64);
            }
        }

        /// Tira el audio que ya estaba dentro del dispositivo (para que un salto no deje restos).
        pub fn flush_device(&mut self, restart: bool) {
            self.pause();
            let _ = self.stream.flush_with_timeout(Duration::from_millis(100).as_nanos() as i64);
            if restart {
                let _ = self.stream.request_start();
            }
        }

        pub fn latency_frames(&mut self) -> u32 {
            match self.stream.calculate_latency_millis() {
                Ok(ms) if ms.is_finite() && ms >= 0.0 => (ms * self.rate as f64 / 1000.0) as u32,
                _ => 0,
            }
        }

        pub fn describe(&self) -> String {
            format!(
                "{:?} · {} kHz · float32 · {:?}",
                self.stream.get_audio_api(),
                self.rate as f64 / 1000.0,
                self.stream.get_sharing_mode()
            )
        }
    }

    impl Drop for Output {
        fn drop(&mut self) {
            let _ = self.stream.stop_with_timeout(Duration::from_millis(100).as_nanos() as i64);
            let _ = self.stream.close();
        }
    }
}

#[cfg(not(target_os = "android"))]
mod imp {
    use std::sync::Arc;

    use crate::engine::Shared;

    pub struct Output {
        rate: u32,
    }

    impl Output {
        pub fn open(_shared: Arc<Shared>, _usage: i32, _content_type: i32) -> Result<Output, String> {
            let rate = std::env::var("FRIKIAUDIO_TEST_RATE").ok().and_then(|v| v.parse().ok()).unwrap_or(48_000);
            Ok(Output { rate })
        }
        pub fn sample_rate(&self) -> u32 {
            self.rate
        }
        pub fn start(&mut self) -> bool {
            true
        }
        pub fn pause(&mut self) {}
        pub fn flush_device(&mut self, _restart: bool) {}
        pub fn latency_frames(&mut self) -> u32 {
            0
        }
        pub fn describe(&self) -> String {
            format!("simulado · {} kHz · float32", self.rate as f64 / 1000.0)
        }
    }
}

pub use imp::Output;
