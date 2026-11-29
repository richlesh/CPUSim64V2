//! Vigenere.rs
//!
//! Vigenere cipher: each of the 94 printable characters '!' to '~' of the
//! input is shifted by the next character of a repeating keyword (its offset
//! from '!'); spaces, newlines and other characters pass through unchanged
//! and do not use a key character.
//! Rust version of compilers/C11/projects/Vigenere.c.
//!
//! Usage:
//!     Vigenere keyword  input_file output_file   (encrypt)
//!     Vigenere -keyword input_file output_file   (decrypt)
//!
//! Author:   Richard Lesh

use std::fs::File;
use std::io::{Read, Write};
use std::process::exit;

fn vigenere(keyword: &[u8], input: &[u8], out: &mut Vec<u8>) {
    let mut key = keyword;
    let mut decrypt = false;
    if !key.is_empty() && key[0] == b'-' {
        decrypt = true;
        key = &key[1..];
    }
    if key.is_empty() {
        return;
    }
    let mut index = 0;
    for &b in input {
        let mut c = b;
        if c > b' ' && c <= b'~' {
            let offset = key[index] as i64 - b'!' as i64;
            let mut v = (c - b'!') as i64 + if decrypt { -offset } else { offset };
            while v < 0 {
                v += 94;
            }
            while v >= 94 {
                v -= 94;
            }
            c = (v + b'!' as i64) as u8;
            index += 1;
            if index >= key.len() {
                index = 0;
            }
        }
        out.push(c);
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 4 {
        println!("Syntax: Vigenere [-]keyword input_file output_file");
        println!("    a keyword starting with '-' decrypts");
        exit(1);
    }
    let mut input = match File::open(&argv[2]) {
        Ok(f) => f,
        Err(_) => {
            println!("Input file open failed!");
            exit(2);
        }
    };
    let mut output = match File::create(&argv[3]) {
        Ok(f) => f,
        Err(_) => {
            println!("Output file creation failed!");
            exit(3);
        }
    };
    let mut data = Vec::new();
    let _ = input.read_to_end(&mut data);
    let mut result = Vec::new();
    vigenere(argv[1].as_bytes(), &data, &mut result);
    let _ = output.write_all(&result);
}
