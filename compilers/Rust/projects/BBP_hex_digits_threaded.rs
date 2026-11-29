//! BBP_hex_digits_threaded.rs
//!
//! Computes 100 blocks of 32 hexadecimal digits of pi, starting at position n,
//! n + 32, n + 64, ..., with the Bailey-Borwein-Plouffe digit extraction
//! formula (see BBP_hex_digits.rs).  One thread per processor core takes the
//! next block with an atomic counter until all 100 are done; the results are
//! written to a shared array and printed in order by the main thread.
//! Rust version of compilers/C11/projects/BBP_hex_digits_threaded.c.
//!
//! Usage:
//!     BBP_hex_digits_threaded <n>      (n = 1 is the first hex digit after the point)
//!
//! Example:
//!     > BBP_hex_digits_threaded 1
//!     Number of threads: 8
//!     Starting 0
//!     ...
//!     Position 1: 243F6A8885A308D313198A2E03707344
//!     Position 33: A4093822299F31D0082EFA98EC4E6C89
//!     ...
//!
//! Author:   Richard Lesh

use std::process::exit;
use std::sync::atomic::{AtomicI64, AtomicU64, Ordering};
use std::sync::Arc;
use std::thread;

const MAX_POSITION: i64 = 10000000;
const NUM_SLOTS: i64 = 100; // the positions n, n+32, ..., n+32*99
const SLOT_STRIDE: i64 = 32; // the 32 digits of a slot are followed by those of the next
const MAX_START: i64 = MAX_POSITION - SLOT_STRIDE * (NUM_SLOTS - 1);

/// the last block taken
static SLOT: AtomicI64 = AtomicI64::new(-1);

/// a fraction in [0, 1): hi holds the first 64 bits
#[derive(Clone, Copy)]
struct U192 {
    hi: u64,
    mid: u64,
    lo: u64,
}

impl U192 {
    /// num / den as a 192-bit fraction (num < den < 2^32): long division 32 bits at a time
    fn frac(num: u64, den: u64) -> U192 {
        let mut words = [0u64; 3];
        let mut r = num;
        for w in words.iter_mut() {
            let a = (r << 32) / den;
            r = (r << 32) % den;
            let b = (r << 32) / den;
            r = (r << 32) % den;
            *w = (a << 32) | b;
        }
        U192 { hi: words[0], mid: words[1], lo: words[2] }
    }

    fn add(&mut self, b: U192) {
        let lo = self.lo.wrapping_add(b.lo);
        let c1 = (lo < self.lo) as u64;
        let mid = self.mid.wrapping_add(b.mid);
        let mut c2 = (mid < self.mid) as u64;
        let mid2 = mid.wrapping_add(c1);
        if mid2 < mid {
            c2 = 1;
        }
        self.lo = lo;
        self.mid = mid2;
        self.hi = self.hi.wrapping_add(b.hi).wrapping_add(c2);
    }

    fn sub(&mut self, b: U192) {
        let lo = self.lo.wrapping_sub(b.lo);
        let c1 = (self.lo < b.lo) as u64;
        let mid = self.mid.wrapping_sub(b.mid);
        let mut c2 = (self.mid < b.mid) as u64;
        if c1 == 1 && mid == 0 {
            c2 = 1;
        }
        self.lo = lo;
        self.mid = mid.wrapping_sub(c1);
        self.hi = self.hi.wrapping_sub(b.hi).wrapping_sub(c2);
    }

    /// shifts left by n (0 < n < 64)
    fn shl(&mut self, n: u32) {
        self.hi = (self.hi << n) | (self.mid >> (64 - n));
        self.mid = (self.mid << n) | (self.lo >> (64 - n));
        self.lo <<= n;
    }
}

/// 16^e mod m
fn powmod16(mut e: u64, m: u64) -> u64 {
    if m == 1 {
        return 0;
    }
    let mut r = 1;
    let mut b = 16 % m;
    while e > 0 {
        if e & 1 == 1 {
            r = r * b % m;
        }
        b = b * b % m;
        e >>= 1;
    }
    r
}

/// the fractional part of 16^d * S(j)
fn series(j: u64, d: u64) -> U192 {
    let mut s = U192 { hi: 0, mid: 0, lo: 0 };
    for k in 0..=d {
        let m = 8 * k + j;
        s.add(U192::frac(powmod16(d - k, m), m));
    }
    // the tail: 16^-t / m for the next terms, shifted right by 4t bits
    for t in 1..48u64 {
        let m = 8 * (d + t) + j;
        let mut f = U192::frac(1, m);
        let mut sh = 4 * t;
        while sh >= 64 {
            f.lo = f.mid;
            f.mid = f.hi;
            f.hi = 0;
            sh -= 64;
        }
        if sh != 0 {
            f.lo = (f.lo >> sh) | (f.mid << (64 - sh));
            f.mid = (f.mid >> sh) | (f.hi << (64 - sh));
            f.hi >>= sh;
        }
        s.add(f);
    }
    s
}

/// a thread: computes blocks until there are none left; results holds 2 words
/// (the 32 digits) for each block
fn worker(n: i64, results: &[AtomicU64]) {
    loop {
        let slot = SLOT.fetch_add(1, Ordering::SeqCst) + 1; // the next block
        if slot >= NUM_SLOTS {
            break;
        }
        println!("Starting {}", slot);
        let pos = n + slot * SLOT_STRIDE;
        let d = (pos - 1) as u64;
        let mut acc = series(1, d);
        acc.shl(2); // 4 * S(1)
        let mut t = series(4, d);
        t.shl(1); // 2 * S(4)
        acc.sub(t);
        acc.sub(series(5, d));
        acc.sub(series(6, d));
        results[2 * slot as usize].store(acc.hi, Ordering::SeqCst);
        results[2 * slot as usize + 1].store(acc.mid, Ordering::SeqCst);
        // the top 32 guard bits: all 0s or all 1s mean the last digits may be off by one
        let guard = acc.lo >> 32;
        if guard == 0 {
            println!("Warning: position {} guard bits are all 0s; the last digit(s) may be 1 too high.", pos);
        } else if guard == 0xFFFFFFFF {
            println!("Warning: position {} guard bits are all 1s; the last digit(s) may be 1 too low.", pos);
        }
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() != 2 {
        println!("Usage: BBP_hex_digits_threaded <n>   (n = 1 is the first hex digit after the point)");
        exit(1);
    }
    let n: i64 = argv[1].parse().unwrap_or(0);
    if n < 1 {
        println!("n must be >= 1");
        exit(1);
    }
    if n > MAX_START {
        println!("n must be <= {}", MAX_START);
        exit(1);
    }
    let results: Arc<Vec<AtomicU64>> = Arc::new((0..2 * NUM_SLOTS).map(|_| AtomicU64::new(0)).collect());
    let cores = thread::available_parallelism().map(|c| c.get()).unwrap_or(1);
    println!("Number of threads: {}", cores);
    let mut handles = Vec::new();
    for _ in 0..cores {
        let results = Arc::clone(&results);
        handles.push(thread::spawn(move || worker(n, &results)));
    }
    for h in handles {
        let _ = h.join();
    }
    for i in 0..NUM_SLOTS as usize {
        println!(
            "Position {}: {:016X}{:016X}",
            n + i as i64 * SLOT_STRIDE,
            results[2 * i].load(Ordering::SeqCst),
            results[2 * i + 1].load(Ordering::SeqCst)
        );
    }
}
