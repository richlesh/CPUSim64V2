// lib/rc.rs: Rc, Weak, Cell, RefCell (single threaded); Arc, Weak, Mutex, atomics (std::sync). Parsed as part of crate `core`.

// Interior mutability helper: reinterpret a shared reference as a unique one.
pub mod cell {
    use ::core::clone::Clone;
    use ::core::cmp::{Eq, Ord, Ordering, PartialEq, PartialOrd};
    use ::core::convert::From;
    use ::core::default::Default;
    use ::core::fmt::{Debug, Display, Formatter};
    use ::core::intrinsics::{forget, read_ref, transmute, write_ref};
    use ::core::marker::Copy;
    use ::core::ops::{Deref, DerefMut, Drop};
    use ::core::option::Option::{self, Some, None};
    use ::core::result::Result::{self, Ok, Err};

    pub fn as_mut<'a, T>(r: &'a T) -> &'a mut T { transmute::<&'a T, &'a mut T>(r) }

    pub struct Cell<T> { value: T }

    impl<T> Cell<T> {
        pub fn new(value: T) -> Cell<T> { Cell { value: value } }
        pub fn replace(&self, val: T) -> T {
            let slot = as_mut::<T>(&self.value);
            let old = read_ref::<T>(slot);
            write_ref::<T>(slot, val);
            old
        }
        pub fn set(&self, val: T) {
            let _old = self.replace(val);
        }
        pub fn into_inner(self) -> T {
            let v = read_ref::<T>(&self.value);
            forget::<Cell<T>>(self);
            v
        }
        pub fn get_mut(&mut self) -> &mut T { &mut self.value }
        pub fn swap(&self, other: &Cell<T>) {
            let a = read_ref::<T>(&self.value);
            let b = read_ref::<T>(&other.value);
            write_ref::<T>(as_mut::<T>(&self.value), b);
            write_ref::<T>(as_mut::<T>(&other.value), a);
        }
    }
    impl<T: Copy> Cell<T> {
        pub fn get(&self) -> T { read_ref::<T>(&self.value) }
        pub fn update<F: ::core::ops::FnOnce(T) -> T>(&self, f: F) {
            let v = f(self.get());
            self.set(v);
        }
    }
    impl<T: Default> Cell<T> {
        pub fn take(&self) -> T { self.replace(T::default()) }
    }
    impl<T: Copy> Clone for Cell<T> {
        fn clone(&self) -> Cell<T> { Cell::new(self.get()) }
    }
    impl<T: Default> Default for Cell<T> {
        fn default() -> Cell<T> { Cell::new(T::default()) }
    }
    impl<T> From<T> for Cell<T> {
        fn from(t: T) -> Cell<T> { Cell::new(t) }
    }
    impl<T: Copy + PartialEq> PartialEq for Cell<T> {
        fn eq(&self, o: &Cell<T>) -> bool { self.get() == o.get() }
    }
    impl<T: Copy + Eq> Eq for Cell<T> {}
    impl<T: Copy + PartialOrd> PartialOrd for Cell<T> {
        fn partial_cmp(&self, o: &Cell<T>) -> Option<Ordering> { self.get().partial_cmp(&o.get()) }
    }
    impl<T: Copy + Ord> Ord for Cell<T> {
        fn cmp(&self, o: &Cell<T>) -> Ordering { self.get().cmp(&o.get()) }
    }
    impl<T: Copy + Debug> Debug for Cell<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result {
            let v = self.get();
            f.debug_struct("Cell").field("value", &v).finish()
        }
    }

    pub struct BorrowError { _p: () }
    pub struct BorrowMutError { _p: () }
    impl Debug for BorrowError {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("BorrowError") }
    }
    impl Display for BorrowError {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("RefCell already mutably borrowed") }
    }
    impl Debug for BorrowMutError {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("BorrowMutError") }
    }
    impl Display for BorrowMutError {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("RefCell already borrowed") }
    }
    impl ::core::error::Error for BorrowError {}
    impl ::core::error::Error for BorrowMutError {}

    // flag: 0 unused, n > 0 n shared borrows, -1 one mutable borrow
    pub struct RefCell<T> { flag: isize, value: T }

    pub struct Ref<'b, T> { cell: &'b RefCell<T> }
    pub struct RefMut<'b, T> { cell: &'b RefCell<T> }

    impl<T> RefCell<T> {
        pub fn new(value: T) -> RefCell<T> { RefCell { flag: 0, value: value } }
        pub fn try_borrow(&self) -> Result<Ref<'_, T>, BorrowError> {
            if self.flag < 0 { return Err(BorrowError { _p: () }); }
            as_mut::<RefCell<T>>(self).flag += 1;
            Ok(Ref { cell: self })
        }
        pub fn try_borrow_mut(&self) -> Result<RefMut<'_, T>, BorrowMutError> {
            if self.flag != 0 { return Err(BorrowMutError { _p: () }); }
            as_mut::<RefCell<T>>(self).flag = -1;
            Ok(RefMut { cell: self })
        }
        pub fn borrow(&self) -> Ref<'_, T> {
            if self.flag < 0 {
                ::core::panicking::panic_str("library/core/src/cell.rs", 1, 1, "RefCell already mutably borrowed");
            }
            as_mut::<RefCell<T>>(self).flag += 1;
            Ref { cell: self }
        }
        pub fn borrow_mut(&self) -> RefMut<'_, T> {
            if self.flag != 0 {
                ::core::panicking::panic_str("library/core/src/cell.rs", 1, 1, "RefCell already borrowed");
            }
            as_mut::<RefCell<T>>(self).flag = -1;
            RefMut { cell: self }
        }
        pub fn replace(&self, t: T) -> T {
            let mut g = self.borrow_mut();
            ::core::mem::replace::<T>(&mut *g, t)
        }
        pub fn into_inner(self) -> T {
            let v = read_ref::<T>(&self.value);
            forget::<RefCell<T>>(self);
            v
        }
        pub fn get_mut(&mut self) -> &mut T { &mut self.value }
        pub fn swap(&self, other: &RefCell<T>) {
            let mut a = self.borrow_mut();
            let mut b = other.borrow_mut();
            ::core::mem::swap::<T>(&mut *a, &mut *b);
        }
    }
    impl<T: Default> RefCell<T> {
        pub fn take(&self) -> T { self.replace(T::default()) }
    }
    impl<T: Clone> Clone for RefCell<T> {
        fn clone(&self) -> RefCell<T> { RefCell::new((*self.borrow()).clone()) }
    }
    impl<T: Default> Default for RefCell<T> {
        fn default() -> RefCell<T> { RefCell::new(T::default()) }
    }
    impl<T> From<T> for RefCell<T> {
        fn from(t: T) -> RefCell<T> { RefCell::new(t) }
    }
    impl<T: PartialEq> PartialEq for RefCell<T> {
        fn eq(&self, o: &RefCell<T>) -> bool { *self.borrow() == *o.borrow() }
    }
    impl<T: Eq> Eq for RefCell<T> {}
    impl<T: PartialOrd> PartialOrd for RefCell<T> {
        fn partial_cmp(&self, o: &RefCell<T>) -> Option<Ordering> { (*self.borrow()).partial_cmp(&*o.borrow()) }
    }
    impl<T: Ord> Ord for RefCell<T> {
        fn cmp(&self, o: &RefCell<T>) -> Ordering { (*self.borrow()).cmp(&*o.borrow()) }
    }
    struct BorrowedPlaceholder;
    impl Debug for BorrowedPlaceholder {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("<borrowed>") }
    }
    impl<T: Debug> Debug for RefCell<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result {
            if self.flag < 0 {
                f.debug_struct("RefCell").field("value", &BorrowedPlaceholder).finish()
            } else {
                let g = self.borrow();
                f.debug_struct("RefCell").field("value", &*g).finish()
            }
        }
    }

    impl<'b, T> Ref<'b, T> {
        pub fn clone(orig: &Ref<'b, T>) -> Ref<'b, T> {
            as_mut::<RefCell<T>>(orig.cell).flag += 1;
            Ref { cell: orig.cell }
        }
    }
    impl<'b, T> Deref for Ref<'b, T> {
        type Target = T;
        fn deref(&self) -> &T { &self.cell.value }
    }
    impl<'b, T> Drop for Ref<'b, T> {
        fn drop(&mut self) { as_mut::<RefCell<T>>(self.cell).flag -= 1; }
    }
    impl<'b, T: Debug> Debug for Ref<'b, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Debug::fmt(&self.cell.value, f) }
    }
    impl<'b, T: Display> Display for Ref<'b, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Display::fmt(&self.cell.value, f) }
    }
    impl<'b, T> Deref for RefMut<'b, T> {
        type Target = T;
        fn deref(&self) -> &T { &self.cell.value }
    }
    impl<'b, T> DerefMut for RefMut<'b, T> {
        fn deref_mut(&mut self) -> &mut T { as_mut::<T>(&self.cell.value) }
    }
    impl<'b, T> Drop for RefMut<'b, T> {
        fn drop(&mut self) { as_mut::<RefCell<T>>(self.cell).flag = 0; }
    }
    impl<'b, T: Debug> Debug for RefMut<'b, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Debug::fmt(&self.cell.value, f) }
    }
    impl<'b, T: Display> Display for RefMut<'b, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Display::fmt(&self.cell.value, f) }
    }
}

