//! Hailstone5.rs
//!
//! Multi-threaded search for the starting number up to a limit that has the
//! longest Hailstone (Collatz) sequence.  Unlike Hailstone4 (one fixed share
//! per thread), the range is cut into work units of WORKSIZE values and every
//! thread, one per processor core, takes the next unit with an atomic counter
//! until none are left, so the threads stay busy to the end.  The memo cache
//! (CACHE_SIZE entries) is filled in by the main thread before the threads
//! start and is shared by all of them.
//! Rust version of compilers/C11/projects/Hailstone5.c.
//!
//! Usage:
//!     Hailstone5 <limit>
//!
//! Output:
//!     the number of cores, a line for each work unit and new high, then
//!     "Max <length> found at <i>".
//!
//! Author:   Richard Lesh

use std::process::exit;
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::{Arc, Mutex};
use std::thread;

const CACHE_SIZE: usize = 8000000; // number of memoized entries
const WORKSIZE: i64 = 100000; // starting values per work unit

/// the best length so far, and its starting value
static BEST: Mutex<(i64, i64)> = Mutex::new((0, 0));
/// the last work unit taken
static NEXT_UNIT: AtomicI64 = AtomicI64::new(-1);

/// the memoized lengths: 0 = not computed yet
fn new_cache() -> Vec<AtomicI64> {
    let mut cache: Vec<AtomicI64> = Vec::new();
    cache.resize_with(CACHE_SIZE, || AtomicI64::new(0));
    for (n, len) in [(0, 1), (1, 1), (2, 2), (3, 8), (4, 3), (5, 6)] {
        cache[n].store(len, Ordering::Relaxed);
    }
    cache
}

fn compute_hailstone(cache: &[AtomicI64], n: i64) -> i64 {
    let cached = (n as usize) < CACHE_SIZE;
    if cached {
        let len = cache[n as usize].load(Ordering::Relaxed);
        if len != 0 {
            return len;
        }
    }
    let len = if n & 1 == 0 {
        compute_hailstone(cache, n / 2) + 1
    } else {
        compute_hailstone(cache, 3 * n + 1) + 1
    };
    if cached {
        cache[n as usize].store(len, Ordering::Relaxed);
    }
    len
}

/// takes work units until none are left
fn worker(cache: &[AtomicI64], limit: i64) {
    let id = thread::current().id();
    loop {
        let d = (NEXT_UNIT.fetch_add(1, Ordering::SeqCst) + 1) * WORKSIZE; // the next work unit
        if d >= limit {
            break;
        }
        let last = if d + WORKSIZE > limit { limit } else { d + WORKSIZE };
        println!("Thread work unit {} executing with {:?}...", d, id);
        let (mut wmax, mut wimax) = (0i64, 0i64);
        for i in d..last {
            let hs = compute_hailstone(cache, i);
            if hs > wmax {
                wmax = hs;
                wimax = i;
            }
        }
        let mut best = BEST.lock().unwrap();
        // a longer sequence wins; of two equal ones the smaller starting value
        if wmax > best.0 || (wmax == best.0 && wimax < best.1) {
            println!("New high: {}:{} ({:?})", wimax, wmax, id);
            *best = (wmax, wimax);
        }
    }
    println!("Thread {:?} finishing...", id);
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 2 {
        println!("You must supply a positive integer argument.");
        exit(1);
    }
    let limit: i64 = argv[1].parse().unwrap_or(0);
    if limit < 2 {
        println!("Argument must be >= 2!");
        exit(1);
    }
    let cache = Arc::new(new_cache()); // made before the threads start
    let cores = thread::available_parallelism().map(|c| c.get()).unwrap_or(1);
    println!("Number of cores: {}", cores);
    let mut handles = Vec::new();
    for _ in 0..cores {
        let cache = Arc::clone(&cache);
        handles.push(thread::spawn(move || worker(&cache, limit)));
    }
    for h in handles {
        println!("Main is joining {:?}...", h.thread().id());
        let _ = h.join();
    }
    let best = BEST.lock().unwrap();
    println!("Max {} found at {}", best.0, best.1);
}
