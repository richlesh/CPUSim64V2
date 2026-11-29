//! progress_bar.rs
//!
//! Animates a percentage progress bar ("Copying: ████░░░░  42%") six times,
//! with steps of 1% to 6% and a different color each time.  The bar is
//! redrawn on the same line with a carriage return; the cursor is hidden
//! while it runs.
//! Rust version of compilers/C11/projects/progress_bar.c.
//!
//! Author:   Richard Lesh

use std::io::Write;
use std::thread::sleep;
use std::time::Duration;

const SIZE: i64 = 74;

const RESET: &str = "\x1b[0m";
const BRIGHT_BLACK: &str = "\x1b[90m";
const BRIGHT_RED: &str = "\x1b[91m";
const BRIGHT_GREEN: &str = "\x1b[92m";
const BRIGHT_YELLOW: &str = "\x1b[93m";
const BRIGHT_BLUE: &str = "\x1b[94m";
const BRIGHT_MAGENTA: &str = "\x1b[95m";
const BRIGHT_CYAN: &str = "\x1b[96m";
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

/// a bar of total cells, the fraction pct of them filled, then the percentage
/// (right aligned, omitted at 100%)
fn progress_bar_percent(total: i64, pct: f64, color: &str) {
    let pct = if pct < 0.0 { 0.0 } else if pct > 1.0 { 1.0 } else { pct };
    let filled = (total as f64 * pct).round() as i64;
    let pct_int = (pct * 100.0).round() as i64;
    let mut s = String::from(color);
    for _ in 0..filled {
        s.push('\u{2588}'); // full block
    }
    s.push_str(BRIGHT_BLACK);
    for _ in filled + 1..=total {
        s.push('\u{2591}'); // light shade
    }
    s.push_str(RESET);
    if pct_int < 100 {
        s.push_str(&format!(" {:3}%", pct_int));
    }
    print!("{}", s);
}

fn bar_demo(incr: usize, color: &str) {
    for p in (0..=100).step_by(incr) {
        print!("Copying: ");
        progress_bar_percent(SIZE, p as f64 / 100.0, color);
        delay_ms(100);
        print!("\r");
    }
    print!("Copying: ");
    progress_bar_percent(SIZE, 1.0, RESET);
    println!(" Done");
}

fn main() {
    println!("Copying: 12345678901234567890123456789012345678901234567890123456789012345678901234567890");
    print!("{}", HIDE_CURSOR);
    bar_demo(1, BRIGHT_CYAN);
    bar_demo(2, BRIGHT_MAGENTA);
    bar_demo(3, BRIGHT_YELLOW);
    bar_demo(4, BRIGHT_RED);
    bar_demo(5, BRIGHT_GREEN);
    bar_demo(6, BRIGHT_BLUE);
    print!("{}", SHOW_CURSOR);
}