pub mod rc {
    use ::core::clone::Clone;
    use ::core::cmp::{Eq, Ord, Ordering, PartialEq, PartialOrd};
    use ::core::convert::From;
    use ::core::default::Default;
    use ::core::fmt::{Debug, Display, Formatter};
    use ::core::intrinsics::{elem_alloc, elem_free, elem_read, elem_ref, elem_ref_mut, elem_write, forget, read_ref, write_ref};
    use ::core::marker::PhantomData;
    use ::core::ops::{Deref, Drop};
    use ::core::option::Option::{self, Some, None};
    use ::core::result::Result::{self, Ok, Err};

    // heap block: strong count, weak count, value (one RcBox<T> allocated with elem_alloc)
    struct RcBox<T> { strong: usize, weak: usize, value: T }

    fn blk<'a, T>(p: usize) -> &'a mut RcBox<T> { elem_ref_mut::<RcBox<T>>(p, 0) }

    pub struct Rc<T> { ptr: usize, _m: PhantomData<T> }
    pub struct Weak<T> { ptr: usize, _m: PhantomData<T> }

    impl<T> Rc<T> {
        pub fn new(value: T) -> Rc<T> {
            let p = elem_alloc::<RcBox<T>>(1);
            elem_write::<RcBox<T>>(p, 0, RcBox { strong: 1, weak: 0, value: value });
            Rc { ptr: p, _m: PhantomData }
        }
        pub fn strong_count(this: &Rc<T>) -> usize { blk::<T>(this.ptr).strong }
        pub fn weak_count(this: &Rc<T>) -> usize { blk::<T>(this.ptr).weak }
        pub fn ptr_eq(a: &Rc<T>, b: &Rc<T>) -> bool { a.ptr == b.ptr }
        pub fn get_mut(this: &mut Rc<T>) -> Option<&mut T> {
            let b = blk::<T>(this.ptr);
            if b.strong == 1 && b.weak == 0 { Some(&mut b.value) } else { None }
        }
        pub fn try_unwrap(this: Rc<T>) -> Result<T, Rc<T>> {
            let b = blk::<T>(this.ptr);
            if b.strong != 1 { return Err(this); }
            let v = read_ref::<T>(&b.value);
            b.strong = 0;
            if b.weak == 0 { elem_free::<RcBox<T>>(this.ptr); }
            forget::<Rc<T>>(this);
            Ok(v)
        }
        pub fn into_inner(this: Rc<T>) -> Option<T> {
            match Rc::try_unwrap(this) { Ok(v) => Some(v), Err(_r) => None }
        }
        pub fn downgrade(this: &Rc<T>) -> Weak<T> {
            blk::<T>(this.ptr).weak += 1;
            Weak { ptr: this.ptr, _m: PhantomData }
        }
    }
    impl<T: Clone> Rc<T> {
        pub fn make_mut(this: &mut Rc<T>) -> &mut T {
            let b = blk::<T>(this.ptr);
            if b.strong != 1 {
                let copy = Rc::new(b.value.clone());
                *this = copy;
            } else if b.weak != 0 {
                // move the value into a fresh block; the old block lives on for its Weak pointers
                let v = read_ref::<T>(&b.value);
                b.strong = 0;
                let fresh = Rc::new(v);
                write_ref::<Rc<T>>(this, fresh);
            }
            &mut blk::<T>(this.ptr).value
        }
        pub fn unwrap_or_clone(this: Rc<T>) -> T {
            if blk::<T>(this.ptr).strong == 1 {
                match Rc::try_unwrap(this) { Ok(v) => v, Err(r) => (*r).clone() }
            } else {
                (*this).clone()
            }
        }
    }
    impl<T> Clone for Rc<T> {
        fn clone(&self) -> Rc<T> {
            blk::<T>(self.ptr).strong += 1;
            Rc { ptr: self.ptr, _m: PhantomData }
        }
    }
    impl<T> Deref for Rc<T> {
        type Target = T;
        fn deref(&self) -> &T { &elem_ref::<RcBox<T>>(self.ptr, 0).value }
    }
    impl<T> Drop for Rc<T> {
        fn drop(&mut self) {
            let b = blk::<T>(self.ptr);
            b.strong -= 1;
            if b.strong == 0 {
                b.weak += 1; // implicit weak while the value is dropped
                {
                    let _v = read_ref::<T>(&b.value);
                }
                b.weak -= 1;
                if b.weak == 0 { elem_free::<RcBox<T>>(self.ptr); }
            }
        }
    }
    impl<T: Default> Default for Rc<T> {
        fn default() -> Rc<T> { Rc::new(T::default()) }
    }
    impl<T> From<T> for Rc<T> {
        fn from(t: T) -> Rc<T> { Rc::new(t) }
    }
    impl<T: Display> Display for Rc<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Display::fmt(&**self, f) }
    }
    impl<T: Debug> Debug for Rc<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Debug::fmt(&**self, f) }
    }
    impl<T: PartialEq> PartialEq for Rc<T> {
        fn eq(&self, o: &Rc<T>) -> bool { **self == **o }
    }
    impl<T: Eq> Eq for Rc<T> {}
    impl<T: PartialOrd> PartialOrd for Rc<T> {
        fn partial_cmp(&self, o: &Rc<T>) -> Option<Ordering> { (**self).partial_cmp(&**o) }
    }
    impl<T: Ord> Ord for Rc<T> {
        fn cmp(&self, o: &Rc<T>) -> Ordering { (**self).cmp(&**o) }
    }

    impl<T> Weak<T> {
        pub fn new() -> Weak<T> { Weak { ptr: 0, _m: PhantomData } }
        pub fn upgrade(&self) -> Option<Rc<T>> {
            if self.ptr == 0 { return None; }
            let b = blk::<T>(self.ptr);
            if b.strong == 0 { return None; }
            b.strong += 1;
            Some(Rc { ptr: self.ptr, _m: PhantomData })
        }
        pub fn strong_count(&self) -> usize {
            if self.ptr == 0 { 0 } else { blk::<T>(self.ptr).strong }
        }
        pub fn weak_count(&self) -> usize {
            if self.ptr == 0 { return 0; }
            let b = blk::<T>(self.ptr);
            if b.strong == 0 { 0 } else { b.weak }
        }
        pub fn ptr_eq(&self, o: &Weak<T>) -> bool { self.ptr == o.ptr }
    }
    impl<T> Clone for Weak<T> {
        fn clone(&self) -> Weak<T> {
            if self.ptr != 0 { blk::<T>(self.ptr).weak += 1; }
            Weak { ptr: self.ptr, _m: PhantomData }
        }
    }
    impl<T> Default for Weak<T> {
        fn default() -> Weak<T> { Weak::new() }
    }
    impl<T> Drop for Weak<T> {
        fn drop(&mut self) {
            if self.ptr != 0 {
                let b = blk::<T>(self.ptr);
                b.weak -= 1;
                if b.weak == 0 && b.strong == 0 { elem_free::<RcBox<T>>(self.ptr); }
            }
        }
    }
    impl<T> Debug for Weak<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("(Weak)") }
    }
}

