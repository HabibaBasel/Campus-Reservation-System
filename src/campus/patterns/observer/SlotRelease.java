package campus.patterns.observer;

import campus.data.CampusData;
import campus.model.Notification;
import campus.model.Reservation;
import campus.model.User;
import campus.model.WaitlistEntry;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.proxy.BookingService.EligibilityProxy;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class SlotRelease {
    private SlotRelease() {
    }

    public interface Observer {
        void slotReleased(Resource resource, LocalDateTime from, LocalDateTime to);
    }

    public static class Subject {
        private final List<Observer> observers = new ArrayList<>();

        public void attach(Observer o) {
            observers.add(o);
        }

        public void detach(Observer o) {
            observers.remove(o);
        }

        public void publish(Resource resource, LocalDateTime from, LocalDateTime to) {
            for (Observer o : observers) {
                o.slotReleased(resource, from, to);
            }
        }
    }

    public static class WaitlistObserver implements Observer {
        public static final int HOLD_MINUTES = 15;
        private final CampusData data;

        public WaitlistObserver(CampusData data) {
            this.data = data;
        }

        public void slotReleased(Resource resource, LocalDateTime from, LocalDateTime to) {
            for (WaitlistEntry e : data.waitlist) {
                if (!e.resourceId.equals(resource.id) || e.notified) {
                    continue;
                }
                if (!(e.start.isBefore(to) && from.isBefore(e.end)) || !slotIsFree(e)) {
                    continue;
                }
                User waiting = data.user(e.userId);
                if (EligibilityProxy.check(waiting, resource, e.start, e.end, data, null).isPresent()) {
                    continue;
                }
                e.notified = true;
                e.holdUntil = data.now().plusMinutes(HOLD_MINUTES);
                String when = e.start.format(DateTimeFormatter.ofPattern("EEE d MMM, HH:mm"))
                        + " - " + e.end.format(DateTimeFormatter.ofPattern("HH:mm"));
                data.notify(e.userId, resource.name + " is now free on " + when + ". It is held for you for " + HOLD_MINUTES + " minutes.");
                return;
            }
        }

        public void expireHolds(Subject subject) {
            List<WaitlistEntry> expired = new ArrayList<>();
            for (WaitlistEntry e : data.waitlist) {
                if (e.holdUntil != null && !e.holdUntil.isAfter(data.now())) {
                    expired.add(e);
                }
            }
            for (WaitlistEntry e : expired) {
                data.waitlist.remove(e);
                Resource res = data.resource(e.resourceId);
                data.notify(e.userId, "Your hold on " + res.name + " expired and you were removed from the waitlist.");
                subject.publish(res, e.start, e.end);
            }
        }

        private boolean slotIsFree(WaitlistEntry e) {
            for (Reservation r : data.reservations) {
                if (r.resourceId.equals(e.resourceId) && r.blocksSlot() && r.overlaps(e.start, e.end)) {
                    return false;
                }
            }
            return true;
        }
    }

    public static class ActivityLogObserver implements Observer {
        private final CampusData data;

        public ActivityLogObserver(CampusData data) {
            this.data = data;
        }

        public void slotReleased(Resource resource, LocalDateTime from, LocalDateTime to) {
            data.log("Slot released: " + resource.name + " " + from + " - " + to);
        }
    }
}
