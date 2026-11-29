//! working_bar.rs
//!
//! Animates a "working" indicator: a dot (●) swings back and forth inside
//! brackets, easing in and out with a cosine, seven times with shorter
//! delays and different colors.
//! Rust version of compilers/C11/projects/working_bar.c.
//!
//! Author:   Richard Lesh

use std::f64::consts::PI;
use std::io::Write;
use std::thread::sleep;
use std::time::Duration;

const PROGRESS_SIZE: i64 = 40;

const RESET: &str = "\x1b[0m";
const BRIGHT_RED: &str = "\x1b[91m";
const BRIGHT_GREEN: &str = "\x1b[92m";
const BRIGHT_YELLOW: &str = "\x1b[93m";
const BRIGHT_BLUE: &str = "\x1b[94m";
const BRIGHT_MAGENTA: &str = "\x1b[95m";
const BRIGHT_CYAN: &str = "\x1b[96m";
const BRIGHT_WHITE: &str = "\x1b[97m";
const HIDE_CURSOR: &str = "\x1b[?25l";
const SHOW_CURSOR: &str = "\x1b[?25h";

/// shows what was printed and waits ms milliseconds; with the environment
/// variable NO_DELAY set it does not wait (for the tests)
fn delay_ms(ms: u64) {
    let _ = std::io::stdout().flush();
    if std::env::var("NO_DELAY").is_ok() {
        return;
    }
    sleep(Duration::from_millis(ms));
}

/// "[   ●      ]" with len cells; the dot is at (1 - cos(2 pi pct)) / 2 of the
/// way (no color: no dot)
fn working_bar(len: i64, pct: f64, color: Option<&str>) {
    let f = -((((PI * 2.0 * pct).cos() + 1.0) / 2.0) - 1.0);
    let bar_len = (f * (len - 1) as f64).round() as i64 + 1;
    let mut s = String::from(RESET);
    s.push('[');
    for _ in 0..bar_len - 1 {
        s.push(' ');
    }
    match color {
        Some(c) => {
            s.push_str(c);
            s.push('\u{25CF}');
            s.push_str(RESET);
        }
        None => s.push(' '),
    }
    for _ in bar_len..len {
        s.push(' ');
    }
    s.push(']');
    print!("{}", s);
}

fn bar_demo(delay: u64, color: &str) {
    let mut p = 0.0;
    for i in 0..=300 {
        print!("Processing: ");
        p = i as f64 / 100.0;
        working_bar(PROGRESS_SIZE, p, Some(color));
        delay_ms(delay);
        print!("\r");
    }
    print!("Processing: ");
    working_bar(PROGRESS_SIZE, p, None);
    println!(" Done");
}

fn main() {
    print!("{}", HIDE_CURSOR);
    bar_demo(60, BRIGHT_CYAN);
    bar_demo(50, BRIGHT_MAGENTA);
    bar_demo(40, BRIGHT_YELLOW);
    bar_demo(30, BRIGHT_RED);
    bar_demo(20, BRIGHT_GREEN);
    bar_demo(10, BRIGHT_BLUE);
    bar_demo(5, BRIGHT_WHITE);
    print!("{}", SHOW_CURSOR);
}
