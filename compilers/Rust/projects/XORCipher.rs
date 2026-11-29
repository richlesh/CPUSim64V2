//! XORCipher.rs
//!
//! A repeating-key XOR stream cipher for any file: each byte is XORed with
//! the next character of the keyword.  XOR is its own inverse, so the same
//! command decrypts.  The files are read and written as bytes.
//! Not secure: this is an educational example.
//! Rust version of compilers/C11/projects/XORCipher.c.
//!
//! Usage:
//!     XORCipher keyword input_file output_file
//!
//! Author:   Richard Lesh

use std::fs::File;
use std::io::{Read, Write};
use std::process::exit;

fn xor_cipher(key: &[u8], input: &[u8], out: &mut Vec<u8>) {
    let mut index = 0;
    for &c in input {
        // an empty keyword XORs with 0, as the C version does with its '\0'
        let k = if key.is_empty() { 0 } else { key[index] };
        out.push(c ^ k);
        index += 1;
        if index >= key.len() {
            index = 0;
        }
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 4 {
        println!("Syntax: XORCipher keyword input_file output_file");
        exit(0);
    }
    let mut input = match File::open(&argv[2]) {
        Ok(f) => f,
        Err(_) => {
            println!("Input file open failed!");
            exit(0);
        }
    };
    let mut output = match File::create(&argv[3]) {
        Ok(f) => f,
        Err(_) => {
            println!("Output file creation failed!");
            exit(0);
        }
    };
    let mut data = Vec::new();
    let _ = input.read_to_end(&mut data);
    let mut result = Vec::new();
    xor_cipher(argv[1].as_bytes(), &data, &mut result);
    let _ = output.write_all(&result);
}
