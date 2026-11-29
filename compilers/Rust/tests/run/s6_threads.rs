// std::thread, std::sync::{Arc, Mutex, Weak}, std::sync::atomic: the output does not
// depend on the order in which the threads run
use std::sync::atomic::{AtomicBool, AtomicI64, AtomicU32, AtomicUsize, Ordering};
use std::sync::{Arc, Mutex};
use std::thread;

static COUNTER: AtomicI64 = AtomicI64::new(0);
static TOTAL: Mutex<i64> = Mutex::new(0);

fn main() {
    let n = thread::available_parallelism().map(|n| n.get()).unwrap_or(1);
    println!("cores >= 1: {}", n >= 1);
    let shared = Arc::new(Mutex::new(Vec::new()));
    let hits = Arc::new(AtomicUsize::new(0));
    let flag = Arc::new(AtomicBool::new(false));
    let mut handles = Vec::new();
    for t in 0..4u64 {
        let shared = Arc::clone(&shared);
        let hits = hits.clone();
        let flag = flag.clone();
        handles.push(thread::spawn(move || {
            for _ in 0..500 {
                COUNTER.fetch_add(1, Ordering::SeqCst);
                hits.fetch_add(1, Ordering::Relaxed);
            }
            *TOTAL.lock().unwrap() += t as i64;
            shared.lock().unwrap().push(t);
            flag.store(true, Ordering::SeqCst);
            t * 10
        }));
    }
    let sum: u64 = handles.into_iter().map(|h| h.join().unwrap()).sum();
    let mut v = shared.lock().unwrap().clone();
    v.sort();
    println!("sum {} pushed {:?}", sum, v);
    println!("counter {} hits {} flag {}", COUNTER.load(Ordering::SeqCst), hits.load(Ordering::SeqCst), flag.load(Ordering::SeqCst));
    println!("total {}", *TOTAL.lock().unwrap());
    println!("strong {} (the clones were dropped with the threads)", Arc::strong_count(&shared));

    // compare_exchange, swap, fetch_* and the narrow types
    println!("{:?} {:?} {:?}", COUNTER.compare_exchange(2000, 1, Ordering::SeqCst, Ordering::SeqCst),
             COUNTER.compare_exchange(2000, 2, Ordering::SeqCst, Ordering::SeqCst), COUNTER);
    let a = AtomicU32::new(u32::MAX);
    println!("{} {}", a.fetch_add(2, Ordering::SeqCst), a.load(Ordering::SeqCst));
    println!("{} {}", a.swap(7, Ordering::SeqCst), a.fetch_max(9, Ordering::SeqCst));
    println!("{} {}", a.fetch_min(3, Ordering::SeqCst), a.into_inner());
    let b = AtomicBool::new(true);
    println!("{} {} {}", b.fetch_xor(true, Ordering::SeqCst), b.fetch_or(true, Ordering::SeqCst), b.load(Ordering::SeqCst));
    let r = AtomicI64::new(5).fetch_update(Ordering::SeqCst, Ordering::SeqCst, |x| if x < 10 { Some(x * 3) } else { None });
    println!("{:?}", r);

    // a thread that prints, joined inside a println!
    let h = thread::spawn(|| {
        println!("the thread prints a whole line");
        5
    });
    println!("joined {}", h.join().unwrap());
    let main_id = thread::current().id();
    println!("ids differ {}", thread::spawn(move || thread::current().id() != main_id).join().unwrap());

    // Weak, try_unwrap, try_lock
    let w = Arc::downgrade(&shared);
    println!("upgrade {} weak {}", w.upgrade().is_some(), Arc::weak_count(&shared));
    drop(shared);
    println!("after drop {}", w.upgrade().is_none());
    let one = Arc::new(String::from("only"));
    println!("{:?}", Arc::try_unwrap(one));
    let m = Mutex::new(1);
    let g = m.lock().unwrap();
    println!("try_lock while locked: {}", m.try_lock().is_err());
    drop(g);
    println!("try_lock when free: {}", m.try_lock().is_ok());
    println!("{:?}", m.into_inner());
}
