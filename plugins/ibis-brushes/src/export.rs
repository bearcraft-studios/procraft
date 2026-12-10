//! A brush packed into a QR code picture again, as the codes it reads are made: `IPBZ`, the version
//! that wrote its chunk, the chunk packed with raw DEFLATE, all in one byte-mode segment of a code
//! of error correction M, the smallest that holds it. The picture is the code black on white with
//! a quiet zone of four modules round it, about 640 pixels a side, as a grey PNG.

use crate::format::{Ibis, MAGIC};

/// The side the picture is made near, pixels; and the least pixels a module takes.
const PICTURE_SIDE: usize = 640;
const LEAST_MODULE: usize = 4;
/// The quiet zone round a code, modules.
const QUIET: usize = 4;

/// A brush's code bytes.
pub fn code(ibis: &Ibis) -> Vec<u8> {
    let packed = miniz_oxide::deflate::compress_to_vec(&ibis.data, 10);
    [&MAGIC[..], &ibis.version.to_be_bytes(), &packed].concat()
}

/// The modules of a QR code of `bytes` (a side, and dark or not by rows): one byte-mode segment,
/// error correction M, the smallest version that holds it; none if none does.
pub fn modules(bytes: &[u8]) -> Option<(usize, Vec<bool>)> {
    use qrcode::bits::Bits;
    use qrcode::{Color, EcLevel, QrCode, Version};
    (1..=40).find_map(|v| {
        let mut bits = Bits::new(Version::Normal(v));
        bits.push_byte_data(bytes).ok()?;
        bits.push_terminator(EcLevel::M).ok()?;
        let q = QrCode::with_bits(bits, EcLevel::M).ok()?;
        Some((q.width(), q.to_colors().into_iter().map(|c| c == Color::Dark).collect()))
    })
}

/// A brush as a QR code picture (PNG); none if its code is too long for one.
pub fn picture(ibis: &Ibis) -> Option<Vec<u8>> {
    let (side, dark) = modules(&code(ibis))?;
    let across = side + 2 * QUIET;
    let module = (PICTURE_SIDE / across).max(LEAST_MODULE);
    let px_side = across * module;
    let mut grey = vec![255_u8; px_side * px_side];
    for (k, _) in dark.iter().enumerate().filter(|(_, d)| **d) {
        let (x, y) = ((QUIET + k % side) * module, (QUIET + k / side) * module);
        for row in y..y + module {
            grey[row * px_side + x..row * px_side + x + module].fill(0);
        }
    }
    Some(grey_png(px_side as u32, px_side as u32, &grey))
}

/// A PNG of grey pixels (8 bits, rows from the top).
pub fn grey_png(width: u32, height: u32, grey: &[u8]) -> Vec<u8> {
    let w = width as usize;
    let mut rows = Vec::with_capacity((w + 1) * height as usize);
    for row in grey.chunks(w.max(1)).take(height as usize) {
        rows.push(0);
        rows.extend_from_slice(row);
    }
    let mut out = b"\x89PNG\r\n\x1a\n".to_vec();
    let mut head = Vec::with_capacity(13);
    head.extend_from_slice(&width.to_be_bytes());
    head.extend_from_slice(&height.to_be_bytes());
    // 8 bits, grey, deflate, no filter method but the first, not interlaced
    head.extend_from_slice(&[8, 0, 0, 0, 0]);
    png_chunk(&mut out, b"IHDR", &head);
    png_chunk(&mut out, b"IDAT", &miniz_oxide::deflate::compress_to_vec_zlib(&rows, 9));
    png_chunk(&mut out, b"IEND", &[]);
    out
}

fn png_chunk(out: &mut Vec<u8>, kind: &[u8; 4], data: &[u8]) {
    out.extend_from_slice(&(data.len() as u32).to_be_bytes());
    let start = out.len();
    out.extend_from_slice(kind);
    out.extend_from_slice(data);
    let crc = crc32(&out[start..]);
    out.extend_from_slice(&crc.to_be_bytes());
}

