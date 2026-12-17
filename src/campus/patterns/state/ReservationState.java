package campus.patterns.state;

import campus.model.Reservation;
import campus.patterns.strategy.ApprovalStrategy;
import java.time.LocalDateTime;

public interface ReservationState {
    ReservationState PENDING = new Pending();
    ReservationState CONFIRMED = new Confirmed();
    ReservationState CHANGE_PENDING = new ChangePending();
    ReservationState CHECKED_IN = new CheckedIn();
    ReservationState CANCELLED = new Cancelled();
    ReservationState REJECTED = new Rejected();
    ReservationState NO_SHOW = new NoShow();

    String name();

    boolean blocksSlot();

    default void approve(Reservation r) { throw deny("approve"); }
    default void reject(Reservation r) { throw deny("reject"); }
    default void cancel(Reservation r) { throw deny("cancel"); }
    default void checkIn(Reservation r) { throw deny("check in"); }
    default void markNoShow(Reservation r) { throw deny("mark as no-show"); }
    default void requestChange(Reservation r, LocalDateTime from, LocalDateTime to) { throw deny("change"); }

    default IllegalStateException deny(String action) {
        return new IllegalStateException("Cannot " + action + " a reservation that is " + name().toLowerCase().replace('_', ' '));
    }

    final class Pending implements ReservationState {
        public String name() { return "PENDING"; }
        public boolean blocksSlot() { return true; }

        public void approve(Reservation r) {
            r.steps.poll();
            if (r.steps.isEmpty()) {
                r.setState(CONFIRMED);
            }
        }

        public void reject(Reservation r) { r.setState(REJECTED); }
        public void cancel(Reservation r) { r.setState(CANCELLED); }

        public void requestChange(Reservation r, LocalDateTime from, LocalDateTime to) {
            r.start = from;
            r.end = to;
            r.history.add("RESCHEDULED " + from + " - " + to);
        }
    }

    final class ChangePending implements ReservationState {
        public String name() { return "CHANGE_PENDING"; }
        public boolean blocksSlot() { return true; }

        public void approve(Reservation r) {
            r.steps.clear();
            r.applyChange();
            r.setState(CONFIRMED);
        }

        public void reject(Reservation r) {
            r.steps.clear();
            r.discardChange();
            r.setState(CONFIRMED);
        }

        public void cancel(Reservation r) {
            r.steps.clear();
            r.discardChange();
            r.setState(CANCELLED);
        }

        public void checkIn(Reservation r) {
            r.steps.clear();
            r.discardChange();
            r.setState(CHECKED_IN);
        }

        public void markNoShow(Reservation r) {
            r.steps.clear();
            r.discardChange();
            r.setState(NO_SHOW);
        }
    }

    final class Confirmed implements ReservationState {
        public String name() { return "CONFIRMED"; }
        public boolean blocksSlot() { return true; }
        public void cancel(Reservation r) { r.setState(CANCELLED); }
        public void checkIn(Reservation r) { r.setState(CHECKED_IN); }
        public void markNoShow(Reservation r) { r.setState(NO_SHOW); }

        public void requestChange(Reservation r, LocalDateTime from, LocalDateTime to) {
            r.proposeChange(from, to);
            r.steps.clear();
            r.steps.add(ApprovalStrategy.ADMIN);
            r.setState(CHANGE_PENDING);
        }
    }

    final class CheckedIn implements ReservationState {
        public String name() { return "CHECKED_IN"; }
        public boolean blocksSlot() { return true; }
    }

    final class Cancelled implements ReservationState {
        public String name() { return "CANCELLED"; }
        public boolean blocksSlot() { return false; }
    }

    final class Rejected implements ReservationState {
        public String name() { return "REJECTED"; }
        public boolean blocksSlot() { return false; }
    }

    final class NoShow implements ReservationState {
        public String name() { return "NO_SHOW"; }
        public boolean blocksSlot() { return false; }
    }
}
