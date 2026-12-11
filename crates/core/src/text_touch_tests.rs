//! A stroke or tap on a text layer, which takes no paint, decides what it does as it lifts: lifted
//! on the current layer's text it edits that; else on the text of the top text layer shown, which
//! is made current and edited; else the app asks to rasterize. It used to ask as the touch went
//! down, wherever it landed (a tap on the text to edit it asked to rasterize it).

use std::sync::Arc;

use procraft_engine::geom::Vec2;
use procraft_engine::view::View;

use crate::{CanvasSession, Fill, GestureAction, PenSample, PointerKind, TextInfo, TouchCommand, TouchSettings};

fn at(x: f32, y: f32, ms: f64) -> Vec<PenSample> {
    vec![PenSample { x, y, pressure: 1.0, tilt: 0.0, orientation: 0.0, time_ms: ms, roll: 0.0 }]
}

/// Text in Inter, 40 pixels tall, its box's top left at (`x`, `y`).
fn text(words: &str, x: f32, y: f32) -> TextInfo {
    TextInfo {
        text: words.to_owned(),
        font: "inter".to_owned(),
        style: "Regular".to_owned(),
        size: 40.0,
        kerning: 0.0,
        tracking: 0.0,
        leading: 0.0,
        baseline: 0.0,
        opacity: 1.0,
        align: crate::TextAlignment::Left,
        underline: false,
        outline: false,
        vertical: false,
        all_caps: false,
        r: 0.0,
        g: 0.0,
        b: 0.0,
        x,
        y,
        width: 0.0,
        runs: Vec::new(),
    }
}

/// A new text layer, current, its edit finished.
fn add_text(s: &CanvasSession, words: &str, x: f32, y: f32) -> u64 {
    let id = s.text_begin(None, text(words, x, y)).expect("a text layer");
    s.text_end(true);
    assert!(s.layers().iter().any(|l| l.id == id && l.current && l.text));
    id
}

/// The middle of layer `id`'s text's box, canvas pixels.
fn middle(s: &CanvasSession, id: u64) -> (f32, f32) {
    let b = crate::text_box(s.layer_text(id).expect("text"));
    (b[0] + b[2] / 2.0, b[1] + b[3] / 2.0)
}

/// The text commands among `out`: those asking to rasterize, and those saying what was touched.
fn texts(out: &[TouchCommand]) -> Vec<TouchCommand> {
    out.iter().filter(|c| matches!(c, TouchCommand::TextLayer | TouchCommand::TextTouched { .. })).cloned().collect()
}

/// A pen tap at window point `p`: what its landing asked, and what its lift did.
fn pen_tap(s: &CanvasSession, p: (f32, f32), ms: f64) -> (Vec<TouchCommand>, Vec<TouchCommand>) {
    let down = s.touch_down(1, PointerKind::Stylus, at(p.0, p.1, ms));
    let up = s.touch_up(1, at(p.0, p.1, ms + 40.0));
    (texts(&down), texts(&up))
}

fn session() -> Arc<CanvasSession> {
    CanvasSession::new(400, 400)
}

/// The must-fail: a tap on the current layer's text edits it, nothing asked as it lands or lifts
/// (it asked to rasterize as it landed).
#[test]
fn a_tap_on_the_current_text_edits_it_and_asks_nothing() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let (down, up) = pen_tap(&s, middle(&s, hello), 0.0);
    assert_eq!(down, [], "nothing is asked as the pen lands on text");
    assert_eq!(up, [TouchCommand::TextTouched { edit: Some(hello) }]);
    // a finger painting does the same
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let p = middle(&s, hello);
    assert_eq!(texts(&s.touch_down(2, PointerKind::Finger, at(p.0, p.1, 0.0))), []);
    assert_eq!(texts(&s.touch_up(2, at(p.0, p.1, 40.0))), [TouchCommand::TextTouched { edit: Some(hello) }]);
}

/// Off the current text, on another text layer's text: that layer is the one edited (the app
/// makes it current), the top one where several hold the point, the current one first.
#[test]
fn a_tap_on_another_text_layer_s_text_edits_that_the_top_first() {
    let s = session();
    let world = add_text(&s, "World", 40.0, 200.0);
    let over = add_text(&s, "World", 40.0, 200.0);
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    // the current layer's text is elsewhere: the top of the two others holding the point
    let p = middle(&s, world);
    assert_eq!(pen_tap(&s, p, 0.0), (vec![], vec![TouchCommand::TextTouched { edit: Some(over) }]));
    // the current one holding it goes first, though another is above it
    assert!(s.select_layer(world));
    assert_eq!(pen_tap(&s, p, 1000.0), (vec![], vec![TouchCommand::TextTouched { edit: Some(world) }]));
    // and from there a tap on the first text edits that
    assert_eq!(pen_tap(&s, middle(&s, hello), 2000.0).1, [TouchCommand::TextTouched { edit: Some(hello) }]);
}

/// Off all text: it asks to rasterize, and only as it lifts.
#[test]
fn a_tap_off_the_text_asks_to_rasterize_as_it_lifts() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let (x, _) = middle(&s, hello);
    let (down, up) = pen_tap(&s, (x, 300.0), 0.0);
    assert_eq!(down, [], "nothing is asked as the pen lands");
    assert_eq!(up, [TouchCommand::TextTouched { edit: None }]);
}

