package campus.patterns.facade;

import campus.data.CampusData;
import campus.model.*;
import campus.patterns.adapter.CalendarProvider;
import campus.patterns.adapter.CalendarProvider.IcsAdapter;
import campus.patterns.builder.BookingRequestBuilder;
import campus.patterns.chain.ApprovalChain;
import campus.patterns.chain.ApprovalChain.ApprovalHandler;
import campus.patterns.composite.ResourceComponent;
import campus.patterns.composite.ResourceComponent.Group;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.factory.ResourceFactory;
import campus.patterns.observer.SlotRelease;
import campus.patterns.proxy.BookingService;
import campus.patterns.proxy.BookingService.EligibilityProxy;
import campus.patterns.proxy.BookingService.RealBookingService;
import campus.patterns.strategy.ApprovalStrategy;
import campus.patterns.template.ReportTemplate;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

public class CampusFacade {
    public record SearchHit(Resource resource, Boolean available, String accessProblem) {
    }

    private final CampusData data;
    private final BookingService booking;
    private final ApprovalHandler chain = ApprovalChain.standard();
    private final SlotRelease.Subject releases = new SlotRelease.Subject();
    private final CalendarProvider calendar = new IcsAdapter();
    private final SlotRelease.WaitlistObserver waitlistObserver;

    public CampusFacade(CampusData data) {
        this.data = data;
        this.booking = new EligibilityProxy(new RealBookingService(data), data);
        waitlistObserver = new SlotRelease.WaitlistObserver(data);
        releases.attach(waitlistObserver);
        releases.attach(new SlotRelease.ActivityLogObserver(data));
    }

    public CampusData data() {
        return data;
    }

    public void refresh() {
        waitlistObserver.expireHolds(releases);
    }

    public User login(String username, String password) {
        for (User u : data.users.values()) {
            if (u.username.equalsIgnoreCase(username) && u.password.equals(password)) {
                return u;
            }
        }
        return null;
    }

    public List<SearchHit> search(User me, Map<String, String> f) {
        String q = f.getOrDefault("q", "").trim().toLowerCase();
        String type = f.getOrDefault("type", "");
        String feature = f.getOrDefault("feature", "").trim().toLowerCase();
        int minCap = f.getOrDefault("minCapacity", "").isBlank() ? 0 : Integer.parseInt(f.get("minCapacity"));
        boolean accessible = "true".equals(f.get("accessible"));
        boolean mineOnly = "true".equals(f.get("mine"));
        LocalDateTime[] window = windowOf(f);
        List<SearchHit> hits = new ArrayList<>();
        for (Resource r : data.root.leaves()) {
            boolean text = q.isEmpty() || (r.name + " " + r.building + " " + r.owner).toLowerCase().contains(q);
            boolean feat = feature.isEmpty() || r.features.stream().anyMatch(x -> x.toLowerCase().contains(feature));
            if (!text || !feat || r.capacity < minCap || (accessible && !r.accessible) || (!type.isEmpty() && !r.type.name().equals(type))) {
                continue;
            }
            String problem = EligibilityProxy.accessProblem(me, r);
            if (mineOnly && problem != null) {
                continue;
            }
            Boolean free = window == null ? null : isFree(r, window[0], window[1]);
            hits.add(new SearchHit(r, free, problem));
        }
        return hits;
    }

    private LocalDateTime[] windowOf(Map<String, String> f) {
        if (f.getOrDefault("date", "").isBlank() || f.getOrDefault("start", "").isBlank() || f.getOrDefault("end", "").isBlank()) {
            return null;
        }
        LocalDate day = LocalDate.parse(f.get("date"));
        return new LocalDateTime[]{day.atTime(LocalTime.parse(f.get("start"))), day.atTime(LocalTime.parse(f.get("end")))};
    }

    private boolean isFree(Resource r, LocalDateTime s, LocalDateTime e) {
        int from = s.getHour() * 60 + s.getMinute(), to = e.getHour() * 60 + e.getMinute();
        if (!e.isAfter(s) || from < r.openHour * 60 || to > r.closeHour * 60) {
            return false;
        }
        for (MaintenanceWindow m : r.maintenance) {
            if (m.start().isBefore(e) && s.isBefore(m.end())) {
                return false;
            }
        }
        for (Reservation x : data.reservations) {
            if (x.resourceId.equals(r.id) && x.blocksSlot() && x.overlaps(s, e)) {
                return false;
            }
        }
        return true;
    }

