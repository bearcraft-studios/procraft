//! What opening an artwork holds (#551): a tablet of 6 GB with 1.2 GB free closed the app opening
//! 20 layers of 4000 px square. A save as the artwork was left while it opened made a second
//! canvas beside the one being made, both on the GPU at once; and the layers that went on the GPU
//! were as many as the device's budget held, whatever the system had free.

use std::cell::RefCell;
use std::path::{Path, PathBuf};
use std::rc::Rc;

use procraft_engine::document::{Document, LayerId};
use procraft_engine::view::View;
use procraft_gpu::Gpu;

use crate::CanvasSession;
use crate::layers::{CANVAS_LAYERS, TEST_RESIDENT_BUDGET};

const MB: f64 = (1u64 << 20) as f64;

/// Layer `k`'s pixels, premultiplied: squares of colour and holes, a different picture for each.
fn layer_pixels(w: u32, h: u32, k: usize) -> Vec<u8> {
    let mut px = vec![0u8; w as usize * h as usize * 4];
    for (i, p) in px.as_chunks_mut::<4>().0.iter_mut().enumerate() {
        let (x, y) = (i % w as usize, i / w as usize);
        if !(x / 16 + y / 16 + k).is_multiple_of(3) {
            let a = 255u8;
            *p = [(x * 7 + k * 40) as u8 & a, (y * 5) as u8 & a, (k * 30) as u8, a];
        }
    }
    px
}

/// An artwork of `n` layers `w` × `h` saved into a folder of its own, as the gallery keeps it: the
/// folder and each layer's id and pixels, bottom first.
fn saved_artwork(name: &str, w: u32, h: u32, n: usize) -> (PathBuf, Vec<(LayerId, Vec<u8>)>) {
    let dir = std::env::temp_dir().join(format!("procraft-{name}-{}", std::process::id()));
    let _ = std::fs::remove_dir_all(&dir);
    let mut doc = Document::new(w, h);
    let mut ids = vec![doc.current()];
    for _ in 1..n {
        ids.push(doc.add_layer());
    }
    let layers: Vec<(LayerId, Vec<u8>)> = ids.iter().enumerate().map(|(k, id)| (*id, layer_pixels(w, h, k))).collect();
    let s = CanvasSession::with_document(doc, "Opening".to_owned(), layers.clone());
    s.save(dir.to_string_lossy().into_owned()).unwrap();
    (dir, layers)
}

/// Every layer file in `dir`, by name, as it is.
fn layer_files(dir: &Path) -> Vec<(String, Vec<u8>)> {
    let mut files: Vec<(String, Vec<u8>)> = std::fs::read_dir(dir.join("layers"))
        .unwrap()
        .flatten()
        .map(|e| (e.file_name().to_string_lossy().into_owned(), std::fs::read(e.path()).unwrap()))
        .collect();
    files.sort();
    files
}

/// `dir`'s artwork opened as the gallery opens it, shown whole in a window its size on `gpu`,
/// its canvas not made yet.
fn opened(dir: &Path, gpu: &Gpu) -> std::sync::Arc<CanvasSession> {
    let s = CanvasSession::open(dir.to_string_lossy().into_owned()).unwrap();
    {
        let mut st = s.shared.lock();
        let (w, h) = (st.doc.width(), st.doc.height());
        st.window_size = (w, h);
        st.view = Some(View::fit((w, h), (w, h)));
        st.gpu = Some(gpu.clone());
    }
    s
}

/// Whether each layer of `s`'s canvas holds what was painted on it (`layers`).
fn holds(s: &CanvasSession, layers: &[(LayerId, Vec<u8>)]) -> bool {
    let st = s.shared.lock();
    let (Some(c), Some(gpu)) = (st.canvas.as_ref(), st.gpu.as_ref()) else { return false };
    layers.iter().all(|(id, px)| c.read_layer(gpu, *id).is_ok_and(|read| read == *px))
}

/// What happened as the artwork was saved while its canvas was being made: whether the session
/// had a canvas of its own then, and the GPU's textures of the two (the one being made, and
/// any other).
#[derive(Clone, Copy, Debug)]
struct Midway {
    other_canvas: bool,
    making_bytes: u64,
    other_bytes: u64,
}

