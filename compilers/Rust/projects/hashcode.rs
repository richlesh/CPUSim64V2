//! hashcode.rs
//!
//! Computes a 64-bit polynomial rolling hash (hash = hash * 31 + byte, as
//! Java's String.hashCode but over bytes and modulo 2^64) of a file or of
//! STDIN and prints it in hexadecimal.
//! Rust version of compilers/C11/projects/hashcode.c.
//!
//! Usage:
//!     hashcode [<filename>]
//!
//! Output:
//!     "<16 hex digits> <filename>"   (or only the hash for STDIN)
//!
//! Author:   Richard Lesh

use std::fs::File;
use std::io::Read;
use std::process::exit;

fn hashcode<R: Read>(f: &mut R) -> u64 {
    let mut data = Vec::new();
    let _ = f.read_to_end(&mut data);
    let mut hash: u64 = 0;
    for &c in &data {
        hash = hash.wrapping_mul(31).wrapping_add(c as u64);
    }
    hash
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 2 {
        println!("{:016x}", hashcode(&mut std::io::stdin()));
        exit(0);
    }
    let mut f = match File::open(&argv[1]) {
        Ok(f) => f,
        Err(_) => {
            println!("Failed to open: {}", argv[1]);
            exit(2);
        }
    };
    println!("{:016x} {}", hashcode(&mut f), argv[1]);
}
