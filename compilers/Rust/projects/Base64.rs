//! Base64.rs
//!
//! Base64 encoder and decoder for files.  Encoding reads the input as bytes
//! and writes lines of 76 characters (57 input bytes); decoding ignores the
//! characters outside the alphabet and stops at the padding character.
//! Rust version of compilers/C11/projects/Base64.c.
//!
//! Usage:
//!     Base64 <e|d> <input_file> <output_file>
//!
//! Author:   Richard Lesh
//! Original: 2025/11/17

use std::fs::File;
use std::io::{Read, Write};
use std::process::exit;

const PAD_CHAR: u8 = b'=';
const ALPHABET: &[u8] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";

/// the value of a Base64 character: 0-63, 64 for the padding, -1 for anything else
fn decode_value(c: u8) -> i32 {
    match c {
        b'A'..=b'Z' => (c - b'A') as i32,
        b'a'..=b'z' => (c - b'a') as i32 + 26,
        b'0'..=b'9' => (c - b'0') as i32 + 52,
        b'+' => 62,
        b'/' => 63,
        PAD_CHAR => 64,
        _ => -1,
    }
}

fn encode(input: &[u8], out: &mut Vec<u8>) {
    let mut index: usize = 0;
    let mut buffer: usize = 0;
    let mut line_remainder: usize = 0;
    for &b in input {
        let c = b as usize;
        let which = index % 3;
        if which == 0 {
            out.push(ALPHABET[c >> 2]);
            buffer = (c & 0x3) << 8;
        } else if which == 1 {
            buffer |= c;
            out.push(ALPHABET[buffer >> 4]);
            buffer = (buffer & 0xF) << 8;
        } else {
            buffer |= c;
            out.push(ALPHABET[buffer >> 6]);
            out.push(ALPHABET[buffer & 0x3F]);
        }
        index += 1;
        line_remainder = index % 57;
        if line_remainder == 0 {
            out.push(b'\n');
        }
    }
    if index % 3 == 1 {
        out.push(ALPHABET[buffer >> 4]);
        out.push(PAD_CHAR);
        out.push(PAD_CHAR);
    } else if index % 3 == 2 {
        out.push(ALPHABET[buffer >> 6]);
        out.push(PAD_CHAR);
    }
    if line_remainder != 0 {
        out.push(b'\n');
    }
}

fn decode(input: &[u8], out: &mut Vec<u8>) {
    let mut index: usize = 0;
    let mut buffer: i32 = 0;
    for &c in input {
        let v = decode_value(c);
        if v == 64 {
            break; // the padding ends the data
        }
        if v < 0 {
            continue; // a newline or another character
        }
        let which = index % 4;
        if which == 0 {
            buffer = v;
        } else if which == 1 {
            buffer = (buffer << 6) | v;
            out.push((buffer >> 4) as u8);
            buffer &= 0xF;
        } else if which == 2 {
            buffer = (buffer << 6) | v;
            out.push((buffer >> 2) as u8);
            buffer &= 0x3;
        } else {
            buffer = (buffer << 6) | v;
            out.push(buffer as u8);
        }
        index += 1;
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 4 {
        println!("Syntax: Base64 <e|d> <input_file> <output_file>");
        exit(1);
    }
    let mode = match argv[1].chars().next() {
        Some(c) => c.to_ascii_lowercase(),
        None => ' ',
    };
    if mode != 'e' && mode != 'd' {
        println!("Mode can only be E or D!");
        exit(1);
    }
    let mut input = match File::open(&argv[2]) {
        Ok(f) => f,
        Err(_) => {
            println!("Input file open failed!");
            exit(2);
        }
    };
    let mut data = Vec::new();
    if input.read_to_end(&mut data).is_err() {
        println!("Input file read failed!");
        exit(2);
    }
    let mut output = match File::create(&argv[3]) {
        Ok(f) => f,
        Err(_) => {
            println!("Output file creation failed!");
            exit(3);
        }
    };
    let mut result = Vec::new();
    if mode == 'e' {
        encode(&data, &mut result);
    } else {
        decode(&data, &mut result);
    }
    if output.write_all(&result).is_err() {
        println!("Output file write failed!");
        exit(3);
    }
}