    public Reservation reserve(User me, String resourceId, String date, String start, String end, String purpose, int attendees) {
        Resource res = data.resource(resourceId);
        LocalDate day = parseDate(date);
        BookingRequest req = BookingRequestBuilder.forUser(me).resource(res)
                .from(day.atTime(parseTime(start))).to(day.atTime(parseTime(end)))
                .purpose(purpose).attendees(attendees).build();
        Reservation r = booking.book(req);
        data.waitlist.removeIf(w -> w.userId.equals(me.id) && w.resourceId.equals(resourceId) && r.overlaps(w.start, w.end));
        if (r.state().name().equals("CONFIRMED")) {
            data.notify(me.id, res.name + " is confirmed for " + r.start.toLocalDate() + " " + r.start.toLocalTime() + ".");
        } else {
            data.notify(me.id, "Request sent for " + res.name + ". Waiting for: " + String.join(", ", r.steps));
        }
        return r;
    }

    public Reservation modify(User me, String id, String date, String start, String end) {
        Reservation r = owned(me, id);
        String st = r.state().name();
        boolean admin = me.role == Role.ADMIN;
        if (!(st.equals("PENDING") || st.equals("CONFIRMED") || (admin && st.equals("CHANGE_PENDING")))) {
            throw new IllegalStateException("Only pending or confirmed reservations can be changed");
        }
        LocalDate day = parseDate(date);
        LocalDateTime from = day.atTime(parseTime(start)), to = day.atTime(parseTime(end));
        Resource res = data.resource(r.resourceId);
        if (admin || st.equals("PENDING")) {
            LocalDateTime oldStart = r.start, oldEnd = r.end;
            booking.checkReschedule(r, from, to);
            if (st.equals("CHANGE_PENDING")) {
                r.reject();
            }
            booking.reschedule(r, from, to);
            releases.publish(res, oldStart, oldEnd);
            if (!r.userId.equals(me.id)) {
                data.notify(r.userId, "Your reservation for " + res.name + " was moved to " + from.toLocalDate() + " " + from.toLocalTime() + ".");
            }
            return r;
        }
        booking.checkReschedule(r, from, to);
        r.requestChange(from, to);
        data.notify(me.id, "Your change request for " + res.name + " was sent for approval. The current time stays valid until then.");
        return r;
    }

    public Reservation cancel(User me, String id) {
        Reservation r = owned(me, id);
        r.cancel();
        data.log(me.name + " cancelled " + r.id);
        releases.publish(data.resource(r.resourceId), r.start, r.end);
        return r;
    }

    public Reservation checkIn(User me, String id) {
        Reservation r = owned(me, id);
        LocalDateTime now = data.now();
        Resource res = data.resource(r.resourceId);
        boolean outside = now.isBefore(r.start.minusMinutes(res.checkInOpens)) || now.isAfter(r.end);
        if (outside && me.role != Role.ADMIN) {
            throw new BookingException("Check-in for " + res.name + " opens " + res.checkInOpens + " minutes before the start and closes at the end time");
        }
        r.checkIn();
        r.checkedInAt = now;
        return r;
    }

    public Reservation decide(User me, String id, boolean approve, String reason) {
        Reservation r = find(id);
        boolean change = r.state().name().equals("CHANGE_PENDING");
        if (!change && !r.state().name().equals("PENDING")) {
            throw new IllegalStateException("This request is no longer pending");
        }
        Resource res = data.resource(r.resourceId);
        LocalDateTime oldStart = r.start, oldEnd = r.end;
        if (change && approve) {
            booking.checkReschedule(r, r.changeStart, r.changeEnd);
        }
        String result = chain.handle(r, me, approve);
        String note = reason == null || reason.isBlank() ? "No reason given" : reason;
        if (change) {
            if (approve) {
                data.notify(r.userId, "Your change for " + res.name + " was approved. New time: " + r.start.toLocalDate() + " " + r.start.toLocalTime() + ".");
                releases.publish(res, oldStart, oldEnd);
            } else {
                r.note = note;
                data.notify(r.userId, "Your change request for " + res.name + " was rejected and your original time is kept. " + note);
            }
        } else if (approve) {
            data.notify(r.userId, r.state().name().equals("CONFIRMED")
                    ? res.name + " is confirmed for " + r.start.toLocalDate() + " " + r.start.toLocalTime() + "."
                    : "Your request for " + res.name + " passed a review step. Next: " + r.steps.peek() + ".");
        } else {
            r.note = note;
            data.notify(r.userId, "Your request for " + res.name + " was rejected. " + r.note);
            releases.publish(res, r.start, r.end);
        }
        data.log(result + " (" + r.id + ")");
        return r;
    }

    public List<Reservation> pendingFor(User me) {
        List<Reservation> out = new ArrayList<>();
        for (Reservation r : data.reservations) {
            if ((r.state().name().equals("PENDING") || r.state().name().equals("CHANGE_PENDING")) && chain.canHandleNow(r, me)) {
                out.add(r);
            }
        }
        return out;
    }

