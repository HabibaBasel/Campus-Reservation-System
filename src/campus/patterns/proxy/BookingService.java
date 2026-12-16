package campus.patterns.proxy;

import campus.data.CampusData;
import campus.model.BookingException;
import campus.model.BookingRequest;
import campus.model.Reservation;
import campus.model.User;
import campus.model.WaitlistEntry;
import campus.patterns.composite.ResourceComponent.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

public interface BookingService {
    Reservation book(BookingRequest request);

    void reschedule(Reservation reservation, LocalDateTime start, LocalDateTime end);

    void checkReschedule(Reservation reservation, LocalDateTime start, LocalDateTime end);

    class RealBookingService implements BookingService {
        private final CampusData data;

        public RealBookingService(CampusData data) {
            this.data = data;
        }

        public Reservation book(BookingRequest q) {
            ensureFree(q.resource().id, q.start(), q.end(), null);
            Reservation r = new Reservation(data.nextId("R"), q.resource().id, q.user().id,
                    q.start(), q.end(), q.purpose(), q.attendees(), data.now());
            r.steps.addAll(q.resource().approval.requiredSteps(q.user()));
            data.reservations.add(r);
            if (r.steps.isEmpty()) {
                r.approve();
            }
            return r;
        }

        public void reschedule(Reservation r, LocalDateTime start, LocalDateTime end) {
            ensureFree(r.resourceId, start, end, r.id);
            r.start = start;
            r.end = end;
            r.history.add("RESCHEDULED " + start + " - " + end);
        }

        public void checkReschedule(Reservation r, LocalDateTime start, LocalDateTime end) {
            ensureFree(r.resourceId, start, end, r.id);
        }

        private void ensureFree(String resourceId, LocalDateTime start, LocalDateTime end, String ignoreId) {
            for (Reservation other : data.reservations) {
                boolean same = other.resourceId.equals(resourceId) && !other.id.equals(ignoreId);
                if (same && other.blocksSlot() && other.overlaps(start, end)) {
                    throw new BookingException("This time slot is already reserved", true);
                }
            }
        }
    }

    class EligibilityProxy implements BookingService {
        private final BookingService target;
        private final CampusData data;

        public EligibilityProxy(BookingService target, CampusData data) {
            this.target = target;
            this.data = data;
        }

        public Reservation book(BookingRequest q) {
            check(q.user(), q.resource(), q.start(), q.end(), data, null).ifPresent(msg -> {
                throw new BookingException(msg);
            });
            return target.book(q);
        }

        public void checkReschedule(Reservation r, LocalDateTime start, LocalDateTime end) {
            User owner = data.user(r.userId);
            Resource res = data.resource(r.resourceId);
            check(owner, res, start, end, data, r.id).ifPresent(msg -> {
                throw new BookingException(msg);
            });
            target.checkReschedule(r, start, end);
        }

        public void reschedule(Reservation r, LocalDateTime start, LocalDateTime end) {
            User owner = data.user(r.userId);
            Resource res = data.resource(r.resourceId);
            check(owner, res, start, end, data, r.id).ifPresent(msg -> {
                throw new BookingException(msg);
            });
            target.reschedule(r, start, end);
        }

        public static String accessProblem(User u, Resource res) {
            if (!res.allowedRoles.contains(u.role)) {
                return u.role.label + " accounts cannot book this resource";
            }
            if (res.requiredTraining != null && !u.trainings.contains(res.requiredTraining)) {
                return "Requires completed training: " + res.requiredTraining;
            }
            return null;
        }

        public static Optional<String> check(User u, Resource res, LocalDateTime s, LocalDateTime e,
                                             CampusData d, String ignoreId) {
            String access = accessProblem(u, res);
            if (access != null) {
                return Optional.of(access);
            }
            if (!e.isAfter(s)) {
                return Optional.of("End time must be after the start time");
            }
            if (s.isBefore(d.now())) {
                return Optional.of("This time has already started or passed");
            }
            if (s.isAfter(d.now().plusDays(u.role.maxAdvanceDays))) {
                return Optional.of(u.role.label + " bookings open " + u.role.maxAdvanceDays + " days ahead at most");
            }
            if (Duration.between(s, e).toMinutes() > u.role.maxHours * 60L) {
                return Optional.of(u.role.label + " bookings are limited to " + u.role.maxHours + " hours");
            }
            int from = s.getHour() * 60 + s.getMinute();
            int to = e.getHour() * 60 + e.getMinute();
            if (!s.toLocalDate().equals(e.toLocalDate()) || from < res.openHour * 60 || to > res.closeHour * 60) {
                return Optional.of("Open hours are " + res.openHour + ":00 to " + res.closeHour + ":00");
            }
            for (var m : res.maintenance) {
                if (m.start().isBefore(e) && s.isBefore(m.end())) {
                    return Optional.of("Unavailable due to maintenance: " + m.reason());
                }
            }
            for (Reservation other : d.reservations) {
                if (!other.userId.equals(u.id) || other.id.equals(ignoreId) || !other.blocksSlot()) {
                    continue;
                }
                boolean clash = other.overlaps(s, e)
                        || (other.changeStart != null && other.changeStart.isBefore(e) && s.isBefore(other.changeEnd));
                if (clash) {
                    return Optional.of("You already have a reservation at this time (" + d.resource(other.resourceId).name + ")");
                }
            }
            for (WaitlistEntry w : d.waitlist) {
                boolean held = w.holdUntil != null && w.holdUntil.isAfter(d.now());
                if (held && w.resourceId.equals(res.id) && !w.userId.equals(u.id) && w.start.isBefore(e) && s.isBefore(w.end)) {
                    return Optional.of("This slot is held for the next person on the waitlist until " + w.holdUntil.toLocalTime());
                }
            }
            if (ignoreId == null) {
                long active = d.reservations.stream()
                        .filter(r -> r.userId.equals(u.id) && r.blocksSlot() && r.end.isAfter(d.now()))
                        .count();
                if (active >= u.role.maxActive) {
                    return Optional.of("You reached the limit of " + u.role.maxActive + " active reservations");
                }
            }
            return Optional.empty();
        }
    }
}
