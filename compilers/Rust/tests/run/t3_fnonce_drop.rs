// a closure called by value (FnOnce) drops the captures it does not move out
use std::rc::Rc;

struct D(&'static str);
impl Drop for D {
    fn drop(&mut self) {
        println!("drop {}", self.0);
    }
}

fn once<T, F: FnOnce() -> T>(f: F) -> T {
    f()
}

fn main() {
    let a = D("a");
    let b = D("b");
    let r = once(move || {
        let _x = &b;
        a
    }); // a is moved out, b is dropped at the end of the call
    println!("got {}", r.0);
    let c = D("c");
    let k = move || {
        let _y = &c;
        1
    };
    println!("not called {}", k());
    drop(k);
    let e = D("e");
    let v = once(move || {
        drop(e);
        7
    });
    println!("v {}", v);
    let s = String::from("text");
    println!("n {}", once(move || s.len()));
    let rc = Rc::new(1);
    let rc2 = rc.clone();
    println!("{}", once(move || *rc2 + 1));
    println!("count {}", Rc::strong_count(&rc));
    let opt = Some(D("in option"));
    let m = opt.map(|d| d.0.len());
    println!("mapped {:?}", m);
    println!("end");
}
