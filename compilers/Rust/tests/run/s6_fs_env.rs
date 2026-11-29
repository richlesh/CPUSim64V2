// std::fs::File, std::env::var, std::thread::sleep, Stdout::flush
use std::fs::File;
use std::io::{Read, Write};
use std::time::Duration;

fn main() {
    let path = "/tmp/cpusim64_s6_fs_env.tmp";
    {
        let mut f = File::create(path).unwrap();
        f.write_all(b"line one\n\xff\x00binary\n").unwrap();
        f.write_all("héllo\n".as_bytes()).unwrap();
    } // closed here
    let mut data = Vec::new();
    File::open(path).unwrap().read_to_end(&mut data).unwrap();
    println!("{} bytes, byte 9 = {}, byte 10 = {}", data.len(), data[9], data[10]);
    let mut s = String::new();
    let mut f = File::open(path).unwrap();
    let mut first = [0u8; 4];
    println!("read {} {:?}", f.read(&mut first).unwrap(), &first);
    println!("{}", File::open("/tmp/cpusim64_no_such_dir/x").is_err());
    println!("{}", File::create("/tmp/cpusim64_no_such_dir/x").is_err());
    let _ = std::str::from_utf8(&data[19..]).map(|t| s.push_str(t));
    print!("{}", s);
    println!("{}", std::env::var("CPUSIM64_SURELY_UNSET_VARIABLE").is_err());
    std::thread::sleep(Duration::from_millis(20));
    print!("flushed ");
    std::io::stdout().flush().unwrap();
    println!("{}", Duration::from_secs(2).as_millis());
}
