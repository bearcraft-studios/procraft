//! A screen-space straightedge. Only the selected ink edge enters the brush engine.

use std::time::{Duration, Instant};

use egui::{Color32, Pos2, Rect, Stroke, Ui, Vec2, pos2, vec2};
use procraft_core::{CanvasSession, tr, trf};
use winit::event::{ElementState, MouseButton, TouchPhase, WindowEvent};

const BLUE: Color32 = Color32::from_rgb(26, 145, 255);
const MOUSE: u64 = u64::MAX;

#[derive(Default)]
pub(crate) struct Ruler {
    pub active: bool,
    visible: bool,
    centre: Pos2,
    mid: Pos2,
    half: f32,
    scale: f32,
    raw: f32,
    angle: f32,
    side: f32,
    cursor: Option<Pos2>,
    contacts: Vec<(u64, Pos2)>,
    drawing: Option<u64>,
    tap: Option<(Instant, Pos2)>,
    last: Option<(Instant, Pos2)>,
    pivot: Option<Pos2>,
    hint: Option<Instant>,
    label: Option<Instant>,
}

pub(crate) fn icon(ui: &Ui, c: Pos2, active: bool) {
    let p = ui.painter();
    let d = vec2(1.0, -1.0).normalized();
    let n = vec2(-d.y, d.x);
    let at = |x: f32, y: f32| c + d * x + n * y;
    let ink = if active { BLUE } else { Color32::from_gray(178) };
    if active {
        p.rect_filled(Rect::from_center_size(c, Vec2::splat(32.0)), 6.0, BLUE.gamma_multiply(0.16));
    }
    p.add(egui::Shape::convex_polygon(
        vec![at(-13.0, -5.0), at(13.0, -5.0), at(13.0, 5.0), at(-13.0, 5.0)],
        ink,
        Stroke::new(1.0, Color32::from_black_alpha(90)),
    ));
    for i in -2..=2 {
        let x = i as f32 * 4.0;
        let end = if i % 2 == 0 { 0.5 } else { -2.0 };
        p.line_segment([at(x, -5.0), at(x, end)], Stroke::new(1.4, Color32::from_gray(48)));
    }
}

impl Ruler {
    pub fn toggle(&mut self, session: &CanvasSession) {
        *self = Self { active: !self.active, cursor: self.cursor, ..Default::default() };
        session.set_ruler(None);
    }

    fn cancel(&mut self) {
        self.contacts.clear();
        self.tap = None;
        self.last = None;
        self.pivot = None;
        self.drawing = None;
        self.raw = self.angle;
    }

    pub fn suspend(&mut self, session: &CanvasSession) {
        if self.visible {
            self.visible = false;
            self.cancel();
            session.set_ruler(None);
        }
    }

    fn normal(&self) -> Vec2 {
        vec2(-self.angle.sin(), self.angle.cos())
    }

    fn distance(&self, p: Pos2) -> f32 {
        (p - self.mid).dot(self.normal())
    }

    fn edge(&self) -> [(f32, f32); 2] {
        let n = self.normal();
        let m = self.mid + n * self.half * self.side;
        let v = vec2(n.y, -n.x) * 200.0;
        [m - v, m + v].map(|p| (p.x * self.scale, p.y * self.scale))
    }

    // Keep the unsnapped angle so that small movements can still leave a magnetic axis.
    fn rotate(&mut self, delta: f32, pivot: Pos2) {
        let offset = self.distance(pivot);
        self.raw += delta;
        let quarter = std::f32::consts::FRAC_PI_2;
        let axis = (self.raw / quarter).round() * quarter;
        let threshold = if (self.angle - axis).abs() < 0.0001 { 4.0 } else { 2.5 };
        self.angle = if (self.raw - axis).to_degrees().abs() <= threshold { axis } else { self.raw };
        self.mid = pivot - self.normal() * offset;
        self.label = Some(Instant::now());
    }

    fn slide(&mut self, i: usize, p: Pos2) {
        let Some((_, at)) = self.contacts.get_mut(i) else { return };
        let old = std::mem::replace(at, p);
        let other = self.pivot.or_else(|| self.contacts.get(i ^ 1).map(|q| q.1));
        if let Some(other) = other {
            self.tap = None;
            let a = old - other;
            let b = p - other;
            if a.length() > 8.0 && b.length() > 8.0 {
                self.rotate((a.x * b.y - a.y * b.x).atan2(a.dot(b)), other);
            }
        } else {
            if self.tap.is_some_and(|(_, q)| q.distance(p) > 6.0) {
                self.tap = None;
            }
            self.mid += p - old;
        }
        self.mid = self.centre - self.normal() * self.distance(self.centre);
    }

