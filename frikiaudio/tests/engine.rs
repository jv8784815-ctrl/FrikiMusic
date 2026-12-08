use frikiaudio::engine::{Engine, Renderer, POSITION_NOT_SET};

fn sine_stereo(rate: u32, hz: f64, frames: usize, amp: f32, offset: usize) -> Vec<f32> {
    let mut v = Vec::with_capacity(frames * 2);
    for n in offset..offset + frames {
        let s = (2.0 * std::f64::consts::PI * hz * n as f64 / rate as f64).sin() as f32 * amp;
        v.push(s);
        v.push(s);
    }
    v
}

fn setup(in_rate: u32) -> (Engine, Renderer) {
    let mut e = Engine::new(1, 2);
    e.configure(in_rate, 2, 0, 0).unwrap();
    let r = Renderer::new(e.shared.clone());
    (e, r)
}

#[test]
fn same_rate_passes_samples_bit_exact_at_unity_volume() {
    let (mut e, mut r) = setup(48_000);
    let input = sine_stereo(48_000, 997.0, 4800, 0.7, 0);
    assert!(e.write(&input, 0).unwrap());
    e.play().unwrap();
    let mut out = vec![0f32; input.len()];
    // El primer bloque trae la rampa de entrada (10 ms); se descarta y se compara el resto.
    r.render(&mut out[..2 * 960]);
    r.render(&mut out[2 * 960..]);
    assert_eq!(&out[2 * 960..], &input[2 * 960..], "las muestras deben salir idénticas");
}

#[test]
fn resampled_stream_has_right_length_and_position() {
    let (mut e, mut r) = setup(44_100);
    e.play().unwrap();
    let input = sine_stereo(44_100, 1000.0, 44_100, 0.5, 0);
    let mut produced = 0usize;
    let mut out = vec![0f32; 2 * 512];
    for chunk in input.chunks(2 * 1000) {
        while !e.write(chunk, 0).unwrap() {
            r.render(&mut out);
            produced += 512;
        }
    }
    e.finish().unwrap();
    // Drena todo.
    loop {
        r.render(&mut out);
        if e.shared.ring.len() == 0 {
            break;
        }
        produced += 512;
    }
    let frames = e.shared.frames_played.load(std::sync::atomic::Ordering::Relaxed) as usize;
    assert!((frames as i64 - 48_000).abs() < 1200, "frames de salida = {frames}");
    let pos = e.position_us();
    assert!(pos > 900_000 && pos < 1_100_000, "posición = {pos} µs");
    let _ = produced;
}

#[test]
fn position_follows_presentation_timestamps_and_flush() {
    let (mut e, mut r) = setup(48_000);
    assert_eq!(e.position_us(), POSITION_NOT_SET);
    e.play().unwrap();
    let chunk = sine_stereo(48_000, 440.0, 4800, 0.3, 0);
    assert!(e.write(&chunk, 5_000_000).unwrap());
    let mut out = vec![0f32; 2 * 4800];
    r.render(&mut out);
    let p = e.position_us();
    assert!((p - 5_100_000).abs() < 2_000, "posición tras 100 ms = {p}");

    // Salto: se descarta lo encolado y la posición se reancla a la nueva marca de tiempo.
    assert!(e.write(&chunk, 5_100_000).unwrap());
    e.flush();
    assert_eq!(e.position_us(), POSITION_NOT_SET);
    r.render(&mut out);
    assert!(out.iter().all(|v| *v == 0.0), "tras un salto no debe sonar lo anterior");
    assert!(e.write(&chunk, 60_000_000).unwrap());
    r.render(&mut out);
    let p = e.position_us();
    assert!((p - 60_100_000).abs() < 2_000, "posición tras el salto = {p}");
}

#[test]
fn position_does_not_advance_while_starving() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    assert!(e.write(&sine_stereo(48_000, 440.0, 480, 0.3, 0), 0).unwrap());
    let mut out = vec![0f32; 2 * 4800];
    r.render(&mut out); // 480 frames de audio y el resto de silencio por falta de datos
    let p1 = e.position_us();
    r.render(&mut out);
    r.render(&mut out);
    assert_eq!(e.position_us(), p1);
    assert!((p1 - 10_000).abs() < 100, "p1={p1}");
}

#[test]
fn backpressure_returns_false_when_full_and_true_after_draining() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    let chunk = sine_stereo(48_000, 440.0, 9600, 0.3, 0);
    let mut accepted = 0;
    while e.write(&chunk, 0).unwrap() {
        accepted += 1;
        assert!(accepted < 100);
    }
    assert!(accepted >= 4, "debe caber al menos ~0,8 s, cupo {accepted}");
    let mut out = vec![0f32; 2 * 9600];
    r.render(&mut out);
    assert!(e.write(&chunk, 0).unwrap());
}

