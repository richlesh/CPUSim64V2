//! md5.rs
//!
//! Computes the MD5 message digest (RFC 1321) of a file or of STDIN and
//! prints it as 32 hex digits (upper case, as the assembly version).  The
//! input is read as bytes in 64-byte blocks; the last block is padded with a
//! 1 bit, zeros and the length in bits.
//! Rust version of compilers/C11/projects/md5.c.
//!
//! Usage:
//!     md5 [<filename>]
//!
//! Output (after an empty line):
//!     "<32 hex digits> <filename>"
//!
//! Author:   Richard Lesh

use std::fs::File;
use std::io::Read;
use std::process::exit;

const SHIFT: [u32; 64] = [
    7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, //
    5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, //
    4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, //
    6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21,
];

/// K[i] = floor(2^32 * |sin(i + 1)|)
const K: [u32; 64] = [
    0xD76AA478, 0xE8C7B756, 0x242070DB, 0xC1BDCEEE, 0xF57C0FAF, 0x4787C62A, 0xA8304613, 0xFD469501, //
    0x698098D8, 0x8B44F7AF, 0xFFFF5BB1, 0x895CD7BE, 0x6B901122, 0xFD987193, 0xA679438E, 0x49B40821, //
    0xF61E2562, 0xC040B340, 0x265E5A51, 0xE9B6C7AA, 0xD62F105D, 0x02441453, 0xD8A1E681, 0xE7D3FBC8, //
    0x21E1CDE6, 0xC33707D6, 0xF4D50D87, 0x455A14ED, 0xA9E3E905, 0xFCEFA3F8, 0x676F02D9, 0x8D2A4C8A, //
    0xFFFA3942, 0x8771F681, 0x6D9D6122, 0xFDE5380C, 0xA4BEEA44, 0x4BDECFA9, 0xF6BB4B60, 0xBEBFBC70, //
    0x289B7EC6, 0xEAA127FA, 0xD4EF3085, 0x04881D05, 0xD9D4D039, 0xE6DB99E5, 0x1FA27CF8, 0xC4AC5665, //
    0xF4292244, 0x432AFF97, 0xAB9423A7, 0xFC93A039, 0x655B59C3, 0x8F0CCC92, 0xFFEFF47D, 0x85845DD1, //
    0x6FA87E4F, 0xFE2CE6E0, 0xA3014314, 0x4E0811A1, 0xF7537E82, 0xBD3AF235, 0x2AD7D2BB, 0xEB86D391,
];

struct Md5 {
    h: [u32; 4],
}

impl Md5 {
    fn new() -> Md5 {
        Md5 { h: [0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476] }
    }

    /// processes one 64-byte block
    fn block(&mut self, blk: &[u8]) {
        let mut m = [0u32; 16];
        for i in 0..16 {
            m[i] = (blk[4 * i] as u32)
                | ((blk[4 * i + 1] as u32) << 8)
                | ((blk[4 * i + 2] as u32) << 16)
                | ((blk[4 * i + 3] as u32) << 24);
        }
        let (mut a, mut b, mut c, mut d) = (self.h[0], self.h[1], self.h[2], self.h[3]);
        for i in 0..64 {
            let (f, g) = if i < 16 {
                (((c ^ d) & b) ^ d, i)
            } else if i < 32 {
                (((b ^ c) & d) ^ c, (5 * i + 1) % 16)
            } else if i < 48 {
                (b ^ c ^ d, (3 * i + 5) % 16)
            } else {
                (c ^ (b | !d), (7 * i) % 16)
            };
            let f = f.wrapping_add(a).wrapping_add(K[i]).wrapping_add(m[g]);
            a = d;
            d = c;
            c = b;
            // f.rotate_left(SHIFT[i]) (u32::rotate_left is missing from lib/core.rs)
            let rotated = (f << SHIFT[i]) | (f >> (32 - SHIFT[i]));
            b = b.wrapping_add(rotated);
        }
        self.h[0] = self.h[0].wrapping_add(a);
        self.h[1] = self.h[1].wrapping_add(b);
        self.h[2] = self.h[2].wrapping_add(c);
        self.h[3] = self.h[3].wrapping_add(d);
    }

    /// reads f in 64-byte blocks, then pads the last block: 0x80, zeros up to
    /// 56 bytes mod 64, the length in bits (little endian)
    fn update<R: Read>(&mut self, f: &mut R) {
        let mut blk = [0u8; 64];
        let mut len: u64 = 0;
        let mut n = read_block(f, &mut blk);
        while n == 64 {
            self.block(&blk);
            len += 64;
            n = read_block(f, &mut blk);
        }
        len += n as u64;
        blk[n] = 0x80;
        n += 1;
        if n > 56 {
            for i in n..64 {
                blk[i] = 0;
            }
            self.block(&blk);
            n = 0;
        }
        for i in n..56 {
            blk[i] = 0;
        }
        let bits = len.wrapping_mul(8);
        for i in 0..8 {
            blk[56 + i] = ((bits >> (8 * i)) & 0xFF) as u8;
        }
        self.block(&blk);
    }

    /// the digest: the bytes of each word, lowest first
    fn digest(&self) -> String {
        let mut s = String::new();
        for &w in self.h.iter() {
            for j in 0..4 {
                s.push_str(&format!("{:02X}", (w >> (8 * j)) & 0xFF));
            }
        }
        s
    }
}

/// fills blk as far as possible, like fread; returns the number of bytes read
fn read_block<R: Read>(f: &mut R, blk: &mut [u8; 64]) -> usize {
    let mut n = 0;
    while n < 64 {
        match f.read(&mut blk[n..]) {
            Ok(0) => break,
            Ok(k) => n += k,
            Err(_) => break,
        }
    }
    n
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    let mut md5 = Md5::new();
    if argv.len() < 2 {
        md5.update(&mut std::io::stdin());
        println!();
        println!("{}", md5.digest());
        exit(0);
    }
    let mut f = match File::open(&argv[1]) {
        Ok(f) => f,
        Err(_) => {
            println!("File open failed!");
            exit(1);
        }
    };
    md5.update(&mut f);
    println!();
    println!("{} {}", md5.digest(), argv[1]);
}
