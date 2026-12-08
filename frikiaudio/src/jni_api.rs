//! Puente JNI hacia `com.frikimusic.player.rust.RustAudioNative`.
//!
//! Ninguna función lanza excepciones ni deja escapar un pánico: los errores se devuelven como
//! códigos (0 / negativo / false) y el lado Kotlin decide si cae al reproductor estándar.

use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::{Arc, Mutex, Once};

use jni::objects::{JByteArray, JByteBuffer, JClass, JObjectArray, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;

use crate::codec::Decoder;
use crate::engine::{Engine, Shared};

static INIT: Once = Once::new();

fn init_logging() {
    INIT.call_once(|| {
        #[cfg(target_os = "android")]
        android_logger::init_once(
            android_logger::Config::default().with_max_level(log::LevelFilter::Info).with_tag("FrikiAudio"),
        );
    });
}

fn guard<T>(default: T, f: impl FnOnce() -> T) -> T {
    catch_unwind(AssertUnwindSafe(f)).unwrap_or_else(|_| {
        log::error!("pánico capturado en el motor de audio");
        default
    })
}

struct DecHandle {
    dec: Mutex<Decoder>,
    out: Mutex<Vec<f32>>,
}

struct EngHandle {
    eng: Mutex<Engine>,
    shared: Arc<Shared>,
    scratch: Mutex<Vec<f32>>,
    last_error: Mutex<String>,
}

unsafe fn dec<'a>(h: jlong) -> Option<&'a DecHandle> {
    (h as *const DecHandle).as_ref()
}

unsafe fn eng<'a>(h: jlong) -> Option<&'a EngHandle> {
    (h as *const EngHandle).as_ref()
}

fn new_string(env: &mut JNIEnv, s: &str) -> jstring {
    env.new_string(s).map(|j| j.into_raw()).unwrap_or(std::ptr::null_mut())
}

// ───────────────────────────── versión ─────────────────────────────

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_nativeVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    new_string(&mut env, concat!("frikiaudio ", env!("CARGO_PKG_VERSION")))
}

// ─────────────────────────── decodificador ─────────────────────────

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderCreate(
    mut env: JNIEnv,
    _class: JClass,
    mime: JString,
    sample_rate: jint,
    channels: jint,
    init_data: JObjectArray,
) -> jlong {
    init_logging();
    let mime: String = match env.get_string(&mime) {
        Ok(s) => s.into(),
        Err(_) => return 0,
    };
    let mut init: Vec<Vec<u8>> = Vec::new();
    if !init_data.is_null() {
        let n = env.get_array_length(&init_data).unwrap_or(0);
        for i in 0..n {
            let obj = match env.get_object_array_element(&init_data, i) {
                Ok(o) => o,
                Err(_) => return 0,
            };
            let arr = JByteArray::from(obj);
            match env.convert_byte_array(&arr) {
                Ok(b) => init.push(b),
                Err(_) => return 0,
            }
        }
    }
    guard(0, || match Decoder::new(&mime, sample_rate.max(0) as u32, channels.max(0) as u32, &init) {
        Ok(d) => Box::into_raw(Box::new(DecHandle { dec: Mutex::new(d), out: Mutex::new(Vec::new()) })) as jlong,
        Err(e) => {
            log::info!("decodificador Rust no disponible para {mime}: {e}");
            0
        }
    })
}

/// Decodifica un paquete. Devuelve los bytes de salida disponibles (f32) o un valor negativo si falla.
#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderDecode(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    input: JByteBuffer,
    size: jint,
) -> jint {
    let Some(h) = (unsafe { dec(handle) }) else { return -1 };
    let Ok(addr) = env.get_direct_buffer_address(&input) else { return -2 };
    if addr.is_null() || size < 0 {
        return -2;
    }
    let packet = unsafe { std::slice::from_raw_parts(addr as *const u8, size as usize) };
    guard(-3, || {
        let mut out = h.out.lock().unwrap();
        out.clear();
        match h.dec.lock().unwrap().decode(packet, &mut out) {
            Ok(()) => (out.len() * 4) as jint,
            Err(e) => {
                log::warn!("error de decodificación: {e}");
                -4
            }
        }
    })
}

