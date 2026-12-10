//! The QR codes in a picture, read by rows from the top, each once. Codes dark on light and light
//! on dark are read alike; a picture made small to share it is read at twice its size too, a large
//! or noisy one at half its size too.

/// The most pixels a picture is read at: a larger one is read at half size (as often as it takes).
const MOST_PIXELS: usize = 4 << 20;
/// A picture of up to this many pixels is read at twice its size as well.
const MOST_DOUBLED: usize = 5 << 18;
/// A picture whose shorter side is at least this is read at half its size as well.
const LEAST_HALVED: usize = 600;
/// The most times a look reads a picture again, the codes it has read covered over.
const MOST_LOOKS: usize = 16;

/// A code found: its middle and height (picture pixels), and its bytes.
struct Found {
    x: f32,
    y: f32,
    side: f32,
    bytes: Vec<u8>,
}

/// The bytes of each QR code in a picture of `width` × `height` grey pixels (0 black, 255 white,
/// rows from the top), by rows from the top, each from the left, a code shown twice once.
pub fn codes(width: usize, height: usize, grey: &[u8]) -> Vec<Vec<u8>> {
    if width == 0 || height == 0 || width.checked_mul(height).is_none_or(|n| grey.len() < n) {
        return Vec::new();
    }
    let (mut w, mut h, mut pixels) = (width, height, grey[..width * height].to_vec());
    let mut unit = 1.0;
    while w.saturating_mul(h) > MOST_PIXELS {
        (w, h, pixels) = halved(w, h, &pixels);
        unit *= 2.0;
    }
    let mut found: Vec<Found> = Vec::new();
    for light_on_dark in [false, true] {
        let seen: Vec<u8> = if light_on_dark { pixels.iter().map(|v| 255 - v).collect() } else { pixels.clone() };
        join(&mut found, look(w, h, seen.clone()), unit);
        if w * h <= MOST_DOUBLED {
            let (dw, dh, doubled) = doubled(w, h, &seen);
            join(&mut found, look(dw, dh, doubled), unit / 2.0);
        }
        if w.min(h) >= LEAST_HALVED {
            let (hw, hh, halved) = halved(w, h, &seen);
            join(&mut found, look(hw, hh, halved), unit * 2.0);
        }
    }
    // in rows: a code is in the row of the one above it while its middle is lower by less than half
    // the larger of the two
    found.sort_by(|a, b| a.y.total_cmp(&b.y));
    let mut rows: Vec<Vec<Found>> = Vec::new();
    for code in found {
        match rows.last_mut() {
            Some(row) if row.first().is_some_and(|f| code.y - f.y < f.side.max(code.side) / 2.0) => row.push(code),
            _ => rows.push(vec![code]),
        }
    }
    rows.into_iter()
        .flat_map(|mut row| {
            row.sort_by(|a, b| a.x.total_cmp(&b.x));
            row.into_iter().map(|f| f.bytes)
        })
        .collect()
}

fn join(found: &mut Vec<Found>, read: Vec<Found>, unit: f32) {
    for c in read {
        if !found.iter().any(|f| f.bytes == c.bytes) {
            found.push(Found { x: c.x * unit, y: c.y * unit, side: c.side * unit, bytes: c.bytes });
        }
    }
}

/// Every code one look at a picture reads, read again with the codes read covered over (the reader
/// groups the corner marks of codes close together wrongly at times) until a reading adds none.
fn look(w: usize, h: usize, mut grey: Vec<u8>) -> Vec<Found> {
    let mut found = Vec::new();
    for _ in 0..MOST_LOOKS {
        let mut prepared =
            rqrr::PreparedImage::prepare_from_greyscale(w, h, |x, y| grey.get(y * w + x).copied().unwrap_or(255));
        let mut read: Vec<(Found, [usize; 4])> = Vec::new();
        for grid in prepared.detect_grids() {
            let mut bytes = Vec::new();
            if grid.decode_to(&mut bytes).is_err() {
                continue;
            }
            let xs = grid.bounds.map(|p| p.x.max(0) as f32);
            let ys = grid.bounds.map(|p| p.y.max(0) as f32);
            let (left, right) = (xs.iter().copied().fold(f32::MAX, f32::min), xs.iter().copied().fold(0.0, f32::max));
            let (top, bottom) = (ys.iter().copied().fold(f32::MAX, f32::min), ys.iter().copied().fold(0.0, f32::max));
            let pad = (right - left).max(bottom - top) / 16.0;
            let cover = [left - pad, top - pad, right + pad, bottom + pad].map(|v| v.max(0.0) as usize);
            let middle = (xs.iter().sum::<f32>() / 4.0, ys.iter().sum::<f32>() / 4.0);
            read.push((Found { x: middle.0, y: middle.1, side: bottom - top, bytes }, cover));
        }
        if read.is_empty() {
            break;
        }
        for (code, [left, top, right, bottom]) in read {
            for y in top..=bottom.min(h - 1) {
                if let Some(row) = grey.get_mut(y * w + left.min(w)..y * w + right.min(w - 1) + 1) {
                    row.fill(255);
                }
            }
            found.push(code);
        }
    }
    found
}

/// A picture at twice its size, each pixel between the four nearest of its own.
fn doubled(w: usize, h: usize, grey: &[u8]) -> (usize, usize, Vec<u8>) {
    let at = |x: usize, y: usize| u32::from(grey.get(y.min(h - 1) * w + x.min(w - 1)).copied().unwrap_or(255));
    let mut out = Vec::with_capacity(4 * w * h);
    for y in 0..2 * h {
        let (y0, y1) = if y % 2 == 0 { (y / 2, (y / 2).saturating_sub(1)) } else { (y / 2, y / 2 + 1) };
        for x in 0..2 * w {
            let (x0, x1) = if x % 2 == 0 { (x / 2, (x / 2).saturating_sub(1)) } else { (x / 2, x / 2 + 1) };
            let sum = 9 * at(x0, y0) + 3 * at(x1, y0) + 3 * at(x0, y1) + at(x1, y1);
            out.push(((sum + 8) / 16) as u8);
        }
    }
    (2 * w, 2 * h, out)
}

/// A picture at half its size, each pixel the mean of the four it covers.
fn halved(w: usize, h: usize, grey: &[u8]) -> (usize, usize, Vec<u8>) {
    let (hw, hh) = ((w / 2).max(1), (h / 2).max(1));
    let at = |x: usize, y: usize| u32::from(grey.get(y.min(h - 1) * w + x.min(w - 1)).copied().unwrap_or(255));
    let mut out = Vec::with_capacity(hw * hh);
    for y in 0..hh {
        for x in 0..hw {
            let sum = at(2 * x, 2 * y) + at(2 * x + 1, 2 * y) + at(2 * x, 2 * y + 1) + at(2 * x + 1, 2 * y + 1);
            out.push(((sum + 2) / 4) as u8);
        }
    }
    (hw, hh, out)
}
