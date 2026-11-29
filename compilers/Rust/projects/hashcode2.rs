//! hashcode2.rs
//!
//! The hash of hashcode.rs, reading the file 8 bytes at a time: each block is
//! hashed byte by byte, and the bytes after the last full block are hashed
//! one at a time (and reported as "tail byte").
//! Rust version of compilers/C11/projects/hashcode2.c.
//!
//! Usage:
//!     hashcode2 [<filename>]
//!
//! Author:   Richard Lesh

use std::fs::File;
use std::io::Read;
use std::process::exit;

/// fills block as far as possible, like fread; returns the number of bytes read
fn read_block<R: Read>(f: &mut R, block: &mut [u8; 8]) -> usize {
    let mut n = 0;
    while n < 8 {
        match f.read(&mut block[n..]) {
            Ok(0) => break,
            Ok(k) => n += k,
            Err(_) => break,
        }
    }
    n
}

fn hashcode<R: Read>(f: &mut R) -> u64 {
    let mut hash: u64 = 0;
    let mut block = [0u8; 8];
    let mut n = read_block(f, &mut block);
    while n == 8 {
        for i in 0..8 {
            hash = hash.wrapping_mul(31).wrapping_add(block[i] as u64);
        }
        n = read_block(f, &mut block);
    }
    for i in 0..n {
        println!("tail byte: {:02x}", block[i]);
        hash = hash.wrapping_mul(31).wrapping_add(block[i] as u64);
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