/// Copia al buffer directo `output` lo decodificado por la última llamada a `decoderDecode`.
#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderRead(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    output: JByteBuffer,
    capacity: jint,
) -> jint {
    let Some(h) = (unsafe { dec(handle) }) else { return -1 };
    let Ok(addr) = env.get_direct_buffer_address(&output) else { return -2 };
    if addr.is_null() || capacity < 0 {
        return -2;
    }
    guard(-3, || {
        let out = h.out.lock().unwrap();
        let bytes = out.len() * 4;
        if bytes > capacity as usize {
            return -5;
        }
        let dst = unsafe { std::slice::from_raw_parts_mut(addr, bytes) };
        for (i, v) in out.iter().enumerate() {
            dst[i * 4..i * 4 + 4].copy_from_slice(&v.to_le_bytes());
        }
        bytes as jint
    })
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderReset(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    skip_frames: jint,
) {
    if let Some(h) = unsafe { dec(handle) } {
        guard((), || h.dec.lock().unwrap().reset(skip_frames.max(0) as usize));
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderSampleRate(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jint {
    unsafe { dec(handle) }.map(|h| h.dec.lock().unwrap().sample_rate as jint).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderChannels(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jint {
    unsafe { dec(handle) }.map(|h| h.dec.lock().unwrap().channels as jint).unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderName(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let name = unsafe { dec(handle) }.map(|h| h.dec.lock().unwrap().name).unwrap_or("frikiaudio");
    new_string(&mut env, name)
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_decoderClose(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        guard((), || drop(unsafe { Box::from_raw(handle as *mut DecHandle) }));
    }
}

// ───────────────────────────── salida ──────────────────────────────

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineCreate(
    _env: JNIEnv,
    _class: JClass,
    usage: jint,
    content_type: jint,
) -> jlong {
    init_logging();
    guard(0, || {
        let e = Engine::new(usage, content_type);
        let shared = e.shared.clone();
        Box::into_raw(Box::new(EngHandle {
            eng: Mutex::new(e),
            shared,
            scratch: Mutex::new(Vec::new()),
            last_error: Mutex::new(String::new()),
        })) as jlong
    })
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineConfigure(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    sample_rate: jint,
    channels: jint,
    trim_start: jint,
    trim_end: jint,
) -> jboolean {
    let Some(h) = (unsafe { eng(handle) }) else { return JNI_FALSE };
    guard(JNI_FALSE, || {
        let r = h.eng.lock().unwrap().configure(
            sample_rate.max(0) as u32,
            channels.max(0) as usize,
            trim_start.max(0) as usize,
            trim_end.max(0) as usize,
        );
        match r {
            Ok(()) => JNI_TRUE,
            Err(e) => {
                log::error!("configure: {e}");
                *h.last_error.lock().unwrap() = e;
                JNI_FALSE
            }
        }
    })
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineLastError(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let msg = unsafe { eng(handle) }.map(|h| h.last_error.lock().unwrap().clone()).unwrap_or_default();
    new_string(&mut env, &msg)
}

/// Encola PCM. `encoding`: 2 = PCM 16 bits, 4 = PCM float. Devuelve los bytes consumidos
/// (todos o ninguno) o un valor negativo si hay un error.
#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineWrite(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
    buffer: JByteBuffer,
    offset: jint,
    size: jint,
    encoding: jint,
    pts_us: jlong,
) -> jint {
    let Some(h) = (unsafe { eng(handle) }) else { return -1 };
    let Ok(addr) = env.get_direct_buffer_address(&buffer) else { return -2 };
    if addr.is_null() || offset < 0 || size < 0 {
        return -2;
    }
    let bytes = unsafe { std::slice::from_raw_parts(addr.add(offset as usize) as *const u8, size as usize) };
    guard(-3, || {
        let mut scratch = h.scratch.lock().unwrap();
        scratch.clear();
        match encoding {
            2 => crate::convert::pcm16_to_f32(bytes, &mut scratch),
            4 => crate::convert::pcm_f32_from_bytes(bytes, &mut scratch),
            _ => return -6,
        }
        let r = h.eng.lock().unwrap().write(&scratch, pts_us);
        match r {
            Ok(true) => size,
            Ok(false) => 0,
            Err(e) => {
                log::error!("write: {e}");
                *h.last_error.lock().unwrap() = e;
                -4
            }
        }
    })
}

macro_rules! simple_engine_call {
    ($name:ident, $body:expr) => {
        #[no_mangle]
        pub extern "system" fn $name(_env: JNIEnv, _class: JClass, handle: jlong) {
            if let Some(h) = unsafe { eng(handle) } {
                guard((), || {
                    let mut e = h.eng.lock().unwrap();
                    let f: fn(&mut Engine) = $body;
                    f(&mut e);
                });
            }
        }
    };
}

simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_enginePause, |e| e.pause());
simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_engineDiscontinuity, |e| e.mark_discontinuity());
simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_engineFlush, |e| e.flush());
simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_engineReset, |e| e.reset());
simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_enginePlay, |e| {
    if let Err(err) = e.play() {
        log::error!("play: {err}");
    }
});
simple_engine_call!(Java_com_frikimusic_player_rust_RustAudioNative_engineFinish, |e| {
    if let Err(err) = e.finish() {
        log::error!("finish: {err}");
    }
});

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineIsEnded(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    match unsafe { eng(handle) } {
        Some(h) => guard(JNI_FALSE, || if h.eng.lock().unwrap().is_ended() { JNI_TRUE } else { JNI_FALSE }),
        None => JNI_TRUE,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineHasPendingData(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jboolean {
    match unsafe { eng(handle) } {
        Some(h) => guard(JNI_FALSE, || if h.eng.lock().unwrap().has_pending_data() { JNI_TRUE } else { JNI_FALSE }),
        None => JNI_FALSE,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_enginePositionUs(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jlong {
    match unsafe { eng(handle) } {
        Some(h) => guard(crate::engine::POSITION_NOT_SET, || h.eng.lock().unwrap().position_us()),
        None => crate::engine::POSITION_NOT_SET,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineSetVolume(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    volume: jfloat,
) {
    if let Some(h) = unsafe { eng(handle) } {
        h.shared.set_volume(volume);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineSetBoostDb(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
    db: jfloat,
) {
    if let Some(h) = unsafe { eng(handle) } {
        h.shared.set_boost_db(db);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineInfo(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let s = unsafe { eng(handle) }.map(|h| h.eng.lock().unwrap().info()).unwrap_or_default();
    new_string(&mut env, &s)
}

#[no_mangle]
pub extern "system" fn Java_com_frikimusic_player_rust_RustAudioNative_engineRelease(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        guard((), || drop(unsafe { Box::from_raw(handle as *mut EngHandle) }));
    }
}