/// Opens `layers`' artwork in `dir` with the canvas made as the render thread makes it; once its
/// third layer is up, saves it into its folder as leaving the artwork does (and lets the canvas
/// go after, with `leave`). What happened then.
fn saved_as_it_opens(dir: &Path, gpu: &Gpu, leave: bool) -> (std::sync::Arc<CanvasSession>, Midway) {
    let s = opened(dir, gpu);
    let seen: Rc<RefCell<Option<Midway>>> = Rc::new(RefCell::new(None));
    let (saver, noted, path) = (s.clone(), seen.clone(), dir.to_string_lossy().into_owned());
    crate::AFTER_LAYER_PUT.with(|a| {
        *a.borrow_mut() = Some(Box::new(move |i: usize, making: &procraft_gpu::Canvas| {
            if i != 2 {
                return;
            }
            saver.save(path.clone()).unwrap();
            let st = saver.shared.lock();
            *noted.borrow_mut() = Some(Midway {
                other_canvas: st.canvas.is_some(),
                making_bytes: making.texture_bytes(),
                other_bytes: st.canvas.as_ref().map_or(0, |c| c.texture_bytes()),
            });
            drop(st);
            if leave {
                saver.release_canvas();
            }
        }));
    });
    s.shared.make_canvas();
    crate::AFTER_LAYER_PUT.with(|a| *a.borrow_mut() = None);
    let midway = seen.borrow().expect("saved as it opened");
    (s, midway)
}

/// #551: a save while the canvas is still being made on another thread (leaving the artwork as it
/// opens) makes no second canvas beside it, so the artwork's layers are never on the GPU twice
/// over; the save leaves the layers' files as they are, and the canvas made after holds every
/// layer as painted. Left as it opens, no canvas is kept after, and the artwork opens as it was.
#[test]
fn a_save_as_an_artwork_opens_makes_no_second_canvas() {
    let Ok(gpu) = Gpu::headless() else { return };
    let (w, h, n) = (256, 256, 8);
    let (dir, layers) = saved_artwork("opening-saved", w, h, n);
    let files = layer_files(&dir);

    let (s, midway) = saved_as_it_opens(&dir, &gpu, false);
    let one = s.shared.lock().canvas.as_ref().map_or(0, |c| c.texture_bytes());
    eprintln!(
        "saved as it opened: a second canvas {} ({:.1} MB being made, {:.1} MB beside it); the canvas made: {:.1} MB",
        midway.other_canvas,
        midway.making_bytes as f64 / MB,
        midway.other_bytes as f64 / MB,
        one as f64 / MB
    );
    assert!(!midway.other_canvas, "a second canvas made beside the one being made");
    assert!(midway.making_bytes + midway.other_bytes <= one, "more on the GPU midway than the canvas made holds");
    assert!(holds(&s, &layers), "the canvas made holds every layer as painted");
    assert!(s.shared.lock().pending_pixels.is_empty());
    assert_eq!(layer_files(&dir), files, "the layers' files left as they were");
    // saved again now that it shows: nothing changed, nothing written
    s.save(dir.to_string_lossy().into_owned()).unwrap();
    assert_eq!(layer_files(&dir), files);
    drop(s);

    // left as it opens: saved, its canvas let go, and none kept once the making ends
    let (s, midway) = saved_as_it_opens(&dir, &gpu, true);
    assert!(!midway.other_canvas, "left: a second canvas made beside the one being made");
    assert!(s.shared.lock().canvas.is_none(), "a canvas kept for an artwork left");
    assert!(!s.shared.lock().canvas_making);
    drop(s);
    assert_eq!(layer_files(&dir), files, "left as it opened: the layers' files as they were");
    let again = opened(&dir, &gpu);
    again.shared.make_canvas();
    assert!(holds(&again, &layers), "opened again, every layer as painted");
    drop(again);
    let _ = std::fs::remove_dir_all(&dir);
}