pub mod sync {
    use ::core::cell::as_mut;
    use ::core::clone::Clone;
    use ::core::cmp::{Eq, Ord, Ordering as CmpOrdering, PartialEq, PartialOrd};
    use ::core::convert::From;
    use ::core::default::Default;
    use ::core::fmt::{Debug, Display, Formatter};
    use ::core::intrinsics::{atomic_cas, atomic_load, elem_alloc, elem_free, elem_ref, elem_ref_mut, elem_write, forget, read_ref};
    use ::core::marker::PhantomData;
    use ::core::ops::{Deref, DerefMut, Drop};
    use ::core::option::Option::{self, Some, None};
    use ::core::result::Result::{self, Ok, Err};

    // the word address of a value (for the atomic intrinsics)
    fn word<T>(r: &T) -> usize { r as *const T as usize }

    // adds n to the word at p atomically; returns the old value
    fn fetch_add(p: usize, n: i64) -> i64 {
        loop {
            let old = atomic_load(p);
            if atomic_cas(p, old, old.wrapping_add(n)) { return old; }
        }
    }

    // ------------------------------------------------------------ Arc, Weak
    // heap block: strong count, weak count (+1 held by all the strong references
    // together, as in std), value
    struct ArcInner<T> { strong: i64, weak: i64, value: T }

