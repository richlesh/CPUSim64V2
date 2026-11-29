//! mandelbrot.rs
//!
//! Mandelbrot set image generator.  It renders the set as a grayscale PGM image
//! in the text (P2) format.
//! Rust version of compilers/C11/projects/mandelbrot.c.
//!
//! The C version cuts the image into bands computed by child processes made
//! with fork() and merges their files.  The Rust library has no processes, so
//! this version computes the whole image in one pass and writes filename.pgm
//! itself.
//!
//! Usage:
//!     mandelbrot x y radius escape_limit image_size filename
//!
//!     x, y         - the center of the view (floats)
//!     radius       - half the width and height of the view (float)
//!     escape_limit - the iterations after which a point counts as in the set
//!     image_size   - the width and height of the image in pixels
//!     filename     - the image is written to filename.pgm
//!
//! Example (the image of the documentation):
//!     > mandelbrot -0.748127681290498 0.09408613781852182 1e-6 10000 128 mandelbrot

use std::fs::File;
use std::io::Write;
use std::process::exit;

struct View {
    x_min: f64,
    x_max: f64,
    y_min: f64,
    y_max: f64,
    max_iteration: i64,
}

impl View {
    /// the escape time of the point (x0, y0): iterations / max_iteration, 0 if it never escapes
    fn compute_escape(&self, x0: f64, y0: f64) -> f64 {
        let (mut x, mut y, mut x2, mut y2) = (0.0f64, 0.0f64, 0.0f64, 0.0f64);
        let mut iteration = 0;
        loop {
            y = y * x * 2.0 + y0;
            x = x2 - y2 + x0;
            x2 = x * x;
            y2 = y * y;
            iteration += 1;
            if !(x2 + y2 <= 4.0 && iteration < self.max_iteration) {
                break;
            }
        }
        if iteration == self.max_iteration {
            return 0.0;
        }
        iteration as f64 / self.max_iteration as f64
    }

    /// the image as text: the levels in decimal, 20 to a line
    fn render(&self, w: i64) -> String {
        let x_width = self.x_max - self.x_min;
        let y_height = self.y_max - self.y_min;
        let mut out = String::new();
        for j in 0..w {
            for i in 0..w {
                if i != 0 {
                    out.push(if i % 20 == 0 { '\n' } else { ' ' });
                }
                let x0 = (i as f64 + 0.5) * x_width / w as f64 + self.x_min;
                let y0 = self.y_max - (j as f64 + 0.5) * y_height / w as f64;
                let level = (self.compute_escape(x0, y0) * 256.0) as i64;
                out.push_str(&level.to_string());
            }
            out.push('\n');
        }
        out
    }
}

fn main() {
    let argv: Vec<String> = std::env::args().collect();
    if argv.len() != 7 {
        println!("Syntax: mandelbrot x y radius escape_limit image_size filename");
        exit(1);
    }
    let x: f64 = argv[1].parse().unwrap_or(0.0);
    let y: f64 = argv[2].parse().unwrap_or(0.0);
    let radius: f64 = argv[3].parse().unwrap_or(0.0);
    let max_iteration: i64 = argv[4].parse().unwrap_or(0);
    let size: i64 = argv[5].parse().unwrap_or(0);
    let filename = &argv[6];
    println!("Image: {:.6}, {:.6}, {:.6}", x, y, radius);
    let view = View { x_min: x - radius, x_max: x + radius, y_min: y - radius, y_max: y + radius, max_iteration };
    println!("Image Bounds: {:.6}, {:.6}, {:.6}, {:.6}", view.x_min, view.x_max, view.y_min, view.y_max);
    let mut out = match File::create(format!("{}.pgm", filename)) {
        Ok(f) => f,
        Err(_) => {
            println!("Can't open {}.pgm...", filename);
            return;
        }
    };
    let mut image = format!("P2\n{} {}\n{}\n", size, size, 255).into_bytes();
    image.extend(view.render(size).into_bytes());
    if out.write_all(&image).is_err() {
        println!("Can't write {}.pgm...", filename);
    }
}