    fn release(&mut self, i: usize, p: Pos2, ended: bool) {
        self.contacts.remove(i);
        self.pivot = None;
        if self.contacts.is_empty() {
            self.raw = self.angle;
        }
        if let Some((t, q)) = self.tap.take()
            && ended && t.elapsed().as_millis() < 350 && q.distance(p) < 8.0
        {
            if self.last.is_some_and(|(t, q)| t.elapsed().as_millis() < 400 && q.distance(p) < 24.0) {
                self.mid = self.centre;
                self.raw = 0.0;
                self.angle = 0.0;
                self.last = None;
                self.label = Some(Instant::now());
            } else {
                self.last = Some((Instant::now(), p));
            }
        } else {
            self.last = None;
        }
    }

    /// Capture gestures on the strip. A stroke that starts outside keeps its edge until lift.
    pub fn event(
        &mut self,
        event: &WindowEvent,
        session: &CanvasSession,
        shift: bool,
        allowed: impl FnOnce((f32, f32)) -> bool,
    ) -> bool {
        use TouchPhase::{Cancelled, Ended, Moved, Started};
        let (id, phase, xy) = match event {
            WindowEvent::CursorMoved { position, .. } => {
                let p = pos2(position.x as f32, position.y as f32);
                self.cursor = Some(p);
                (MOUSE, Moved, p)
            }
            WindowEvent::MouseInput { state, button: MouseButton::Left, .. } => {
                let Some(p) = self.cursor else { return false };
                (MOUSE, if *state == ElementState::Pressed { Started } else { Ended }, p)
            }
            WindowEvent::Touch(t) => (t.id, t.phase, pos2(t.location.x as f32, t.location.y as f32)),
            WindowEvent::Focused(false) => {
                self.cancel();
                return false;
            }
            _ => return false,
        };
        if !self.visible {
            return false;
        }
        let p = xy / self.scale;
        if let Some(i) = self.contacts.iter().position(|q| q.0 == id) {
            match phase {
                Moved => self.slide(i, p),
                Ended | Cancelled => self.release(i, p, phase == Ended),
                Started => {}
            }
            session.set_ruler(Some(self.edge()));
            return true;
        }
        if let Some(owner) = self.drawing {
            if owner == id && matches!(phase, Ended | Cancelled) {
                self.drawing = None;
            }
            return false;
        }
        let dist = self.distance(p);
        if phase == Started && allowed((xy.x, xy.y)) {
            if dist.abs() <= self.half || !self.contacts.is_empty() {
                self.hint = None;
                if self.contacts.len() < 2 {
                    let first = self.contacts.is_empty();
                    self.pivot = (first && id == MOUSE && shift).then_some(self.mid);
                    self.tap = (first && self.pivot.is_none()).then(|| (Instant::now(), p));
                    self.contacts.push((id, p));
                }
                return true;
            }
            self.last = None;
            self.drawing = Some(id);
            self.side = dist.signum();
            session.set_ruler(Some(self.edge()));
        } else if phase == Moved && self.contacts.is_empty() && dist.abs() > self.half && self.side != dist.signum() {
            self.side = dist.signum();
            session.set_ruler(Some(self.edge()));
        }
        false
    }