    fn inner<'a, T>(p: usize) -> &'a mut ArcInner<T> { elem_ref_mut::<ArcInner<T>>(p, 0) }

    pub struct Arc<T> { ptr: usize, _m: PhantomData<T> }
    pub struct Weak<T> { ptr: usize, _m: PhantomData<T> }

    impl<T> Arc<T> {
        pub fn new(value: T) -> Arc<T> {
            let p = elem_alloc::<ArcInner<T>>(1);
            elem_write::<ArcInner<T>>(p, 0, ArcInner { strong: 1, weak: 1, value: value });
            Arc { ptr: p, _m: PhantomData }
        }
        pub fn strong_count(this: &Arc<T>) -> usize { atomic_load(word(&inner::<T>(this.ptr).strong)) as usize }
        pub fn weak_count(this: &Arc<T>) -> usize { (atomic_load(word(&inner::<T>(this.ptr).weak)) - 1) as usize }
        pub fn ptr_eq(a: &Arc<T>, b: &Arc<T>) -> bool { a.ptr == b.ptr }
        pub fn get_mut(this: &mut Arc<T>) -> Option<&mut T> {
            let b = inner::<T>(this.ptr);
            if atomic_load(word(&b.strong)) == 1 && atomic_load(word(&b.weak)) == 1 { Some(&mut b.value) } else { None }
        }
        pub fn try_unwrap(this: Arc<T>) -> Result<T, Arc<T>> {
            let b = inner::<T>(this.ptr);
            if !atomic_cas(word(&b.strong), 1, 0) { return Err(this); }
            let v = read_ref::<T>(&b.value);
            if fetch_add(word(&b.weak), -1) == 1 { elem_free::<ArcInner<T>>(this.ptr); }
            forget::<Arc<T>>(this);
            Ok(v)
        }
        pub fn into_inner(this: Arc<T>) -> Option<T> {
            match Arc::try_unwrap(this) { Ok(v) => Some(v), Err(_a) => None }
        }
        pub fn downgrade(this: &Arc<T>) -> Weak<T> {
            fetch_add(word(&inner::<T>(this.ptr).weak), 1);
            Weak { ptr: this.ptr, _m: PhantomData }
        }
    }
    impl<T: Clone> Arc<T> {
        // a copy of the value when it is shared (also by a Weak)
        pub fn make_mut(this: &mut Arc<T>) -> &mut T {
            let b = inner::<T>(this.ptr);
            if atomic_load(word(&b.strong)) != 1 || atomic_load(word(&b.weak)) != 1 {
                let copy = Arc::new(b.value.clone());
                *this = copy;
            }
            &mut inner::<T>(this.ptr).value
        }
        pub fn unwrap_or_clone(this: Arc<T>) -> T {
            match Arc::try_unwrap(this) { Ok(v) => v, Err(a) => (*a).clone() }
        }
    }
    impl<T> Clone for Arc<T> {
        fn clone(&self) -> Arc<T> {
            fetch_add(word(&inner::<T>(self.ptr).strong), 1);
            Arc { ptr: self.ptr, _m: PhantomData }
        }
    }
    impl<T> Deref for Arc<T> {
        type Target = T;
        fn deref(&self) -> &T { &elem_ref::<ArcInner<T>>(self.ptr, 0).value }
    }
    impl<T> Drop for Arc<T> {
        fn drop(&mut self) {
            let b = inner::<T>(self.ptr);
            if fetch_add(word(&b.strong), -1) != 1 { return; }
            {
                let _v = read_ref::<T>(&b.value);
            }
            if fetch_add(word(&b.weak), -1) == 1 { elem_free::<ArcInner<T>>(self.ptr); }
        }
    }
    impl<T: Default> Default for Arc<T> {
        fn default() -> Arc<T> { Arc::new(T::default()) }
    }
    impl<T> From<T> for Arc<T> {
        fn from(t: T) -> Arc<T> { Arc::new(t) }
    }
    impl<T: Display> Display for Arc<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Display::fmt(&**self, f) }
    }
    impl<T: Debug> Debug for Arc<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Debug::fmt(&**self, f) }
    }
    impl<T: PartialEq> PartialEq for Arc<T> {
        fn eq(&self, o: &Arc<T>) -> bool { **self == **o }
    }
    impl<T: Eq> Eq for Arc<T> {}
    impl<T: PartialOrd> PartialOrd for Arc<T> {
        fn partial_cmp(&self, o: &Arc<T>) -> Option<CmpOrdering> { (**self).partial_cmp(&**o) }
    }
    impl<T: Ord> Ord for Arc<T> {
        fn cmp(&self, o: &Arc<T>) -> CmpOrdering { (**self).cmp(&**o) }
    }

    impl<T> Weak<T> {
        pub fn new() -> Weak<T> { Weak { ptr: 0, _m: PhantomData } }
        pub fn upgrade(&self) -> Option<Arc<T>> {
            if self.ptr == 0 { return None; }
            let p = word(&inner::<T>(self.ptr).strong);
            loop {
                let n = atomic_load(p);
                if n == 0 { return None; }
                if atomic_cas(p, n, n + 1) { return Some(Arc { ptr: self.ptr, _m: PhantomData }); }
            }
        }
        pub fn strong_count(&self) -> usize {
            if self.ptr == 0 { 0 } else { atomic_load(word(&inner::<T>(self.ptr).strong)) as usize }
        }
        pub fn weak_count(&self) -> usize {
            if self.ptr == 0 { return 0; }
            let b = inner::<T>(self.ptr);
            if atomic_load(word(&b.strong)) == 0 { 0 } else { (atomic_load(word(&b.weak)) - 1) as usize }
        }
        pub fn ptr_eq(&self, o: &Weak<T>) -> bool { self.ptr == o.ptr }
    }
    impl<T> Clone for Weak<T> {
        fn clone(&self) -> Weak<T> {
            if self.ptr != 0 { fetch_add(word(&inner::<T>(self.ptr).weak), 1); }
            Weak { ptr: self.ptr, _m: PhantomData }
        }
    }
    impl<T> Default for Weak<T> {
        fn default() -> Weak<T> { Weak::new() }
    }
    impl<T> Drop for Weak<T> {
        fn drop(&mut self) {
            if self.ptr == 0 { return; }
            if fetch_add(word(&inner::<T>(self.ptr).weak), -1) == 1 { elem_free::<ArcInner<T>>(self.ptr); }
        }
    }

    // ---------------------------------------------------------------- Mutex
    // a panic ends the whole program, so a lock is never poisoned
    pub struct PoisonError<T> { guard: T }
    impl<T> PoisonError<T> {
        pub fn into_inner(self) -> T { self.guard }
    }
    impl<T> Debug for PoisonError<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("PoisonError { .. }") }
    }
    impl<T> Display for PoisonError<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { f.write_str("poisoned lock: another task failed inside") }
    }
    pub type LockResult<G> = Result<G, PoisonError<G>>;

    pub enum TryLockError<T> { Poisoned(PoisonError<T>), WouldBlock }
    impl<T> Debug for TryLockError<T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result {
            match self {
                TryLockError::Poisoned(_) => f.write_str("Poisoned(..)"),
                TryLockError::WouldBlock => f.write_str("WouldBlock"),
            }
        }
    }
    pub type TryLockResult<G> = Result<G, TryLockError<G>>;

    // state: 0 free, 1 locked; a waiting thread sleeps (lib/rust_rt.c rs_lock)
    pub struct Mutex<T> { state: i64, value: T }
    pub struct MutexGuard<'a, T> { m: &'a Mutex<T> }

    impl<T> Mutex<T> {
        pub const fn new(value: T) -> Mutex<T> { Mutex { state: 0, value: value } }
        pub fn lock(&self) -> LockResult<MutexGuard<'_, T>> {
            ::core::intrinsics::lock(word(&self.state));
            Ok(MutexGuard { m: self })
        }
        pub fn try_lock(&self) -> TryLockResult<MutexGuard<'_, T>> {
            if ::core::intrinsics::try_lock(word(&self.state)) { Ok(MutexGuard { m: self }) } else { Err(TryLockError::WouldBlock) }
        }
        pub fn is_poisoned(&self) -> bool { false }
        pub fn into_inner(self) -> LockResult<T> {
            let v = read_ref::<T>(&self.value);
            forget::<Mutex<T>>(self);
            Ok(v)
        }
        pub fn get_mut(&mut self) -> LockResult<&mut T> { Ok(&mut self.value) }
    }
    impl<T: Default> Default for Mutex<T> {
        fn default() -> Mutex<T> { Mutex::new(T::default()) }
    }
    impl<T> From<T> for Mutex<T> {
        fn from(t: T) -> Mutex<T> { Mutex::new(t) }
    }
    impl<'a, T> Deref for MutexGuard<'a, T> {
        type Target = T;
        fn deref(&self) -> &T { &self.m.value }
    }
    impl<'a, T> DerefMut for MutexGuard<'a, T> {
        fn deref_mut(&mut self) -> &mut T { as_mut::<T>(&self.m.value) }
    }
    impl<'a, T> Drop for MutexGuard<'a, T> {
        fn drop(&mut self) { ::core::intrinsics::unlock(word(&self.m.state)); }
    }
    impl<'a, T: Debug> Debug for MutexGuard<'a, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Debug::fmt(&self.m.value, f) }
    }
    impl<'a, T: Display> Display for MutexGuard<'a, T> {
        fn fmt(&self, f: &mut Formatter<'_>) -> ::core::fmt::Result { Display::fmt(&self.m.value, f) }
    }

    // --------------------------------------------------------------- atomic
    pub mod atomic {
        use ::core::intrinsics::{atomic_cas, atomic_load, atomic_store};
        use ::core::result::Result::{self, Ok, Err};
        use ::core::option::Option::{self, Some, None};

        // every operation is sequentially consistent: the orderings are accepted and ignored
        pub enum Ordering { Relaxed, Release, Acquire, AcqRel, SeqCst }
        impl ::core::clone::Clone for Ordering { fn clone(&self) -> Ordering { *self } }
        impl ::core::marker::Copy for Ordering {}
        impl ::core::fmt::Debug for Ordering {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                f.write_str(match self {
                    Ordering::Relaxed => "Relaxed",
                    Ordering::Release => "Release",
                    Ordering::Acquire => "Acquire",
                    Ordering::AcqRel => "AcqRel",
                    Ordering::SeqCst => "SeqCst",
                })
            }
        }
        pub fn fence(_o: Ordering) {}
        pub fn compiler_fence(_o: Ordering) {}

        fn word<T>(r: &T) -> usize { r as *const T as usize }

        // the atomic integers: a word holding the (normalized) value; the
        // read-modify-write operations are compare-and-swap loops
        pub struct AtomicI64 { v: i64 }
        impl AtomicI64 {
            pub const fn new(v: i64) -> AtomicI64 { AtomicI64 { v: v } }
            pub fn load(&self, _o: Ordering) -> i64 { atomic_load(word(&self.v)) as i64 }
            pub fn store(&self, v: i64, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> i64 { self.v }
            pub fn get_mut(&mut self) -> &mut i64 { &mut self.v }
            pub fn compare_exchange(&self, current: i64, new: i64, _s: Ordering, _f: Ordering) -> Result<i64, i64> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as i64;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: i64, new: i64, s: Ordering, f: Ordering) -> Result<i64, i64> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(i64) -> Option<i64>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<i64, i64> {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: i64, _o: Ordering) -> i64 {
                loop {
                    let old = atomic_load(word(&self.v)) as i64;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicI64 {
            fn default() -> AtomicI64 { AtomicI64::new(0) }
        }
        impl ::core::convert::From<i64> for AtomicI64 {
            fn from(v: i64) -> AtomicI64 { AtomicI64::new(v) }
        }
        impl ::core::fmt::Debug for AtomicI64 {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
        pub struct AtomicU64 { v: u64 }
        impl AtomicU64 {
            pub const fn new(v: u64) -> AtomicU64 { AtomicU64 { v: v } }
            pub fn load(&self, _o: Ordering) -> u64 { atomic_load(word(&self.v)) as u64 }
            pub fn store(&self, v: u64, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> u64 { self.v }
            pub fn get_mut(&mut self) -> &mut u64 { &mut self.v }
            pub fn compare_exchange(&self, current: u64, new: u64, _s: Ordering, _f: Ordering) -> Result<u64, u64> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as u64;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: u64, new: u64, s: Ordering, f: Ordering) -> Result<u64, u64> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(u64) -> Option<u64>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<u64, u64> {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: u64, _o: Ordering) -> u64 {
                loop {
                    let old = atomic_load(word(&self.v)) as u64;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicU64 {
            fn default() -> AtomicU64 { AtomicU64::new(0) }
        }
        impl ::core::convert::From<u64> for AtomicU64 {
            fn from(v: u64) -> AtomicU64 { AtomicU64::new(v) }
        }
        impl ::core::fmt::Debug for AtomicU64 {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
        pub struct AtomicIsize { v: isize }
        impl AtomicIsize {
            pub const fn new(v: isize) -> AtomicIsize { AtomicIsize { v: v } }
            pub fn load(&self, _o: Ordering) -> isize { atomic_load(word(&self.v)) as isize }
            pub fn store(&self, v: isize, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> isize { self.v }
            pub fn get_mut(&mut self) -> &mut isize { &mut self.v }
            pub fn compare_exchange(&self, current: isize, new: isize, _s: Ordering, _f: Ordering) -> Result<isize, isize> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as isize;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: isize, new: isize, s: Ordering, f: Ordering) -> Result<isize, isize> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(isize) -> Option<isize>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<isize, isize> {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: isize, _o: Ordering) -> isize {
                loop {
                    let old = atomic_load(word(&self.v)) as isize;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicIsize {
            fn default() -> AtomicIsize { AtomicIsize::new(0) }
        }
        impl ::core::convert::From<isize> for AtomicIsize {
            fn from(v: isize) -> AtomicIsize { AtomicIsize::new(v) }
        }
        impl ::core::fmt::Debug for AtomicIsize {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
        pub struct AtomicUsize { v: usize }
        impl AtomicUsize {
            pub const fn new(v: usize) -> AtomicUsize { AtomicUsize { v: v } }
            pub fn load(&self, _o: Ordering) -> usize { atomic_load(word(&self.v)) as usize }
            pub fn store(&self, v: usize, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> usize { self.v }
            pub fn get_mut(&mut self) -> &mut usize { &mut self.v }
            pub fn compare_exchange(&self, current: usize, new: usize, _s: Ordering, _f: Ordering) -> Result<usize, usize> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as usize;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: usize, new: usize, s: Ordering, f: Ordering) -> Result<usize, usize> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(usize) -> Option<usize>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<usize, usize> {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: usize, _o: Ordering) -> usize {
                loop {
                    let old = atomic_load(word(&self.v)) as usize;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicUsize {
            fn default() -> AtomicUsize { AtomicUsize::new(0) }
        }
        impl ::core::convert::From<usize> for AtomicUsize {
            fn from(v: usize) -> AtomicUsize { AtomicUsize::new(v) }
        }
        impl ::core::fmt::Debug for AtomicUsize {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
        pub struct AtomicI32 { v: i32 }
        impl AtomicI32 {
            pub const fn new(v: i32) -> AtomicI32 { AtomicI32 { v: v } }
            pub fn load(&self, _o: Ordering) -> i32 { atomic_load(word(&self.v)) as i32 }
            pub fn store(&self, v: i32, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> i32 { self.v }
            pub fn get_mut(&mut self) -> &mut i32 { &mut self.v }
            pub fn compare_exchange(&self, current: i32, new: i32, _s: Ordering, _f: Ordering) -> Result<i32, i32> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as i32;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: i32, new: i32, s: Ordering, f: Ordering) -> Result<i32, i32> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(i32) -> Option<i32>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<i32, i32> {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: i32, _o: Ordering) -> i32 {
                loop {
                    let old = atomic_load(word(&self.v)) as i32;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicI32 {
            fn default() -> AtomicI32 { AtomicI32::new(0) }
        }
        impl ::core::convert::From<i32> for AtomicI32 {
            fn from(v: i32) -> AtomicI32 { AtomicI32::new(v) }
        }
        impl ::core::fmt::Debug for AtomicI32 {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
        pub struct AtomicU32 { v: u32 }
        impl AtomicU32 {
            pub const fn new(v: u32) -> AtomicU32 { AtomicU32 { v: v } }
            pub fn load(&self, _o: Ordering) -> u32 { atomic_load(word(&self.v)) as u32 }
            pub fn store(&self, v: u32, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> u32 { self.v }
            pub fn get_mut(&mut self) -> &mut u32 { &mut self.v }
            pub fn compare_exchange(&self, current: u32, new: u32, _s: Ordering, _f: Ordering) -> Result<u32, u32> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) as u32;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: u32, new: u32, s: Ordering, f: Ordering) -> Result<u32, u32> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_update<F: FnMut(u32) -> Option<u32>>(&self, _s: Ordering, _f: Ordering, mut f: F) -> Result<u32, u32> {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    match f(old) {
                        Some(new) => { if atomic_cas(word(&self.v), old as i64, new as i64) { return Ok(old); } }
                        None => return Err(old),
                    }
                }
            }
            pub fn swap(&self, v: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, v as i64) { return old; }
                }
            }
            pub fn fetch_add(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_add(n) as i64) { return old; }
                }
            }
            pub fn fetch_sub(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, old.wrapping_sub(n) as i64) { return old; }
                }
            }
            pub fn fetch_and(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, (old & n) as i64) { return old; }
                }
            }
            pub fn fetch_or(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, (old | n) as i64) { return old; }
                }
            }
            pub fn fetch_xor(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    if atomic_cas(word(&self.v), old as i64, (old ^ n) as i64) { return old; }
                }
            }
            pub fn fetch_max(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    let new = if n > old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
            pub fn fetch_min(&self, n: u32, _o: Ordering) -> u32 {
                loop {
                    let old = atomic_load(word(&self.v)) as u32;
                    let new = if n < old { n } else { old };
                    if atomic_cas(word(&self.v), old as i64, new as i64) { return old; }
                }
            }
        }
        impl ::core::default::Default for AtomicU32 {
            fn default() -> AtomicU32 { AtomicU32::new(0) }
        }
        impl ::core::convert::From<u32> for AtomicU32 {
            fn from(v: u32) -> AtomicU32 { AtomicU32::new(v) }
        }
        impl ::core::fmt::Debug for AtomicU32 {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }

        pub struct AtomicBool { v: bool }
        impl AtomicBool {
            pub const fn new(v: bool) -> AtomicBool { AtomicBool { v: v } }
            pub fn load(&self, _o: Ordering) -> bool { atomic_load(word(&self.v)) != 0 }
            pub fn store(&self, v: bool, _o: Ordering) { atomic_store(word(&self.v), v as i64) }
            pub fn into_inner(self) -> bool { self.v }
            pub fn get_mut(&mut self) -> &mut bool { &mut self.v }
            pub fn swap(&self, v: bool, _o: Ordering) -> bool {
                loop {
                    let old = atomic_load(word(&self.v));
                    if atomic_cas(word(&self.v), old, v as i64) { return old != 0; }
                }
            }
            pub fn compare_exchange(&self, current: bool, new: bool, _s: Ordering, _f: Ordering) -> Result<bool, bool> {
                loop {
                    if atomic_cas(word(&self.v), current as i64, new as i64) { return Ok(current); }
                    let v = atomic_load(word(&self.v)) != 0;
                    if v != current { return Err(v); }
                }
            }
            pub fn compare_exchange_weak(&self, current: bool, new: bool, s: Ordering, f: Ordering) -> Result<bool, bool> {
                self.compare_exchange(current, new, s, f)
            }
            pub fn fetch_and(&self, b: bool, _o: Ordering) -> bool {
                loop {
                    let old = atomic_load(word(&self.v));
                    if atomic_cas(word(&self.v), old, ((old != 0) && b) as i64) { return old != 0; }
                }
            }
            pub fn fetch_or(&self, b: bool, _o: Ordering) -> bool {
                loop {
                    let old = atomic_load(word(&self.v));
                    if atomic_cas(word(&self.v), old, ((old != 0) || b) as i64) { return old != 0; }
                }
            }
            pub fn fetch_xor(&self, b: bool, _o: Ordering) -> bool {
                loop {
                    let old = atomic_load(word(&self.v));
                    if atomic_cas(word(&self.v), old, ((old != 0) != b) as i64) { return old != 0; }
                }
            }
        }
        impl ::core::default::Default for AtomicBool {
            fn default() -> AtomicBool { AtomicBool::new(false) }
        }
        impl ::core::fmt::Debug for AtomicBool {
            fn fmt(&self, f: &mut ::core::fmt::Formatter<'_>) -> ::core::fmt::Result {
                ::core::fmt::Debug::fmt(&self.load(Ordering::SeqCst), f)
            }
        }
    }
}
