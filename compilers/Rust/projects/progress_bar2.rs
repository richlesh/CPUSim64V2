//! progress_bar2.rs
//!
//! Animates an indeterminate progress bar: a three-cell "eye" with a fading
//! trail (▓▒░) bounces back and forth in a 40-cell bar, six times with
//! shorter delays and different colors.
//! Rust version of compilers/C11/projects/progress_bar2.c.
//!
//! Author:   Richard Lesh

use std::io::Write;
use std::thread::sleep;
use std::time::Duration;

const SIZE: i64 = 40;
const EYE_WIDTH: i64 = 3;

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

/// the position of the eye at step x: 0, 1, ... m-1, m-2, ... 1, 0, 1, ...
fn triangle(x: i64, m: i64) -> i64 {
    let period = (m - 1) * 2;
    let xm = x % period;
    if xm < m { xm } else { period - xm }
}

/// 1 while the eye moves right, -1 while it moves left
fn direction(x: i64, m: i64) -> i64 {
    let period = (m - 1) * 2;
    let xm = x % period;
    if xm < m - 1 { 1 } else { -1 }
}

/// appends the color of the cell at col and its character (no color: the empty bar)
fn eye_char(s: &mut String, col: i64, pos: i64, dir: i64, color: Option<&str>) {
    let eye_end = pos + EYE_WIDTH - 1;
    let color = match color {
        Some(c) => c,
        None => {
            s.push_str(BRIGHT_BLACK);
            s.push('\u{2591}');
            return;
        }
    };
    if col >= pos && col <= eye_end {
        s.push_str(color);
        s.push('\u{2588}'); // the eye
        return;
    }
    let t = if dir > 0 { pos - col - 1 } else { col - eye_end - 1 }; // the distance behind the eye
    if t < 0 || t > 2 {
        s.push_str(BRIGHT_BLACK);
        s.push('\u{2591}');
        return;
    }
    s.push_str(color);
    s.push(if t == 0 { '\u{2593}' } else if t == 1 { '\u{2592}' } else { '\u{2591}' }); // the trail fades
}

fn progress_bar(total: i64, count: i64, color: Option<&str>) {
    let span = total - EYE_WIDTH + 1;
    let pos = triangle(count, span);
    let dir = direction(count, span);
    let mut s = String::new();
    for i in 0..total {
        eye_char(&mut s, i, pos, dir, color);
    }
    s.push_str(RESET);
    print!("{}", s);
}

fn bar_demo(delay: u64, color: &str) {
    for p in 0..=150 {
        print!("Copying: ");
        progress_bar(SIZE, p, Some(color));
        delay_ms(delay);
        print!("\r");
    }
    print!("Copying: ");
    progress_bar(SIZE, 150, None);
    println!(" Done");
}

fn main() {
    println!("Copying: 12345678901234567890123456789012345678901234567890123456789012345678901234567890");
    print!("{}", HIDE_CURSOR);
    bar_demo(100, BRIGHT_CYAN);
    bar_demo(80, BRIGHT_MAGENTA);
    bar_demo(60, BRIGHT_YELLOW);
    bar_demo(40, BRIGHT_RED);
    bar_demo(20, BRIGHT_GREEN);
    bar_demo(10, BRIGHT_BLUE);
    print!("{}", SHOW_CURSOR);
}
