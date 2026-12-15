package campus.data;

import campus.model.*;
import campus.patterns.composite.ResourceComponent;
import campus.patterns.composite.ResourceComponent.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

public class CampusData {
    public final Map<String, User> users = new LinkedHashMap<>();
    public final ResourceComponent.Group root = new ResourceComponent.Group("campus", "Campus", "CAMPUS");
    public final List<Reservation> reservations = new ArrayList<>();
    public final List<WaitlistEntry> waitlist = new ArrayList<>();
    public final List<Notification> notifications = new ArrayList<>();
    public final List<CalendarEvent> externalEvents = new ArrayList<>();
    public final List<String> activity = new ArrayList<>();
    private final Map<String, Integer> counters = new HashMap<>();
    private final Supplier<LocalDateTime> clock;

    public CampusData() {
        this(LocalDateTime::now);
    }

    public CampusData(Supplier<LocalDateTime> clock) {
        this.clock = clock;
    }

    public LocalDateTime now() {
        return clock.get().withSecond(0).withNano(0);
    }

    public User user(String id) {
        User u = users.get(id);
        if (u == null) {
            throw new BookingException("Unknown user");
        }
        return u;
    }

    public Resource resource(String id) {
        for (Resource r : root.leaves()) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        throw new BookingException("Unknown resource");
    }

    public String nextId(String prefix) {
        return prefix + counters.merge(prefix, 1, Integer::sum);
    }

    public void notify(String userId, String message) {
        notifications.add(new Notification(nextId("N"), userId, message, now()));
    }

    public void log(String line) {
        activity.add(now() + "  " + line);
    }
}
