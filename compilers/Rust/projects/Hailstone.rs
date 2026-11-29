//! Hailstone.rs
//!
//! Length of the hailstone (Collatz) sequence of n: with an argument it prints
//! that number's length, without one it prints the lengths of 1..=100 and
//! exits with status 1.  Rust version of documentation/projects/Hailstone.asm.
//!
//! Usage:
//!     Hailstone <n>     the sequence length for n
//!     Hailstone         a table for n = 1 ... 100

fn compute_hailstone(n: i64) -> i64 {
    if n <= 1 {
        1
    } else if n & 1 == 0 {
        compute_hailstone(n / 2) + 1
    } else {
        compute_hailstone(3 * n + 1) + 1
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() >= 2 {
        let n: i64 = argv[1].parse().unwrap_or(0);
        println!("{}", compute_hailstone(n));
        return;
    }
    for i in 1..=100 {
        println!("{}: {}", i, compute_hailstone(i));
    }
    std::process::exit(1);
}
