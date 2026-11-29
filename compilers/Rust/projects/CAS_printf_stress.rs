//! CAS_printf_stress.rs
//!
//! Stress test of the atomic operations and of println! with several threads
//! (one per processor core).
//!
//! Test 1: every thread adds CAS_ITERS to a counter with fetch_add() and
//!         CAS_ITERS to a second counter with its own compare-and-swap loop.
//!         No increment may be lost, so each counter must end at
//!         CAS_ITERS * threads.
//! Test 2: after a pause every thread prints PRINT_ITERS lines.  println!
//!         holds the stdout lock for a whole line, so the lines of the
//!         threads are never mixed; as in the C version a mutex also
//!         serializes them unless USE_PRINT_MUTEX is false.
//! Rust version of compilers/C11/projects/CAS_printf_stress.c.
//!
//! Usage:
//!     CAS_printf_stress
//!
//! Output:
//!     "PASS ..." or "FAIL ..." for each counter, then the printed lines.
//!     The result is the number of failed counters.
//!
//! Author:   Richard Lesh

use std::sync::atomic::{AtomicI64, Ordering};
use std::sync::Mutex;
use std::thread;
use std::time::Duration;

const USE_PRINT_MUTEX: bool = true;
const CAS_ITERS: i64 = 100000;
const PRINT_ITERS: i64 = 1000;
const PAUSE_MS: u64 = 10000;

static LIB_COUNTER: AtomicI64 = AtomicI64::new(0); // incremented with fetch_add()
static RAW_COUNTER: AtomicI64 = AtomicI64::new(0); // incremented with a CAS loop
static PRINT_MUTEX: Mutex<()> = Mutex::new(());

/// waits ms milliseconds; with the environment variable NO_DELAY set it
/// returns at once (for the tests)
fn pause_ms(ms: u64) {
    if std::env::var("NO_DELAY").is_ok() {
        return;
    }
    thread::sleep(Duration::from_millis(ms));
}

fn cas_worker() {
    for _ in 0..CAS_ITERS {
        LIB_COUNTER.fetch_add(1, Ordering::SeqCst);
    }
    for _ in 0..CAS_ITERS {
        let mut old = RAW_COUNTER.load(Ordering::SeqCst);
        loop {
            match RAW_COUNTER.compare_exchange(old, old + 1, Ordering::SeqCst, Ordering::SeqCst) {
                Ok(_) => break,
                Err(current) => old = current,
            }
        }
    }
}

fn print_worker(t: i64) {
    for i in 0..PRINT_ITERS {
        let key = t * 10000 + i;
        let _guard = if USE_PRINT_MUTEX { Some(PRINT_MUTEX.lock().unwrap()) } else { None };
        println!("T{} L{} K{} abcdefghijklmnopqrstuvwxyz END", t, i, key);
    }
}

/// runs count threads of f, with the thread number as their argument; returns how many started
fn run_threads(f: fn(i64), count: i64) -> i64 {
    let handles: Vec<_> = (0..count).map(|i| thread::spawn(move || f(i))).collect();
    let mut started = 0;
    for (i, h) in handles.into_iter().enumerate() {
        match h.join() {
            Ok(()) => started += 1,
            Err(_) => println!("Error: thread {} failed to start!", i),
        }
    }
    started
}

fn main() {
    let cores = thread::available_parallelism().map(|c| c.get()).unwrap_or(1) as i64;
    let mut failures = 0;
    println!("Threads: {}", cores);
    println!("=== CAS TEST BEGIN ===");
    let started = run_threads(|_| cas_worker(), cores);
    let expected = CAS_ITERS * started;
    let actual = LIB_COUNTER.load(Ordering::SeqCst);
    if actual == expected {
        println!("PASS atomic_increment: {}", actual);
    } else {
        println!("FAIL atomic_increment: expected {}, got {} (lost {})", expected, actual, expected - actual);
        failures += 1;
    }
    let actual = RAW_COUNTER.load(Ordering::SeqCst);
    if actual == expected {
        println!("PASS raw CAS loop: {}", actual);
    } else {
        println!("FAIL raw CAS loop: expected {}, got {} (lost {})", expected, actual, expected - actual);
        failures += 1;
    }
    println!("=== CAS TEST END ===");
    println!("Pausing 10 seconds...");
    pause_ms(PAUSE_MS);
    if USE_PRINT_MUTEX {
        println!("(printf serialized with PRINT_MUTEX)");
    }
    let expected = PRINT_ITERS * cores;
    println!("=== PRINTF TEST BEGIN (expect {} lines) ===", expected);
    let started = run_threads(print_worker, cores);
    println!("=== PRINTF TEST END ({} threads started) ===", started);
    std::process::exit(failures);
}