    public int sweepNoShows(User me) {
        requireAdmin(me);
        int count = 0;
        for (Reservation r : new ArrayList<>(data.reservations)) {
            Resource res = data.resource(r.resourceId);
            boolean open = r.state().name().equals("CONFIRMED") || r.state().name().equals("CHANGE_PENDING");
            if (open && data.now().isAfter(r.start.plusMinutes(res.noShowGrace))) {
                r.markNoShow();
                data.notify(r.userId, "You did not check in for " + res.name + ". The reservation was released.");
                releases.publish(res, r.start, r.end);
                count++;
            }
        }
        return count;
    }

    public WaitlistEntry joinWaitlist(User me, String resourceId, String date, String start, String end) {
        Resource res = data.resource(resourceId);
        LocalDate day = parseDate(date);
        LocalDateTime s = day.atTime(parseTime(start)), e = day.atTime(parseTime(end));
        if (isFree(res, s, e)) {
            throw new BookingException("This slot is free, so you can reserve it directly");
        }
        EligibilityProxy.check(me, res, s, e, data, "waitlist").ifPresent(m -> {
            throw new BookingException(m);
        });
        for (WaitlistEntry w : data.waitlist) {
            if (w.userId.equals(me.id) && w.resourceId.equals(resourceId) && w.start.equals(s) && w.end.equals(e)) {
                throw new BookingException("You are already on this waitlist");
            }
        }
        WaitlistEntry entry = new WaitlistEntry(data.nextId("W"), me.id, resourceId, s, e, data.now());
        data.waitlist.add(entry);
        return entry;
    }

    public void leaveWaitlist(User me, String id) {
        for (WaitlistEntry w : new ArrayList<>(data.waitlist)) {
            if (w.id.equals(id) && (w.userId.equals(me.id) || me.role == Role.ADMIN)) {
                data.waitlist.remove(w);
                if (w.holdUntil != null) {
                    releases.publish(data.resource(w.resourceId), w.start, w.end);
                }
            }
        }
    }

    public String exportCalendar(User me) {
        List<CalendarEvent> events = new ArrayList<>();
        for (Reservation r : data.reservations) {
            if (r.userId.equals(me.id) && r.blocksSlot() && data.resource(r.resourceId).calendarSync) {
                events.add(new CalendarEvent(me.id, r.purpose + " @ " + data.resource(r.resourceId).name, r.start, r.end, "RESERVATION"));
            }
        }
        return calendar.export(events);
    }

    public int importCalendar(User me, String payload) {
        List<CalendarEvent> events = calendar.importEvents(payload, me.id);
        data.externalEvents.removeIf(e -> e.userId().equals(me.id) && e.source().equals("IMPORTED"));
        data.externalEvents.addAll(events);
        return events.size();
    }

    public Map<String, Object> reports(User me) {
        requireAdmin(me);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("utilization", new ReportTemplate.UtilizationReport().generate(data));
        m.put("cancellations", new ReportTemplate.CancellationReport().generate(data));
        return m;
    }

    public void addBuilding(User me, String name) {
        requireAdmin(me);
        data.root.add(new Group(data.nextId("b-"), uniqueBuildingName(name, null), "BUILDING"));
    }

    public void renameBuilding(User me, String id, String name) {
        requireAdmin(me);
        ResourceComponent found = data.root.find(id == null ? "" : id);
        if (!(found instanceof Group g) || !"BUILDING".equals(g.kind)) {
            throw new BookingException("Building not found");
        }
        g.rename(uniqueBuildingName(name, g));
    }

