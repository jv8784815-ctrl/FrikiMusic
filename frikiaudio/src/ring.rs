//! Cola circular de muestras f32 entre un productor y un consumidor, sin bloqueos.
//!
//! El productor (hilo de ExoPlayer) llama a `push`, `len`, `free` y `discard_all`.
//! El consumidor (callback de audio en tiempo real) llama a `pop`.
//! Las muestras se guardan como bits en `AtomicU32`, así que no hace falta `unsafe`.

use std::sync::atomic::{AtomicU32, AtomicU64, Ordering};

pub struct Ring {
    data: Vec<AtomicU32>,
    cap: usize,
    head: AtomicU64,
    tail: AtomicU64,
    /// Posición hasta la que el productor ha pedido descartar. El consumidor la aplica al leer.
    flush_to: AtomicU64,
}

impl Ring {
    pub fn new(cap_samples: usize) -> Self {
        let cap = cap_samples.max(2) & !1; // par: siempre se escriben pares estéreo
        Ring {
            data: (0..cap).map(|_| AtomicU32::new(0)).collect(),
            cap,
            head: AtomicU64::new(0),
            tail: AtomicU64::new(0),
            flush_to: AtomicU64::new(0),
        }
    }

    pub fn capacity(&self) -> usize {
        self.cap
    }

    /// Muestras pendientes de reproducir, vistas desde el productor.
    pub fn len(&self) -> usize {
        let tail = self.tail.load(Ordering::Acquire);
        let head = self.head.load(Ordering::Acquire).max(self.flush_to.load(Ordering::Acquire));
        tail.saturating_sub(head) as usize
    }

    pub fn free(&self) -> usize {
        self.cap - self.len()
    }

    /// Solo productor. Devuelve cuántas muestras ha escrito.
    pub fn push(&self, src: &[f32]) -> usize {
        let n = src.len().min(self.free());
        let tail = self.tail.load(Ordering::Relaxed);
        for (i, s) in src[..n].iter().enumerate() {
            let idx = ((tail + i as u64) % self.cap as u64) as usize;
            self.data[idx].store(s.to_bits(), Ordering::Relaxed);
        }
        self.tail.store(tail + n as u64, Ordering::Release);
        n
    }

    /// Solo productor: marca todo lo escrito hasta ahora como descartado.
    pub fn discard_all(&self) {
        let tail = self.tail.load(Ordering::Acquire);
        self.flush_to.store(tail, Ordering::Release);
    }

    /// Solo consumidor. Devuelve cuántas muestras ha leído.
    pub fn pop(&self, dst: &mut [f32]) -> usize {
        let mut head = self.head.load(Ordering::Relaxed);
        let ft = self.flush_to.load(Ordering::Acquire);
        if ft > head {
            head = ft;
            self.head.store(head, Ordering::Release);
        }
        let tail = self.tail.load(Ordering::Acquire);
        let n = dst.len().min(tail.saturating_sub(head) as usize);
        for (i, d) in dst[..n].iter_mut().enumerate() {
            let idx = ((head + i as u64) % self.cap as u64) as usize;
            *d = f32::from_bits(self.data[idx].load(Ordering::Relaxed));
        }
        self.head.store(head + n as u64, Ordering::Release);
        n
    }

    /// Solo consumidor: aplica un descarte pendiente aunque no vaya a leer nada.
    pub fn apply_flush(&self) {
        let ft = self.flush_to.load(Ordering::Acquire);
        if ft > self.head.load(Ordering::Relaxed) {
            self.head.store(ft, Ordering::Release);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn push_pop_wraps() {
        let r = Ring::new(8);
        let mut out = [0.0f32; 8];
        for round in 0..20 {
            let src: Vec<f32> = (0..6).map(|i| (round * 10 + i) as f32).collect();
            assert_eq!(r.push(&src), 6);
            assert_eq!(r.pop(&mut out[..6]), 6);
            assert_eq!(&out[..6], &src[..]);
        }
    }

    #[test]
    fn full_ring_accepts_only_free_space() {
        let r = Ring::new(4);
        assert_eq!(r.push(&[1.0; 10]), 4);
        assert_eq!(r.free(), 0);
        let mut o = [0.0; 2];
        assert_eq!(r.pop(&mut o), 2);
        assert_eq!(r.free(), 2);
    }

    #[test]
    fn discard_drops_everything_written_before() {
        let r = Ring::new(16);
        r.push(&[1.0; 8]);
        r.discard_all();
        assert_eq!(r.len(), 0);
        r.push(&[2.0, 2.0]);
        let mut o = [0.0; 8];
        assert_eq!(r.pop(&mut o), 2);
        assert_eq!(&o[..2], &[2.0, 2.0]);
    }
}