/// #551: an artwork opened with little memory free keeps the canvas within what is free (past
/// what is left to the system): the layers that don't fit are kept compressed, every one still
/// as painted. With the memory free unknown (a computer), every layer the budget holds goes up as
/// before.
#[test]
fn an_artwork_opened_short_of_memory_keeps_its_canvas_within_what_is_free() {
    let Ok(gpu) = Gpu::headless() else { return };
    let (w, h, n) = (256, 256, 12);
    let per = u64::from(w) * u64::from(h) * 4;
    let (dir, layers) = saved_artwork("opening-short", w, h, n);
    // the device's budget holds every layer many times over
    TEST_RESIDENT_BUDGET.with(|b| b.set(Some(100 * per)));
    let open = |free: Option<u64>| {
        crate::device::MEMORY_FREE.with(|f| f.set(free));
        let s = opened(&dir, &gpu);
        s.shared.make_canvas();
        crate::device::MEMORY_FREE.with(|f| f.set(None));
        let st = s.shared.lock();
        let c = st.canvas.as_ref().unwrap();
        let (on_gpu, parked, bytes) = (c.layer_texture_count(), c.parked_layers(), c.texture_bytes());
        drop(st);
        (s, on_gpu, parked, bytes)
    };
    let (s, on_gpu, parked, all) = open(None);
    eprintln!("memory free unknown: {on_gpu} layers on the GPU, {parked} kept compressed, {:.1} MB", all as f64 / MB);
    assert_eq!((on_gpu, parked), (n, 0));
    drop(s);
    // room for the canvas's own textures and three layers past what is left to the system
    let spare = (CANVAS_LAYERS + 3) * per;
    let (s, on_gpu, parked, bytes) = open(Some(crate::device::LEFT_FREE + spare));
    eprintln!(
        "{:.1} MB to spare: {on_gpu} layers on the GPU, {parked} kept compressed, {:.1} MB (was {:.1} MB)",
        spare as f64 / MB,
        bytes as f64 / MB,
        all as f64 / MB
    );
    assert_eq!((on_gpu, parked), (3, n - 3));
    // the canvas's own textures, besides its layers', as counted for it
    let others = all - n as u64 * per;
    eprintln!("its own textures {:.1} MB, counted as {:.1} MB", others as f64 / MB, (CANVAS_LAYERS * per) as f64 / MB);
    assert!(bytes <= others + 3 * per, "{bytes} bytes on the GPU, more than three layers and the canvas's own");
    assert!(holds(&s, &layers), "every layer as painted, those kept compressed too");
    drop(s);
    TEST_RESIDENT_BUDGET.with(|b| b.set(None));
    let _ = std::fs::remove_dir_all(&dir);
}

/// #551's tablet: 20 layers of 4000 px square, the budget of a device of 5.9 GB under the ceiling
/// it had then (75%): 10 layers went up with the memory free unknown to the opening (804 MB on the
/// GPU); with 1.2 GB free (as the system said), those that fit in what is free past what is left
/// to the system, the canvas's own textures counted.
#[test]
fn the_reporter_s_artwork_opens_with_the_layers_the_memory_free_holds() {
    let (w, h, n) = (4000u32, 4000u32, 20usize);
    let per = u64::from(w) * u64::from(h) * 4;
    let fit = |budget: u64| n.min(procraft_gpu::most_resident(budget, w, h));
    TEST_RESIDENT_BUDGET.with(|b| b.set(Some(5_900_000_000 / 4 / 4 * 3)));
    let before = fit(crate::layers::opening_budget(w, h, n));
    let mut lines = Vec::new();
    for free_mb in [1195u64, 1500, 2000, 4000] {
        crate::device::MEMORY_FREE.with(|f| f.set(Some(free_mb << 20)));
        let after = fit(crate::layers::opening_budget(w, h, n));
        crate::device::MEMORY_FREE.with(|f| f.set(None));
        // the canvas as a whole: its layers on the GPU and its own textures
        let whole = (after as u64 + CANVAS_LAYERS) * per;
        lines.push(format!("{free_mb} MB free: {after} layers on the GPU, at most {:.0} MB in all", whole as f64 / MB));
        let spare = (free_mb << 20).saturating_sub(crate::device::LEFT_FREE);
        assert!(after == 1 || whole <= spare, "{free_mb} MB free: {after} layers up, {whole} bytes past {spare}");
        assert!(after <= before);
    }
    TEST_RESIDENT_BUDGET.with(|b| b.set(None));
    eprintln!("the memory free unknown: {before} layers on the GPU\n{}", lines.join("\n"));
    assert_eq!(before, 10, "the reporter's log: 10 of 20 kept compressed");
}
