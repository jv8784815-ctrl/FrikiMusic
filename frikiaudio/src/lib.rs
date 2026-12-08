//! frikiaudio: motor de audio de alta calidad de FrikiMusic.
//!
//! ExoPlayer sigue gestionando la red, la caché, HLS y la sesión multimedia, pero el audio comprimido
//! se decodifica aquí (Opus, AAC-LC, MP3, FLAC), se remuestrea con filtro sinc a la frecuencia nativa
//! del dispositivo y sale por un flujo f32 de AAudio propio, sin pasar por AudioTrack ni MediaCodec.

pub mod codec;
pub mod convert;
pub mod engine;
pub mod jni_api;
pub mod output;
pub mod resample;
pub mod ring;
