//! Hailstone4.rs
//!
//! Multi-threaded search for the starting number up to a limit that has the
//! longest Hailstone (Collatz) sequence.  The range is split into one equal
//! work unit per processor core; the main thread does the first unit and a
//! thread does each of the others.  The sequence lengths of the values below
//! CACHE_SIZE are memoized in an array that all the threads share (two
//! threads may compute the same entry, but they store the same value).  Each
//! thread reports its best value under a mutex.
//! Rust version of compilers/C11/projects/Hailstone4.c.
//!
//! Usage:
//!     Hailstone4 <limit>
//!
//! Output:
//!     the number of cores, the work size, a line for each thread starting,
//!     finishing and finding a new high, then "Max <length> found at <i>".
//!
//! Author:   Richard Lesh

use std::process::exit;
use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::{Arc, Mutex};
use std::thread;

const CACHE_SIZE: usize = 3000000; // number of memoized entries

/// the best length so far, and its starting value
static BEST: Mutex<(i64, i64)> = Mutex::new((0, 0));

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

/// handles the starting values first .. first + worksize - 1
fn worker(cache: &[AtomicI64], first: i64, worksize: i64, limit: i64) {
    let last = if first + worksize > limit { limit } else { first + worksize };
    let id = thread::current().id();
    println!("Thread work unit {} executing with {:?}...", first, id);
    let (mut wmax, mut wimax) = (0i64, 0i64);
    for i in first..last {
        let hs = compute_hailstone(cache, i);
        if hs > wmax {
            wmax = hs;
            wimax = i;
        }
    }
    {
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
    let cores = thread::available_parallelism().map(|c| c.get()).unwrap_or(1) as i64;
    println!("Number of cores: {}", cores);
    if argv.len() < 2 {
        println!("You must supply a positive integer argument.");
        exit(1);
    }
    let limit: i64 = argv[1].parse().unwrap_or(0);
    if limit < 2 {
        println!("Argument must be > 2!");
        exit(1);
    }
    let ws = (limit + cores - 1) / cores; // ceil(limit / cores)
    println!("Worksize: {}", ws);
    let cache = Arc::new(new_cache());
    worker(&cache, 0, ws, limit); // the main thread does the first unit
    let mut handles = Vec::new();
    let mut j = ws;
    for _ in 1..cores {
        let cache = Arc::clone(&cache);
        let first = j;
        handles.push(thread::spawn(move || worker(&cache, first, ws, limit)));
        j += ws;
    }
    for h in handles {
        println!("Main is joining {:?}...", h.thread().id());
        let _ = h.join();
    }
    let best = BEST.lock().unwrap();
    println!("Max {} found at {}", best.0, best.1);
}