/// A text layer that doesn't show (hidden itself, or by its group) is passed over; the current
/// layer's text is edited even hidden (where the current layer takes nothing, the app says why
/// instead of asking to rasterize).
#[test]
fn a_hidden_text_layer_is_passed_over() {
    let s = session();
    let world = add_text(&s, "World", 40.0, 200.0);
    let above = add_text(&s, "World", 40.0, 200.0);
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let p = middle(&s, world);
    assert!(s.set_layer_visible(above, false));
    assert_eq!(pen_tap(&s, p, 0.0).1, [TouchCommand::TextTouched { edit: Some(world) }]);
    assert!(s.set_layer_visible(world, false));
    assert_eq!(pen_tap(&s, p, 1000.0).1, [TouchCommand::TextTouched { edit: None }]);
    // the current one, hidden
    assert!(s.set_layer_visible(hello, false));
    assert_eq!(pen_tap(&s, middle(&s, hello), 2000.0).1, [TouchCommand::TextTouched { edit: Some(hello) }]);
    assert_eq!(pen_tap(&s, (300.0, 350.0), 3000.0).1, [TouchCommand::TextTouched { edit: None }]);
    assert_eq!(s.why_unpainted(), Some(crate::Blocked::Hidden));
}

/// A stroke goes by where it lifts, not where it landed.
#[test]
fn a_stroke_goes_by_where_it_lifts() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let inside = middle(&s, hello);
    let outside = (inside.0, 300.0);
    for (from, to, edit) in [(outside, inside, Some(hello)), (inside, outside, None)] {
        assert_eq!(texts(&s.touch_down(1, PointerKind::Stylus, at(from.0, from.1, 0.0))), []);
        for k in 1..10 {
            let f = k as f32 / 10.0;
            let moved =
                s.touch_move(1, at(from.0 + (to.0 - from.0) * f, from.1 + (to.1 - from.1) * f, f64::from(k) * 8.0));
            assert_eq!(texts(&moved), []);
        }
        assert_eq!(texts(&s.touch_up(1, at(to.0, to.1, 90.0))), [TouchCommand::TextTouched { edit }]);
    }
}

/// The window's pixels are the canvas's through the view: a tap is read where it lands on the
/// canvas.
#[test]
fn a_tap_is_read_through_the_view() {
    let s = session();
    let hello = add_text(&s, "Hello", 150.0, 150.0);
    let view = View::fit((400, 400), (1600, 1600));
    s.shared.lock().view = Some(view);
    let (x, y) = middle(&s, hello);
    let on = view.to_screen().apply(Vec2::new(x, y));
    assert_eq!(pen_tap(&s, (on.x, on.y), 0.0).1, [TouchCommand::TextTouched { edit: Some(hello) }]);
    // the text's own canvas point, as a window point, is far off it on this canvas
    assert_eq!(pen_tap(&s, (x, y), 1000.0).1, [TouchCommand::TextTouched { edit: None }]);
}

/// A touch that becomes something else (a pinch, a touch taken back) does nothing to the text.
#[test]
fn a_pinch_or_a_touch_taken_back_asks_nothing() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let p = middle(&s, hello);
    // taken back by the platform
    let mut out = s.touch_down(1, PointerKind::Stylus, at(p.0, p.1, 0.0));
    out.extend(s.touch_cancel());
    assert_eq!(texts(&out), [], "{out:?}");
    // the next touch is its own
    assert_eq!(pen_tap(&s, p, 1000.0).1, [TouchCommand::TextTouched { edit: Some(hello) }]);
    // a finger's touch that a second makes a pinch
    let mut out = s.touch_down(1, PointerKind::Finger, at(p.0, p.1, 2000.0));
    out.extend(s.touch_down(2, PointerKind::Finger, at(p.0 + 150.0, p.1 + 150.0, 2020.0)));
    for k in 1..10 {
        let d = k as f32 * 8.0;
        out.extend(s.touch_move(1, at(p.0 - d, p.1 - d, 2020.0 + f64::from(k) * 8.0)));
        out.extend(s.touch_move(2, at(p.0 + 150.0 + d, p.1 + 150.0 + d, 2020.0 + f64::from(k) * 8.0)));
    }
    out.extend(s.touch_up(2, at(p.0 + 222.0, p.1 + 222.0, 2200.0)));
    out.extend(s.touch_up(1, at(p.0 - 72.0, p.1 - 72.0, 2210.0)));
    assert_eq!(texts(&out), [], "{out:?}");
}

/// A touch made with the modify button held to erase goes by the same rule as it lifts.
#[test]
fn a_touch_with_the_modify_button_held_goes_by_the_same_rule() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    s.set_touch_settings(TouchSettings { modify_pen: Some(GestureAction::Erase), ..TouchSettings::default() });
    s.set_modify_held(true);
    assert_eq!(pen_tap(&s, middle(&s, hello), 0.0), (vec![], vec![TouchCommand::TextTouched { edit: Some(hello) }]));
    assert_eq!(pen_tap(&s, (300.0, 350.0), 1000.0), (vec![], vec![TouchCommand::TextTouched { edit: None }]));
    s.set_modify_held(false);
}

/// Continue filling's touch on a text layer still asks to rasterize at once, its text or not.
#[test]
fn continue_filling_on_text_still_asks_as_it_lands() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    s.set_touch_filling(Some(Fill { r: 1.0, g: 0.0, b: 0.0, threshold: 0.5 }));
    assert_eq!(pen_tap(&s, middle(&s, hello), 0.0), (vec![TouchCommand::TextLayer], vec![]));
    s.set_touch_filling(None);
}

/// An ordinary layer's touches say nothing of text, though text layers lie under them.
#[test]
fn a_paint_layer_s_touch_says_nothing_of_text() {
    let s = session();
    let hello = add_text(&s, "Hello", 40.0, 40.0);
    let paint = s.add_layer();
    assert!(s.select_layer(paint));
    assert_eq!(pen_tap(&s, middle(&s, hello), 0.0), (vec![], vec![]));
}
