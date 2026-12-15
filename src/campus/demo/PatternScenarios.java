package campus.demo;

import campus.data.CampusData;
import campus.data.SeedData;
import campus.model.*;
import campus.patterns.adapter.CalendarProvider.IcsAdapter;
import campus.patterns.builder.BookingRequestBuilder;
import campus.patterns.chain.ApprovalChain;
import campus.patterns.composite.ResourceComponent;
import campus.patterns.composite.ResourceComponent.Group;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.facade.CampusFacade;
import campus.patterns.factory.ResourceFactory;
import campus.patterns.observer.SlotRelease;
import campus.patterns.proxy.BookingService.EligibilityProxy;
import campus.patterns.proxy.BookingService.RealBookingService;
import campus.patterns.singleton.CampusDataStore;
import campus.patterns.state.ReservationState;
import campus.patterns.strategy.ApprovalStrategy;
import campus.patterns.template.ReportTemplate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;

public final class PatternScenarios {
    private PatternScenarios() {
    }

    public static void main(String[] args) {
        for (Map<String, Object> s : runAll()) {
            System.out.println("== " + s.get("pattern") + " (" + s.get("category") + (Boolean.TRUE.equals(s.get("bonus")) ? ", bonus" : "") + ")");
            for (Object line : (List<?>) s.get("output")) System.out.println("   " + line);
        }
    }

    public static List<Map<String, Object>> runAll() {
        List<Map<String, Object>> all = new ArrayList<>();
        all.add(run("Singleton", "Creational", false, PatternScenarios::singleton));
        all.add(run("Factory Method", "Creational", false, PatternScenarios::factory));
        all.add(run("Composite", "Structural", false, PatternScenarios::composite));
        all.add(run("Proxy", "Structural", false, PatternScenarios::proxy));
        all.add(run("Strategy", "Behavioral", false, PatternScenarios::strategy));
        all.add(run("Observer", "Behavioral", false, PatternScenarios::observer));
        all.add(run("State", "Behavioral", false, PatternScenarios::state));
        all.add(run("Builder", "Creational", true, PatternScenarios::builder));
        all.add(run("Adapter", "Structural", true, PatternScenarios::adapter));
        all.add(run("Facade", "Structural", true, PatternScenarios::facade));
        all.add(run("Chain of Responsibility", "Behavioral", true, PatternScenarios::chain));
        all.add(run("Template Method", "Behavioral", true, PatternScenarios::template));
        return all;
    }

