package campus.data;

import campus.model.*;
import campus.patterns.composite.ResourceComponent.Group;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.factory.ResourceFactory;
import campus.patterns.proxy.BookingService.RealBookingService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public final class SeedData {
    private SeedData() {
    }

    public static CampusData create() {
        return create(LocalDateTime::now);
    }

    public static CampusData create(Supplier<LocalDateTime> clock) {
        CampusData d = new CampusData(clock);
        users(d);
        catalog(d);
        reservations(d);
        return d;
    }

    private static void users(CampusData d) {
        User[] all = {
                new User("u1", "sara", "Sara Ahmed", Role.STUDENT, false, "lab-safety"),
                new User("u2", "omar", "Omar Khaled", Role.STUDENT, false),
                new User("u3", "mona", "Mona Adel", Role.TA, false, "lab-safety", "3d-printer"),
                new User("u4", "hassan", "Dr. Hassan Fathy", Role.FACULTY, false, "lab-safety", "3d-printer"),
                new User("u5", "hany", "Eng. Hany Samir", Role.STAFF, true, "lab-safety"),
                new User("u6", "admin", "Nadia Youssef", Role.ADMIN, true, "lab-safety", "3d-printer")
        };
        for (User u : all) {
            d.users.put(u.id, u);
        }
    }

    private static Group building(CampusData d, String id, String name) {
        Group g = new Group(id, name, "BUILDING");
        d.root.add(g);
        return g;
    }

    private static void add(Group g, ResourceType t, String id, String name, int cap, List<String> features,
                            boolean accessible, String owner, int open, int close, String training, Role... roles) {
        Set<Role> allowed = roles.length == 0 ? null : EnumSet.copyOf(Arrays.asList(roles));
        g.add(ResourceFactory.forType(t).create(id, name, cap, features, accessible, owner, open, close, training, allowed));
    }

    private static void catalog(CampusData d) {
        Group lib = building(d, "b-lib", "Main Library");
        Group eng = building(d, "b-eng", "Engineering Building");
        Group sci = building(d, "b-sci", "Science Building");
        Group media = building(d, "b-media", "Media Center");
        add(lib, ResourceType.ROOM, "s101", "Study Room 101", 4, List.of("Whiteboard", "Power outlets"), true, "Library Services", 8, 22, null);
        add(lib, ResourceType.ROOM, "s102", "Study Room 102", 6, List.of("Projector", "Whiteboard"), true, "Library Services", 8, 22, null);
        add(lib, ResourceType.ROOM, "s201", "Study Room 201", 4, List.of("Quiet zone"), false, "Library Services", 8, 22, null);
        add(lib, ResourceType.ROOM, "pod1", "Group Study Pod", 8, List.of("Large display", "Whiteboard"), true, "Library Services", 8, 22, null);
        add(eng, ResourceType.LAB, "elab", "Electronics Lab", 20, List.of("Oscilloscopes", "Soldering stations"), true, "Dept. of Electrical Engineering", 9, 18, null);
        add(eng, ResourceType.MEETING, "mre1", "Meeting Room E-1", 12, List.of("Projector", "Video conferencing"), true, "Engineering Dean Office", 8, 18, null);
        add(eng, ResourceType.EQUIPMENT, "print3d", "3D Printer", 1, List.of("PLA and PETG", "220 mm build volume"), true, "Makerspace", 9, 17, "3d-printer");
        add(sci, ResourceType.LAB, "chem", "Chemistry Lab", 24, List.of("Fume hoods", "Eyewash station"), true, "Dept. of Chemistry", 9, 17, null);
        add(sci, ResourceType.MEETING, "sem", "Seminar Hall", 60, List.of("Stage", "Projector", "Microphones"), true, "Science Faculty", 8, 20, null, Role.FACULTY, Role.STAFF, Role.ADMIN);
        add(media, ResourceType.EQUIPMENT, "cam", "DSLR Camera Kit", 1, List.of("Tripod", "Two lenses"), true, "Media Center", 9, 17, null);
        add(media, ResourceType.EQUIPMENT, "proj", "Portable Projector", 1, List.of("HDMI", "3000 lumens"), true, "Media Center", 8, 20, null, Role.TA, Role.FACULTY, Role.STAFF, Role.ADMIN);
        add(media, ResourceType.EQUIPMENT, "laptops", "Laptop Cart", 20, List.of("20 laptops", "Charging cart"), true, "IT Services", 8, 18, null, Role.TA, Role.FACULTY, Role.STAFF, Role.ADMIN);
        LocalDate today = d.now().toLocalDate();
        d.resource("chem").maintenance.add(new MaintenanceWindow(today.plusDays(2).atTime(9, 0), today.plusDays(2).atTime(13, 0), "Fume hood inspection"));
        d.resource("s201").maintenance.add(new MaintenanceWindow(today.plusDays(3).atTime(8, 0), today.plusDays(3).atTime(22, 0), "Carpet replacement"));
    }

    private static Reservation seed(CampusData d, RealBookingService svc, String userId, String resId, int day,
                                    int hour, int hours, String purpose, String action) {
        return seedAt(d, svc, userId, resId, d.now().toLocalDate().plusDays(day).atTime(hour, 0), hours, purpose, action);
    }

    private static Reservation seedAt(CampusData d, RealBookingService svc, String userId, String resId,
                                      LocalDateTime s, int hours, String purpose, String action) {
        Resource res = d.resource(resId);
        Reservation r = svc.book(new BookingRequest(d.user(userId), res, s, s.plusHours(hours), purpose, 1));
        if ("cancel".equals(action)) {
            r.cancel();
        } else if ("checkin".equals(action)) {
            r.checkIn();
            r.checkedInAt = s.minusMinutes(5);
        }
        return r;
    }

    private static void reservations(CampusData d) {
        RealBookingService svc = new RealBookingService(d);
        LocalDateTime now = d.now();
        LocalDate today = now.toLocalDate();
        boolean sameDay = now.getHour() < 16;
        int h = sameDay ? Math.max(9, Math.min(15, now.getHour())) : 9;
        LocalDateTime base = (sameDay ? today : today.plusDays(1)).atTime(h, 0);
        seedAt(d, svc, "u1", "s201", base, 2, "Algorithms study group", null);
        seedAt(d, svc, "u3", "proj", base.plusHours(1), 2, "Tutorial session", null);
        seedAt(d, svc, "u1", "pod1", base.plusHours(3), 2, "Capstone sync", null);
        seed(d, svc, "u2", "s102", 2, 15, 1, "Project meeting", null);
        seed(d, svc, "u3", "elab", 2, 10, 3, "Lab session preparation", null);
        seed(d, svc, "u3", "mre1", 1, 14, 2, "Club planning meeting", null);
        seed(d, svc, "u1", "chem", 3, 10, 2, "Titration practice", null);
        seed(d, svc, "u1", "cam", 4, 12, 3, "Documentary shoot", null);
        Reservation lecture = seed(d, svc, "u4", "sem", 2, 10, 3, "Guest lecture", null);
        lecture.requestChange(lecture.start.plusHours(1), lecture.end.plusHours(1));
        seed(d, svc, "u1", "s101", -1, 9, 2, "Group work", "checkin");
        seed(d, svc, "u4", "s201", -1, 10, 2, "Office hours", "checkin");
        seed(d, svc, "u3", "pod1", -1, 14, 2, "Tutorial", "checkin");
        seed(d, svc, "u2", "s101", -1, 15, 1, "Thesis reading", null);
        seed(d, svc, "u2", "s101", -1, 12, 1, "Revision", "cancel");
        seed(d, svc, "u2", "s201", 1, 16, 1, "Reading", "cancel");
        seed(d, svc, "u2", "pod1", 2, 11, 1, "Team call", "cancel");
        seed(d, svc, "u1", "s201", 4, 12, 1, "Quiet study", "cancel");
        d.waitlist.add(new WaitlistEntry(d.nextId("W"), "u1", "s102", today.plusDays(2).atTime(15, 0), today.plusDays(2).atTime(16, 0), now.minusHours(3)));
        d.externalEvents.add(new CalendarEvent("u1", "CS301 Lecture", today.plusDays(1).atTime(8, 30), today.plusDays(1).atTime(10, 0), "IMPORTED"));
        d.notify("u1", "Your Chemistry Lab request is waiting for a safety review.");
    }
}
