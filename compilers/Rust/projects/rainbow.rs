//! rainbow.rs
//!
//! Shows the ANSI colors: a full-width bar in each of the 16 background
//! colors, then a line of text in each of the 16 foreground colors, plain,
//! bold and dim.
//! Rust version of compilers/C11/projects/rainbow.c.
//!
//! Author:   Richard Lesh

const RESET: &str = "\x1b[0m";
const BOLD: &str = "\x1b[1m";
const DIM: &str = "\x1b[2m";
const CLEAR_TO_EOL: &str = "\x1b[0K";

/// black, red, green, yellow, blue, magenta, cyan, white
const FG: [&str; 8] = ["\x1b[30m", "\x1b[31m", "\x1b[32m", "\x1b[33m", "\x1b[34m", "\x1b[35m", "\x1b[36m", "\x1b[37m"];
const FG_BRIGHT: [&str; 8] = ["\x1b[90m", "\x1b[91m", "\x1b[92m", "\x1b[93m", "\x1b[94m", "\x1b[95m", "\x1b[96m", "\x1b[97m"];
const BG: [&str; 16] = [
    "\x1b[40m", "\x1b[41m", "\x1b[42m", "\x1b[43m", "\x1b[44m", "\x1b[45m", "\x1b[46m", "\x1b[47m", //
    "\x1b[100m", "\x1b[101m", "\x1b[102m", "\x1b[103m", "\x1b[104m", "\x1b[105m", "\x1b[106m", "\x1b[107m",
];

/// a line filled with the background color
fn draw_bar(bg: &str) {
    println!("{}{}{}", bg, CLEAR_TO_EOL, RESET);
}

fn draw_text(fg: &str, modifier: &str) {
    println!("{}{}Lorem ipsum dolor sit amet, consectetur adipiscing elit{}", fg, modifier, RESET);
}

/// a heading and the eight colors of the table with the modifier
fn draw_group(title: &str, colors: &[&str; 8], modifier: &str) {
    println!("\n{}", title);
    for i in 0..8 {
        draw_text(colors[i], modifier);
    }
}

fn main() {
    for i in 0..16 {
        draw_bar(BG[i]);
    }
    draw_group("Regular", &FG, "");
    draw_group("Bright", &FG_BRIGHT, "");
    draw_group("Regular Bold", &FG, BOLD);
    draw_group("Bright Bold", &FG_BRIGHT, BOLD);
    draw_group("Regular Dim", &FG, DIM);
    draw_group("Bright Dim", &FG_BRIGHT, DIM);
}
