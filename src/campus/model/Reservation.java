package campus.model;

import campus.patterns.state.ReservationState;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class Reservation {
    public final String id, resourceId, userId;
    public final LocalDateTime createdAt;
    public final Deque<String> steps = new ArrayDeque<>();
    public final List<String> history = new ArrayList<>();
    public LocalDateTime start, end, changeStart, changeEnd, checkedInAt;
    public String purpose, note = "";
    public int attendees;
    private ReservationState state = ReservationState.PENDING;

    public Reservation(String id, String resourceId, String userId, LocalDateTime start, LocalDateTime end,
                       String purpose, int attendees, LocalDateTime createdAt) {
        this.id = id;
        this.resourceId = resourceId;
        this.userId = userId;
        this.start = start;
        this.end = end;
        this.purpose = purpose;
        this.attendees = attendees;
        this.createdAt = createdAt;
    }

    public ReservationState state() {
        return state;
    }

    public void setState(ReservationState next) {
        history.add(state.name() + " -> " + next.name());
        state = next;
    }

    public boolean blocksSlot() {
        return state.blocksSlot();
    }

    public boolean overlaps(LocalDateTime from, LocalDateTime to) {
        return start.isBefore(to) && from.isBefore(end);
    }

    public void requestChange(LocalDateTime from, LocalDateTime to) { state.requestChange(this, from, to); }

    public void proposeChange(LocalDateTime from, LocalDateTime to) {
        changeStart = from;
        changeEnd = to;
        history.add("CHANGE REQUESTED " + from + " - " + to);
    }

    public void applyChange() {
        history.add("CHANGED TO " + changeStart + " - " + changeEnd);
        start = changeStart;
        end = changeEnd;
        discardChange();
    }

    public void discardChange() {
        changeStart = null;
        changeEnd = null;
    }

    public void approve() { state.approve(this); }
    public void reject() { state.reject(this); }
    public void cancel() { state.cancel(this); }
    public void checkIn() { state.checkIn(this); }
    public void markNoShow() { state.markNoShow(this); }
}
