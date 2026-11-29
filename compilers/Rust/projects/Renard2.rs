//! Renard2.rs
//!
//! Prints the Renard series for every series value given.
//! Rust version of documentation/projects/Renard2.asm.
//!
//! Usage:
//!     Renard2 <series> [<series> ...]

fn print_renard(s: i64) {
    let factor = 10.0f64.powf(1.0 / s as f64);
    let mut line = format!("{}:", s);
    for i in 0..s {
        line.push_str(&format!(" {:.2}", factor.powf(i as f64)));
    }
    println!("{}", line);
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() < 2 {
        println!("You must supply a series value 5, 10, 20 or 40");
        std::process::exit(1);
    }
    for a in &argv[1..] {
        print_renard(a.parse().unwrap_or(0));
    }
}