/// The CRC-32 a PNG chunk ends with (the reflected 0xEDB88320 polynomial).
fn crc32(bytes: &[u8]) -> u32 {
    let mut c = u32::MAX;
    for &b in bytes {
        c ^= u32::from(b);
        for _ in 0..8 {
            c = if c & 1 != 0 { (c >> 1) ^ 0xedb8_8320 } else { c >> 1 };
        }
    }
    !c
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::brush::{UNNAMED, load};
    use crate::format::At;
    use crate::format::tests::{FRESH_A, FRESH_B, chunk};
    use crate::rec::fields;

    #[test]
    fn the_crc_is_a_pngs() {
        // the CRC of "IEND" with no data, as every PNG ends
        assert_eq!(crc32(b"IEND"), 0xae42_6082);
        assert_eq!(crc32(b"123456789"), 0xcbf4_3926);
    }

    /// Exported, a brush comes back in through the picture just as it was: every setting, its
    /// switches, kind, blend, colour, name and curves, the same bytes.
    #[test]
    fn a_brush_exported_as_a_picture_comes_back_the_same() {
        let mut cases = Vec::new();
        for (kind, name) in [(0, "Pen A"), (1, ""), (2, "Slz\u{1f33f}")] {
            let mut ibis = Ibis::read(140100, chunk(kind, name, &[(At::Fixed(0x54), 0.5)], FRESH_A, FRESH_B)).unwrap();
            for (k, s) in crate::format::SETTINGS.iter().enumerate() {
                ibis.set(s.key, s.least + (s.most - s.least) * ((k * 7 % 11) as f32 / 10.0));
            }
            ibis.set_blend(14);
            ibis.set_switch(true, crate::format::switch::OPACITY_CURVE, true);
            cases.push(ibis);
        }
        for ibis in cases {
            let png = picture(&ibis).unwrap();
            assert!(png.starts_with(b"\x89PNG\r\n\x1a\n"));
            let (w, h, _) = crate::brush::decode(&png).unwrap();
            println!(
                "{:?} \"{}\": code {} bytes, picture {w} x {h}, {} bytes",
                ibis.kind(),
                ibis.name,
                code(&ibis).len(),
                png.len()
            );
            assert!(w == h && (560..=720).contains(&w), "about 640 a side: {w}");
            let made = crate::brush::import("exported.png", &png);
            let back: Vec<_> = fields(&made)
                .map(|(_, v)| {
                    let f: Vec<(u16, &[u8])> = fields(v).collect();
                    (String::from_utf8(f[0].1.to_vec()).unwrap(), load(f[1].1).unwrap())
                })
                .collect();
            assert_eq!(back.len(), 1);
            let want = if ibis.name.is_empty() { UNNAMED } else { ibis.name.as_str() };
            assert_eq!(back[0].0, want);
            assert_eq!(back[0].1.ibis, ibis, "the same bytes, version and all");
            for s in crate::format::SETTINGS {
                assert_eq!(back[0].1.ibis.get(s.key).to_bits(), ibis.get(s.key).to_bits(), "{}", s.key);
            }
        }
    }

    /// A brush's code drawn into a grey picture `w` wide at (x, y), `module` pixels a module, its
    /// dark modules `ink` (and its quiet zone `paper`).
    fn draw(grey: &mut [u8], w: usize, code: &[u8], at: (usize, usize), module: usize, ink: u8, paper: u8) {
        let (side, dark) = modules(code).unwrap();
        for y in 0..(side + 8) * module {
            for x in 0..(side + 8) * module {
                let (mx, my) = ((x / module) as isize - 4, (y / module) as isize - 4);
                let on = (0..side as isize).contains(&mx)
                    && (0..side as isize).contains(&my)
                    && dark[my as usize * side + mx as usize];
                grey[(at.1 + y) * w + at.0 + x] = if on { ink } else { paper };
            }
        }
    }

    /// A grey picture turned by `degrees` about its middle (nearest pixel; `ground` where it shows
    /// none).
    fn turned(grey: &[u8], w: usize, h: usize, degrees: f32, ground: u8) -> Vec<u8> {
        let (s, c) = degrees.to_radians().sin_cos();
        let (cx, cy) = (w as f32 / 2.0, h as f32 / 2.0);
        (0..w * h)
            .map(|i| {
                let (x, y) = ((i % w) as f32 + 0.5 - cx, (i / w) as f32 + 0.5 - cy);
                let (u, v) = (c * x + s * y + cx, -s * x + c * y + cy);
                if u < 0.0 || v < 0.0 || u >= w as f32 || v >= h as f32 {
                    ground
                } else {
                    grey[v as usize * w + u as usize]
                }
            })
            .collect()
    }

    /// Codes as people share them: in a screenshot with the app around them, several in one
    /// picture (a set, read in rows from the top), turned, small or large, light on dark; each
    /// readable one comes in, and a code half covered brings none.
    #[test]
    fn codes_come_in_from_pictures_as_people_share_them() {
        let codes: Vec<Vec<u8>> = [(0, "Pen"), (1, "Water"), (2, "Double"), (0, "")]
            .iter()
            .map(|&(k, n)| code(&Ibis::read(140100, chunk(k, n, &[], FRESH_A, FRESH_B)).unwrap()))
            .collect();
        let read = |w: usize, h: usize, grey: &[u8]| crate::qr::codes(w, h, grey);
        // a screenshot: bars, buttons and words around a code
        let (w, h) = (1200, 1900);
        let mut shot = vec![236_u8; w * h];
        for (y0, y1, v) in [(0, 120, 40_u8), (1780, 1900, 40), (300, 340, 120), (1500, 1560, 90)] {
            shot[y0 * w..y1 * w].fill(v);
        }
        for k in 0..60 {
            let (x, y) = (60 + (k * 97) % 1000, 1600 + (k * 13) % 120);
            for r in 0..14 {
                shot[(y + r) * w + x..(y + r) * w + x + 9].fill(30);
            }
        }
        draw(&mut shot, w, &codes[0], (250, 500), 9, 0, 255);
        assert_eq!(read(w, h, &shot), vec![codes[0].clone()], "a screenshot");
        // a set: four codes in two rows, read in rows from the top, each once
        let (w, h) = (1400, 1400);
        let mut set = vec![255_u8; w * h];
        for (k, c) in codes.iter().enumerate() {
            draw(&mut set, w, c, (40 + (k % 2) * 680, 40 + (k / 2) * 680), 7, 0, 255);
        }
        assert_eq!(read(w, h, &set), codes, "a set of four");
        // light on dark, turned, small and large
        let (w, h) = (900, 900);
        let mut dark = vec![20_u8; w * h];
        draw(&mut dark, w, &codes[1], (150, 150), 7, 235, 20);
        assert_eq!(read(w, h, &dark), vec![codes[1].clone()], "light on dark");
        for degrees in [90.0, 180.0, 12.0, -30.0] {
            let mut plain = vec![255_u8; w * h];
            draw(&mut plain, w, &codes[2], (200, 200), 6, 0, 255);
            assert_eq!(read(w, h, &turned(&plain, w, h, degrees, 255)), vec![codes[2].clone()], "turned {degrees}");
        }
        for module in [2, 3, 16] {
            let (side, _) = modules(&codes[3]).unwrap();
            let n = (side + 8) * module + 20;
            let mut g = vec![255_u8; n * n];
            draw(&mut g, n, &codes[3], (10, 10), module, 0, 255);
            assert_eq!(read(n, n, &g), vec![codes[3].clone()], "{module} px a module");
        }
        // half covered: none (the app is told no brushes came of it)
        let mut covered = vec![255_u8; w * h];
        draw(&mut covered, w, &codes[0], (200, 200), 6, 0, 255);
        for row in 200..800 {
            covered[row * w + 200..row * w + 480].fill(128);
        }
        assert!(read(w, h, &covered).is_empty());
    }

    #[test]
    fn a_code_is_one_byte_segment_of_correction_m() {
        let ibis = Ibis::read(140100, chunk(0, "Pen", &[], FRESH_A, FRESH_B)).unwrap();
        let bytes = code(&ibis);
        assert!(bytes.starts_with(b"IPBZ") && bytes[4..8] == 140100_u32.to_be_bytes());
        let (side, dark) = modules(&bytes).unwrap();
        assert_eq!(dark.len(), side * side);
        // read back by the reader the imports use, its bytes whole
        let px: Vec<u8> = dark.iter().map(|&d| if d { 0 } else { 255 }).collect();
        let scaled = |m: usize| {
            let s = (side + 8) * m;
            let mut g = vec![255_u8; s * s];
            for y in 0..side * m {
                for x in 0..side * m {
                    g[(4 * m + y) * s + 4 * m + x] = px[(y / m) * side + x / m];
                }
            }
            (s, g)
        };
        let (s, g) = scaled(3);
        assert_eq!(crate::qr::codes(s, s, &g), vec![bytes]);
        // a code too long for any version is none
        assert!(modules(&[0x55; 3000]).is_none());
    }
}