#[test]
fn volume_changes_are_smoothed_and_scale_amplitude() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    e.shared.set_volume(0.5);
    let chunk = sine_stereo(48_000, 1000.0, 9600, 0.8, 0);
    assert!(e.write(&chunk, 0).unwrap());
    let mut out = vec![0f32; 2 * 9600];
    r.render(&mut out);
    let tail_peak = out[2 * 8000..].iter().fold(0f32, |m, v| m.max(v.abs()));
    assert!((tail_peak - 0.4).abs() < 0.01, "pico final = {tail_peak}");
    let head_peak = out[..2 * 20].iter().fold(0f32, |m, v| m.max(v.abs()));
    assert!(head_peak < 0.1, "el arranque debe ser suave, pico inicial = {head_peak}");
}

#[test]
fn boost_never_exceeds_full_scale() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    e.shared.set_boost_db(12.0);
    let chunk = sine_stereo(48_000, 1000.0, 9600, 0.9, 0);
    assert!(e.write(&chunk, 0).unwrap());
    let mut out = vec![0f32; 2 * 9600];
    r.render(&mut out);
    let peak = out.iter().fold(0f32, |m, v| m.max(v.abs()));
    assert!(peak <= 1.0, "pico = {peak}");
    assert!(peak > 0.95, "con +12 dB sobre 0,9 debe saturar suavemente cerca de 1: {peak}");
}

#[test]
fn pause_fades_out_and_then_is_silent() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    assert!(e.write(&sine_stereo(48_000, 1000.0, 24_000, 0.5, 0), 0).unwrap());
    let mut out = vec![0f32; 2 * 4800];
    r.render(&mut out);
    e.pause();
    let before = e.shared.ring.len();
    r.render(&mut out); // fundido de salida de ~10 ms y luego silencio
    let tail = &out[2 * 600..];
    assert!(tail.iter().all(|v| *v == 0.0), "tras el fundido debe haber silencio");
    let consumed = before - e.shared.ring.len();
    assert!(consumed <= 2 * 1000, "al pausar solo se consume el fundido, consumió {consumed}");
    let p = e.position_us();
    r.render(&mut out);
    assert_eq!(e.position_us(), p, "en pausa la posición no avanza");
}

#[test]
fn encoder_delay_and_padding_are_trimmed() {
    let mut e = Engine::new(1, 2);
    e.configure(48_000, 2, 100, 50).unwrap();
    let mut r = Renderer::new(e.shared.clone());
    e.play().unwrap();
    let chunk = sine_stereo(48_000, 440.0, 1000, 0.3, 0);
    assert!(e.write(&chunk, 0).unwrap());
    assert!(e.write(&chunk, 0).unwrap());
    e.finish().unwrap();
    let mut out = vec![0f32; 2 * 4000];
    r.render(&mut out);
    let frames = e.shared.frames_played.load(std::sync::atomic::Ordering::Relaxed);
    assert_eq!(frames, 2000 - 100 - 50);
}

#[test]
fn ended_only_after_finish_and_drain() {
    let (mut e, mut r) = setup(48_000);
    e.play().unwrap();
    assert!(e.write(&sine_stereo(48_000, 440.0, 2400, 0.3, 0), 0).unwrap());
    assert!(!e.is_ended());
    e.finish().unwrap();
    assert!(!e.is_ended(), "aún queda audio por sonar");
    let mut out = vec![0f32; 2 * 4800];
    r.render(&mut out);
    assert!(!e.is_ended(), "justo al vaciarse aún suena el final en el dispositivo");
    std::thread::sleep(std::time::Duration::from_millis(30));
    assert!(e.is_ended());
}

#[test]
fn rate_change_to_device_rate_is_handled_after_reopen_flag() {
    let (mut e, mut r) = setup(44_100);
    e.play().unwrap();
    assert!(e.write(&sine_stereo(44_100, 440.0, 2000, 0.3, 0), 0).unwrap());
    // Simula una desconexión (cambio de auriculares/Bluetooth): el motor reabre y sigue.
    e.shared.needs_reopen.store(true, std::sync::atomic::Ordering::Release);
    assert!(e.write(&sine_stereo(44_100, 440.0, 2000, 0.3, 2000), 45_000).unwrap());
    let mut out = vec![0f32; 2 * 4800];
    r.render(&mut out);
}
