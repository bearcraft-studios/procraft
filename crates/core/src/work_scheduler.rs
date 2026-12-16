//! Fair admission control for expensive CPU/GPU-backed brush work.
//!
//! The gate deliberately does not prefer previews, brush loading, or warm-up. Every
//! request receives a ticket and is served in ticket order. This makes queue age
//! the tie breaker and prevents a stream of one work type from starving another.

use std::collections::VecDeque;
use std::sync::OnceLock;

use parking_lot::{Condvar, Mutex};

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub(crate) enum WorkKind {
    Preview,
    BrushPreparation,
}

#[derive(Debug)]
struct State {
    next_ticket: u64,
    queue: VecDeque<(u64, WorkKind)>,
    active: bool,
}

/// A single fair lane for work that competes for the brush/GPU working set.
///
/// This is intentionally a small admission gate rather than a global rendering
/// lock. It limits only the expensive preparation/preview sections, allowing
/// unrelated input, state reads, and UI composition to continue.
pub(crate) struct FairWorkGate {
    state: Mutex<State>,
    changed: Condvar,
}

impl FairWorkGate {
    pub(crate) const fn new() -> Self {
        Self {
            state: Mutex::new(State { next_ticket: 0, queue: VecDeque::new(), active: false }),
            changed: Condvar::new(),
        }
    }

    pub(crate) fn enter(&self, kind: WorkKind) -> WorkPermit<'_> {
        let mut state = self.state.lock();
        let ticket = state.next_ticket;
        state.next_ticket = state.next_ticket.wrapping_add(1);
        state.queue.push_back((ticket, kind));
        while state.active || state.front_ticket() != Some(ticket) {
            self.changed.wait(&mut state);
        }
        let _ = state.queue.pop_front();
        state.active = true;
        WorkPermit { gate: self }
    }

    fn leave(&self) {
        let mut state = self.state.lock();
        state.active = false;
        self.changed.notify_all();
    }

    #[cfg(test)]
    fn pending(&self) -> usize {
        self.state.lock().queue.len()
    }
}

impl State {
    fn front_ticket(&self) -> Option<u64> {
        self.queue.front().map(|(ticket, _)| *ticket)
    }
}

pub(crate) struct WorkPermit<'a> {
    gate: &'a FairWorkGate,
}

impl Drop for WorkPermit<'_> {
    fn drop(&mut self) {
        self.gate.leave();
    }
}

static GLOBAL: OnceLock<FairWorkGate> = OnceLock::new();

pub(crate) fn global() -> &'static FairWorkGate {
    GLOBAL.get_or_init(FairWorkGate::new)
}

#[cfg(test)]
mod tests {
    use std::sync::{Arc, Mutex};
    use std::thread;

    use super::{FairWorkGate, WorkKind};

    #[test]
    fn serves_mixed_work_in_ticket_order() {
        let gate = Arc::new(FairWorkGate::new());
        let first = gate.enter(WorkKind::Preview);
        let order = Arc::new(Mutex::new(Vec::new()));
        let first_gate = Arc::clone(&gate);
        let first_order = Arc::clone(&order);
        let first_thread = thread::spawn(move || {
            let _permit = first_gate.enter(WorkKind::BrushPreparation);
            first_order.lock().map(|mut seen| seen.push(WorkKind::BrushPreparation)).ok();
        });
        while gate.pending() != 1 {
            thread::yield_now();
        }
        let second_gate = Arc::clone(&gate);
        let second_order = Arc::clone(&order);
        let second_thread = thread::spawn(move || {
            let _permit = second_gate.enter(WorkKind::Preview);
            second_order.lock().map(|mut seen| seen.push(WorkKind::Preview)).ok();
        });
        while gate.pending() != 2 {
            thread::yield_now();
        }
        drop(first);
        first_thread.join().ok();
        second_thread.join().ok();
        let seen = order.lock().map(|seen| seen.clone()).unwrap_or_else(|_| Vec::new());
        assert_eq!(seen, [WorkKind::BrushPreparation, WorkKind::Preview]);
    }

    #[test]
    fn permit_release_always_wakes_the_next_ticket() {
        let gate = Arc::new(FairWorkGate::new());
        let first = gate.enter(WorkKind::Preview);
        let gate_for_thread = Arc::clone(&gate);
        let finished = Arc::new(std::sync::atomic::AtomicBool::new(false));
        let finished_for_thread = Arc::clone(&finished);
        let thread = thread::spawn(move || {
            let _permit = gate_for_thread.enter(WorkKind::BrushPreparation);
            finished_for_thread.store(true, std::sync::atomic::Ordering::Release);
        });
        while gate.pending() != 1 {
            thread::yield_now();
        }
        assert!(!finished.load(std::sync::atomic::Ordering::Acquire));
        drop(first);
        thread.join().ok();
        assert!(finished.load(std::sync::atomic::Ordering::Acquire));
    }
}