    private String uniqueBuildingName(String name, Group self) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            throw new BookingException("Building name is required");
        }
        for (ResourceComponent other : data.root.children()) {
            if (other != self && other.name.equalsIgnoreCase(n)) {
                throw new BookingException("A building with this name already exists");
            }
        }
        return n;
    }

    private ApprovalStrategy strategyFor(String key) {
        return switch (key == null ? "" : key) {
            case "IMMEDIATE" -> new ApprovalStrategy.Immediate();
            case "ADMIN" -> new ApprovalStrategy.AdminApproval();
            case "SAFETY" -> new ApprovalStrategy.SafetyReview();
            default -> null;
        };
    }

    public Resource saveResource(User me, Map<String, String> p) {
        requireAdmin(me);
        List<String> features = new ArrayList<>();
        for (String f : p.getOrDefault("features", "").split(",")) {
            if (!f.isBlank()) {
                features.add(f.trim());
            }
        }
        int cap = Integer.parseInt(p.getOrDefault("capacity", "1")), open = Integer.parseInt(p.getOrDefault("open", "8")),
                close = Integer.parseInt(p.getOrDefault("close", "20"));
        if (cap < 1 || open < 0 || close > 23 || open >= close) {
            throw new BookingException("Check capacity and operating hours (0-23)");
        }
        boolean accessible = "true".equals(p.get("accessible"));
        Set<Role> roles = EnumSet.noneOf(Role.class);
        for (String name : p.getOrDefault("roles", "").split(",")) {
            if (!name.isBlank()) {
                roles.add(Role.valueOf(name.trim()));
            }
        }
        ApprovalStrategy strategy = strategyFor(p.get("approval"));
        String training = p.getOrDefault("training", "").trim();
        String id = p.getOrDefault("id", "");
        Resource r;
        if (!id.isBlank()) {
            r = data.resource(id);
            if (p.containsKey("name") && p.get("name").isBlank()) {
                throw new BookingException("Resource name is required");
            }
            r.name = p.getOrDefault("name", r.name);
            r.capacity = cap;
            r.features = features;
            r.accessible = accessible;
            r.owner = p.getOrDefault("owner", r.owner);
            r.openHour = open;
            r.closeHour = close;
            if (p.containsKey("training")) {
                r.requiredTraining = training.isEmpty() ? null : training;
            }
            if (!roles.isEmpty()) {
                r.allowedRoles.clear();
                r.allowedRoles.addAll(roles);
            }
        } else {
            if (p.getOrDefault("name", "").isBlank()) {
                throw new BookingException("Resource name is required");
            }
            Group b = data.root.find(p.getOrDefault("buildingId", "")) instanceof Group g ? g : null;
            if (b == null) {
                throw new BookingException("Choose a building");
            }
            r = ResourceFactory.forType(ResourceType.valueOf(p.get("type"))).create(data.nextId("res-"), p.get("name"),
                    cap, features, accessible, p.getOrDefault("owner", ""), open, close, training, roles);
            b.add(r);
        }
        if (strategy != null) {
            r.approval = strategy;
        }
        if (!p.getOrDefault("checkInOpens", "").isBlank()) {
            r.checkInOpens = Integer.parseInt(p.get("checkInOpens"));
        }
        if (!p.getOrDefault("noShowGrace", "").isBlank()) {
            r.noShowGrace = Integer.parseInt(p.get("noShowGrace"));
        }
        if (r.checkInOpens < 0 || r.checkInOpens > 120 || r.noShowGrace < 5 || r.noShowGrace > 120) {
            throw new BookingException("Check-in window must be 0-120 minutes and no-show grace 5-120 minutes");
        }
        if (p.containsKey("calendarSync")) {
            r.calendarSync = "true".equals(p.get("calendarSync"));
        }
        return r;
    }

    public int addMaintenance(User me, String resourceId, String start, String end, String reason) {
        requireAdmin(me);
        Resource res = data.resource(resourceId);
        LocalDateTime s = LocalDateTime.parse(start), e = LocalDateTime.parse(end);
        if (!e.isAfter(s)) {
            throw new BookingException("Maintenance must end after it starts");
        }
        List<Reservation> affected = new ArrayList<>();
        for (Reservation r : data.reservations) {
            if (r.resourceId.equals(resourceId) && r.blocksSlot() && r.overlaps(s, e)) {
                if (r.state().name().equals("CHECKED_IN")) {
                    throw new BookingException(data.user(r.userId).name + " is checked in to " + res.name + " until "
                            + r.end.toLocalTime() + ". Choose a maintenance time after that.");
                }
                affected.add(r);
            }
        }
        String why = reason == null || reason.isBlank() ? "Maintenance" : reason;
        res.maintenance.add(new MaintenanceWindow(s, e, why));
        for (Reservation r : affected) {
            r.cancel();
            data.notify(r.userId, "Your reservation for " + res.name + " was cancelled because of maintenance: " + why);
        }
        return affected.size();
    }

    private Reservation find(String id) {
        for (Reservation r : data.reservations) {
            if (r.id.equals(id)) {
                return r;
            }
        }
        throw new BookingException("Reservation not found");
    }

    private Reservation owned(User me, String id) {
        Reservation r = find(id);
        if (!r.userId.equals(me.id) && me.role != Role.ADMIN) {
            throw new SecurityException("This reservation belongs to someone else");
        }
        return r;
    }

    private void requireAdmin(User me) {
        if (me.role != Role.ADMIN) {
            throw new SecurityException("Administrator access required");
        }
    }

    private LocalDate parseDate(String s) {
        try {
            return LocalDate.parse(s);
        } catch (RuntimeException e) {
            throw new BookingException("Choose a valid date");
        }
    }

    private LocalTime parseTime(String s) {
        try {
            return LocalTime.parse(s);
        } catch (RuntimeException e) {
            throw new BookingException("Choose a valid time");
        }
    }
}