    pub fn show(&mut self, ui: &Ui, session: &CanvasSession) {
        let ctx = ui.ctx();
        let bounds = ctx.content_rect();
        let previous = self.visible.then(|| self.edge());
        self.scale = ctx.pixels_per_point();
        self.half = (bounds.width().min(bounds.height()) * 0.058).clamp(26.0, 62.0);
        if self.visible {
            self.mid += bounds.center() - self.centre;
        } else {
            self.visible = true;
            self.mid = bounds.center();
            self.side = -1.0;
            self.hint = Some(Instant::now());
        }
        self.centre = bounds.center();
        let n = self.normal();
        let limit = (bounds.width() * n.x.abs() + bounds.height() * n.y.abs()) * 0.5;
        if self.contacts.is_empty() && self.distance(self.centre).abs() > limit {
            self.mid = self.centre;
        }
        let edge = self.edge();
        if previous != Some(edge) {
            session.set_ruler(Some(edge));
        }
        let p = ui.painter().with_clip_rect(bounds);
        let v = vec2(n.y, -n.x) * bounds.size().length();
        let m = self.mid;
        let h = n * self.half;
        p.add(egui::Shape::convex_polygon(
            vec![m - v - h, m + v - h, m + v + h, m - v + h],
            Color32::from_rgba_unmultiplied(160, 160, 160, 23),
            Stroke::NONE,
        ));
        for c in [m - h, m + h] {
            p.line_segment([c - v, c + v], Stroke::new(0.85, Color32::from_rgba_unmultiplied(120, 120, 120, 48)));
        }
        let msg = if let Some(t) = self.label && t.elapsed() < Duration::from_millis(950) {
            let angle = (-self.angle.to_degrees()).round().rem_euclid(180.0) as i32;
            ctx.request_repaint_after(Duration::from_millis(960).saturating_sub(t.elapsed()));
            trf("Angle {0}°", &[("0", &angle)])
        } else if let Some(t) = self.hint && t.elapsed().as_secs() < 8 {
            ctx.request_repaint_after(Duration::from_secs(8).saturating_sub(t.elapsed()));
            [
                tr("Drag inside the ruler to move"),
                tr("Pivot with two fingers or Shift-drag to rotate"),
                tr("Double-tap inside the ruler to reset"),
            ].join("\n")
        } else {
            return;
        };
        let galley = p.layout(
            msg,
            egui::FontId::proportional(12.0),
            Color32::from_gray(55),
            (bounds.width() - 32.0).max(1.0),
        );
        let size = galley.size() + vec2(24.0, 12.0);
        let c = bounds.center_bottom() - vec2(0.0, size.y * 0.5 + 42.0);
        let r = Rect::from_center_size(c, size);
        p.rect_filled(r, 4.0, Color32::from_white_alpha(222));
        p.rect_stroke(r, 4.0, Stroke::new(1.0, Color32::from_black_alpha(20)), egui::StrokeKind::Middle);
        p.galley(r.min + vec2(12.0, 6.0), galley, Color32::from_gray(55));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn either_edge_in_window_pixels() {
        let mut r = Ruler { mid: pos2(100.0, 80.0), half: 20.0, side: -1.0, scale: 2.0, ..Default::default() };
        assert_eq!(r.edge(), [(-200.0, 120.0), (600.0, 120.0)]);
        r.side = 1.0;
        assert_eq!(r.edge(), [(-200.0, 200.0), (600.0, 200.0)]);
    }

    #[test]
    fn snap_then_release_around_both_axes() {
        let mut r = Ruler::default();
        for axis in [0.0_f32, 90.0, -90.0, 180.0] {
            r.angle = (axis - 6.0).to_radians();
            r.raw = r.angle;
            r.rotate(4.0_f32.to_radians(), Pos2::ZERO);
            assert!((r.angle.to_degrees() - axis).abs() < 0.001);
            r.rotate(5.0_f32.to_radians(), Pos2::ZERO);
            assert!((r.angle.to_degrees() - axis).abs() < 0.001);
            r.rotate(2.0_f32.to_radians(), Pos2::ZERO);
            assert!((r.angle.to_degrees() - axis - 5.0).abs() < 0.001);
        }
    }

    #[test]
    fn drag_then_pivot_around_stationary_finger() {
        let mut r = Ruler::default();
        r.contacts.push((1, pos2(20.0, 0.0)));
        let anchor = pos2(20.0, 30.0);
        r.slide(0, anchor);
        assert_eq!(r.mid, pos2(0.0, 30.0));
        r.contacts.push((2, pos2(120.0, 30.0)));
        r.slide(1, pos2(20.0, 130.0));
        assert!((r.angle.to_degrees() - 90.0).abs() < 0.001);
        assert!(r.distance(anchor).abs() < 0.001);
        r.cancel();
        assert!(r.contacts.is_empty());
    }

    #[test]
    fn double_tap_centres_and_levels_the_ruler() {
        let mut r = Ruler { angle: 0.6, mid: pos2(12.0, 54.0), ..Default::default() };
        let p = r.mid;
        for _ in 0..2 {
            r.contacts.push((1, p));
            r.tap = Some((Instant::now(), p));
            r.release(0, p, true);
        }
        assert_eq!(r.mid, r.centre);
        assert_eq!(r.angle, 0.0);
        assert_eq!(r.raw, 0.0);
    }
}
