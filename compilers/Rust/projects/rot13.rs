//! rot13.rs
//!
//! Applies the ROT13 substitution cipher to a text file: each ASCII letter
//! is replaced by the letter 13 places later, wrapping around, so applying
//! it twice restores the text.  Other characters pass through unchanged.
//! Rust version of compilers/C11/projects/rot13.c.
//!
//! Usage:
//!     rot13 [<input_file> [<output_file>]]     (STDIN / STDOUT by default)
//!
//! Example:
//!     > rot13 plain.txt cipher.txt
//!     > rot13 cipher.txt roundtrip.txt         (roundtrip.txt == plain.txt)
//!
//! Author:   Richard Lesh
//! Original: 2022/11/28

use std::fs::File;
use std::io::{Read, Write};
use std::process::exit;

fn rot13(input: &[u8], out: &mut Vec<u8>) {
    for &b in input {
        let mut c = b;
        if c >= b'A' && c <= b'Z' {
            c = b'A' + (c - b'A' + 13) % 26;
        } else if c >= b'a' && c <= b'z' {
            c = b'a' + (c - b'a' + 13) % 26;
        }
        out.push(c);
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    let mut data = Vec::new();
    if argv.len() >= 2 {
        let mut input = match File::open(&argv[1]) {
            Ok(f) => f,
            Err(_) => {
                println!("Can't open {} for reading.", argv[1]);
                exit(1);
            }
        };
        let _ = input.read_to_end(&mut data);
    }
    let mut output = if argv.len() >= 3 {
        match File::create(&argv[2]) {
            Ok(f) => Some(f),
            Err(_) => {
                println!("Can't open {} for writing.", argv[2]);
                exit(1);
            }
        }
    } else {
        None
    };
    if argv.len() < 2 {
        let _ = std::io::stdin().read_to_end(&mut data);
    }
    let mut result = Vec::new();
    rot13(&data, &mut result);
    match output {
        Some(ref mut f) => {
            let _ = f.write_all(&result);
        }
        None => {
            let _ = std::io::stdout().write_all(&result);
        }
    }
}
