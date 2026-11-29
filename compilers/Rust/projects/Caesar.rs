//! Caesar.rs
//!
//! Caesar cipher: shifts the 95 printable ASCII characters (' ' to '~') by
//! a key, wrapping around; other characters pass through unchanged.
//! Rust version of compilers/C11/projects/Caesar.c.
//!
//! Usage:
//!     Caesar <key> <input_file> <output_file>
//!         key in [1, 94] encrypts, key in [-94, -1] decrypts, 0 does nothing
//!
//! Author:   Richard Lesh
//! Original: 2025/11/04

use std::fs::File;
use std::io::{Read, Write};
use std::process::exit;

/// the number at the start of s, like C's atol: leading blanks, an optional
/// sign, then digits; 0 when there is no number
fn atol(s: &str) -> i64 {
    let b = s.as_bytes();
    let mut i = 0;
    while i < b.len() && (b[i] == b' ' || (b[i] >= 9 && b[i] <= 13)) {
        i += 1;
    }
    let mut negative = false;
    if i < b.len() && (b[i] == b'+' || b[i] == b'-') {
        negative = b[i] == b'-';
        i += 1;
    }
    let mut n: i64 = 0;
    while i < b.len() && b[i].is_ascii_digit() {
        n = n.wrapping_mul(10).wrapping_add((b[i] - b'0') as i64);
        i += 1;
    }
    if negative { n.wrapping_neg() } else { n }
}

fn caesar(key: i64, input: &[u8], out: &mut Vec<u8>) {
    for &b in input {
        let mut c = b;
        if c >= b' ' && c <= b'~' {
            let mut v = (c - b' ') as i64 + key;
            while v < 0 {
                v += 95;
            }
            while v >= 95 {
                v -= 95;
            }
            c = (v as u8) + b' ';
        }
        out.push(c);
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 4 {
        println!("Syntax: Caesar <key> <input_file> <output_file>");
        println!("    key can be in the range [1,94] to encrypt.");
        println!("    key can be in the range [-94,-1] to decrypt.");
        println!("    key == 0 is a no-op");
        exit(1);
    }
    let mut input = match File::open(&argv[2]) {
        Ok(f) => f,
        Err(_) => {
            println!("Input file open failed!");
            exit(3);
        }
    };
    let mut output = match File::create(&argv[3]) {
        Ok(f) => f,
        Err(_) => {
            println!("Output file creation failed!");
            exit(2);
        }
    };
    let mut data = Vec::new();
    if input.read_to_end(&mut data).is_err() {
        println!("Input file read failed!");
        exit(3);
    }
    let mut result = Vec::new();
    caesar(atol(&argv[1]) % 95, &data, &mut result);
    if output.write_all(&result).is_err() {
        println!("Output file write failed!");
        exit(2);
    }
}
