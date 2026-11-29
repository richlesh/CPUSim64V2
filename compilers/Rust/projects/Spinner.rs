//! Spinner.rs
//!
//! Animates a text spinner ("Working: |", "/", "-", "\\") for 48 frames,
//! changing the color every 8 frames.
//! Rust version of compilers/C11/projects/Spinner.c.
//!
//! Author:   Richard Lesh

use std::io::Write;
use std::thread::sleep;
use std::time::Duration;

const FRAME_COUNT: usize = 48;
const FRAME_DELAY: u64 = 300; // milliseconds
const FRAMES_PER_COLOR: usize = 8;
const NUM_COLORS: usize = 6;

const RESET: &str = "\x1b[0m";
const HIDE_CURSOR: &str = "\x1b[?25l";
const SHOW_CURSOR: &str = "\x1b[?25h";

/// bright cyan, magenta, yellow, red, green, blue
const COLORS: [&str; NUM_COLORS] = ["\x1b[96m", "\x1b[95m", "\x1b[93m", "\x1b[91m", "\x1b[92m", "\x1b[94m"];
const SPINNER: [char; 4] = ['|', '/', '-', '\\'];

/// shows what was printed and waits ms milliseconds; with the environment
/// variable NO_DELAY set it does not wait (for the tests)
fn delay_ms(ms: u64) {
    let _ = std::io::stdout().flush();
    if std::env::var("NO_DELAY").is_ok() {
        return;
    }
    sleep(Duration::from_millis(ms));
}

fn main() {
    print!("{}", HIDE_CURSOR);
    for i in 0..FRAME_COUNT {
        print!("{}Working: {}", COLORS[(i / FRAMES_PER_COLOR) % NUM_COLORS], SPINNER[i % 4]);
        delay_ms(FRAME_DELAY);
        print!("\r");
    }
    print!("{}{}", RESET, SHOW_CURSOR);
    println!("Working: Done!        ");
}