    private static Map<String, Object> run(String name, String category, boolean bonus, Consumer<List<String>> body) {
        List<String> out = new ArrayList<>();
        try {
            body.accept(out);
        } catch (RuntimeException e) {
            out.add("Unexpected: " + e.getMessage());
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pattern", name);
        m.put("category", category);
        m.put("bonus", bonus);
        m.put("output", out);
        return m;
    }

    private static void attempt(List<String> out, String label, Runnable action) {
        try {
            action.run();
            out.add(label + " -> accepted");
        } catch (RuntimeException e) {
            out.add(label + " -> refused: " + e.getMessage());
        }
    }

    private static Reservation byPurpose(CampusData d, String purpose) {
        return d.reservations.stream().filter(r -> r.purpose.equals(purpose)).findFirst().orElseThrow();
    }

    private static LocalDateTime tomorrow(CampusData d, int hour) {
        return d.now().toLocalDate().plusDays(1).atTime(hour, 0);
    }

    static void singleton(List<String> out) {
        CampusDataStore a = CampusDataStore.getInstance(), b = CampusDataStore.getInstance();
        out.add("getInstance() called twice, same object: " + (a == b));
        out.add("Shared data holds " + a.data().users.size() + " users and " + a.data().root.leaves().size() + " resources");
    }

    static void factory(List<String> out) {
        for (ResourceType t : ResourceType.values()) {
            Resource r = ResourceFactory.forType(t).create("x-" + t, t.label + " sample", 4, List.of(), true, "Demo", 8, 18, null, null);
            out.add(t.label + ": policy = " + r.approval.name() + ", training = " + (r.requiredTraining == null ? "none" : r.requiredTraining)
                    + ", roles = " + r.allowedRoles.size() + ", check-in " + r.checkInOpens + " min before");
        }
    }

    static void composite(List<String> out) {
        CampusData d = SeedData.create();
        out.add("Campus: " + d.root.leaves().size() + " bookable resources, total capacity " + d.root.totalCapacity());
        for (ResourceComponent c : d.root.children()) {
            out.add("  " + c.name + ": " + c.leaves().size() + " resources, capacity " + c.totalCapacity());
        }
        Resource leaf = d.resource("s101");
        out.add("A single room answers the same calls: " + leaf.name + " capacity " + leaf.totalCapacity());
    }

    static void proxy(List<String> out) {
        CampusData d = SeedData.create();
        var service = new EligibilityProxy(new RealBookingService(d), d);
        Resource lab = d.resource("elab"), room = d.resource("s101");
        LocalDateTime t = tomorrow(d, 11);
        attempt(out, "Omar (no lab training) books Electronics Lab", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u2")).resource(lab).from(t).to(t.plusHours(1)).build()));
        attempt(out, "Sara (student) books the Seminar Hall", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u1")).resource(d.resource("sem")).from(t).to(t.plusHours(1)).build()));
        attempt(out, "Sara books a room for 5 hours (student limit is 3)", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u1")).resource(room).from(t).to(t.plusHours(5)).build()));
        attempt(out, "Sara books Study Room 101 for 1 hour", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u1")).resource(room).from(t).to(t.plusHours(1)).build()));
        attempt(out, "Omar books the same slot", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u2")).resource(room).from(t).to(t.plusHours(1)).build()));
        attempt(out, "Sara books Study Room 102 at the same time", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u1")).resource(d.resource("s102")).from(t).to(t.plusHours(1)).build()));
    }

    static void strategy(List<String> out) {
        ApprovalStrategy[] all = {new ApprovalStrategy.Immediate(), new ApprovalStrategy.AdminApproval(), new ApprovalStrategy.SafetyReview()};
        CampusData d = SeedData.create();
        for (ApprovalStrategy s : all) {
            out.add(s.name());
            for (String id : List.of("u1", "u3", "u4", "u6")) {
                User u = d.user(id);
                out.add("   " + u.role.label + " -> steps " + s.requiredSteps(u));
            }
        }
    }

    static void observer(List<String> out) {
        CampusData d = SeedData.create();
        SlotRelease.Subject subject = new SlotRelease.Subject();
        SlotRelease.WaitlistObserver waitlist = new SlotRelease.WaitlistObserver(d);
        subject.attach(waitlist);
        subject.attach(new SlotRelease.ActivityLogObserver(d));
        Reservation r = byPurpose(d, "Project meeting");
        WaitlistEntry sara = d.waitlist.get(0);
        d.waitlist.add(new WaitlistEntry(d.nextId("W"), "u4", r.resourceId, r.start, r.end, d.now()));
        out.add("Waitlist for Study Room 102 on " + r.start.toLocalDate() + " " + r.start.toLocalTime() + ": Sara first, Hassan second. Omar holds the slot");
        r.cancel();
        subject.publish(d.resource(r.resourceId), r.start, r.end);
        d.notifications.stream().filter(n -> n.userId.equals("u1")).skip(1).forEach(n -> out.add("Sara receives: " + n.message));
        out.add("Hassan notified while Sara holds the slot: " + d.waitlist.get(1).notified);
        var service = new EligibilityProxy(new RealBookingService(d), d);
        attempt(out, "Hassan tries to book the held slot", () ->
                service.book(BookingRequestBuilder.forUser(d.user("u4")).resource(d.resource(r.resourceId)).from(r.start).to(r.end).build()));
        sara.holdUntil = d.now().minusMinutes(1);
        waitlist.expireHolds(subject);
        out.add("Sara's hold expires, she is removed. Hassan notified: " + d.waitlist.get(0).notified);
        out.add("Activity log: " + d.activity.get(d.activity.size() - 1));
    }

    static void state(List<String> out) {
        CampusData d = SeedData.create();
        Reservation r = byPurpose(d, "Titration practice");
        out.add("Lab request starts as " + r.state().name() + " with steps " + r.steps);
        r.approve();
        out.add("After the safety step: " + r.state().name() + " " + r.steps);
        r.approve();
        out.add("After the admin step: " + r.state().name());
        r.checkIn();
        out.add("After check-in: " + r.state().name());
        attempt(out, "Cancel while " + r.state().name(), r::cancel);
        Reservation lecture = byPurpose(d, "Guest lecture");
        out.add("Guest lecture change requested: " + lecture.state().name() + ", current " + lecture.start.toLocalTime() + ", proposed " + lecture.changeStart.toLocalTime());
        lecture.approve();
        out.add("After admin approval: " + lecture.state().name() + ", now " + lecture.start.toLocalTime());
        out.add("History: " + r.history);
    }

    static void builder(List<String> out) {
        CampusData d = SeedData.create();
        Resource room = d.resource("s101");
        LocalDateTime t = tomorrow(d, 12);
        BookingRequest ok = BookingRequestBuilder.forUser(d.user("u1")).resource(room).from(t).to(t.plusHours(2)).purpose("Study").attendees(3).build();
        out.add("Built: " + ok.resource().name + " " + ok.start() + " for " + ok.attendees() + " people");
        attempt(out, "Build with 9 attendees in a 4-seat room", () ->
                BookingRequestBuilder.forUser(d.user("u1")).resource(room).from(t).to(t.plusHours(1)).attendees(9).build());
        attempt(out, "Build without an end time", () ->
                BookingRequestBuilder.forUser(d.user("u1")).resource(room).from(t).build());
    }

    static void adapter(List<String> out) {
        CampusData d = SeedData.create();
        IcsAdapter adapter = new IcsAdapter();
        Reservation r = byPurpose(d, "Algorithms study group");
        String ics = adapter.export(List.of(new CalendarEvent("u1", r.purpose, r.start, r.end, "RESERVATION")));
        out.add("Exported ICS:");
        for (String line : ics.split("\r\n")) out.add("   " + line);
        out.add("Imported back as " + adapter.importEvents(ics, "u1").size() + " internal event(s)");
    }

    static void facade(List<String> out) {
        CampusFacade f = new CampusFacade(SeedData.create());
        User sara = f.data().user("u1");
        String day = LocalDate.now().plusDays(2).toString();
        Reservation r = f.reserve(sara, "s101", day, "14:00", "15:00", "Facade demo", 2);
        out.add("One reserve() call ran builder, proxy, booking, notifications: " + r.state().name());
        attempt(out, "Second user, same slot", () -> f.reserve(f.data().user("u2"), "s101", day, "14:00", "15:00", "", 1));
        f.cancel(sara, r.id);
        out.add("cancel() released the slot and informed the observers: " + r.state().name());
    }

    static void chain(List<String> out) {
        CampusData d = SeedData.create();
        Reservation r = byPurpose(d, "Titration practice");
        var chain = ApprovalChain.standard();
        out.add("Pending steps: " + r.steps);
        attempt(out, "Sara tries to approve her own request", () -> chain.handle(r, d.user("u1"), true));
        out.add(chain.handle(r, d.user("u5"), true) + " -> now " + r.state().name() + " " + r.steps);
        out.add(chain.handle(r, d.user("u6"), true) + " -> now " + r.state().name());
    }

    static void template(List<String> out) {
        CampusData d = SeedData.create();
        for (Map<String, Object> rep : List.of(new ReportTemplate.UtilizationReport().generate(d), new ReportTemplate.CancellationReport().generate(d))) {
            out.add(rep.get("title") + ": " + ((List<?>) rep.get("rows")).size() + " rows");
            out.add("   " + rep.get("summary"));
        }
    }
}
