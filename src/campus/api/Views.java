package campus.api;

import campus.data.CampusData;
import campus.model.*;
import campus.patterns.composite.ResourceComponent.Resource;
import java.time.LocalDate;
import java.util.*;

public final class Views {
    private Views() {
    }

    public static Map<String, Object> user(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.id);
        m.put("username", u.username);
        m.put("name", u.name);
        m.put("role", u.role.name());
        m.put("roleLabel", u.role.label);
        m.put("safetyOfficer", u.safetyOfficer);
        m.put("trainings", u.trainings);
        m.put("maxHours", u.role.maxHours);
        m.put("maxActive", u.role.maxActive);
        return m;
    }

    public static Map<String, Object> resource(Resource r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id);
        m.put("name", r.name);
        m.put("type", r.type.name());
        m.put("typeLabel", r.type.label);
        m.put("building", r.building);
        m.put("capacity", r.capacity);
        m.put("features", r.features);
        m.put("accessible", r.accessible);
        m.put("owner", r.owner);
        m.put("open", r.openHour);
        m.put("close", r.closeHour);
        m.put("training", r.requiredTraining);
        m.put("approval", r.approval.name());
        m.put("approvalKey", r.approval instanceof campus.patterns.strategy.ApprovalStrategy.SafetyReview ? "SAFETY"
                : r.approval instanceof campus.patterns.strategy.ApprovalStrategy.AdminApproval ? "ADMIN" : "IMMEDIATE");
        m.put("roles", r.allowedRoles.stream().map(x -> x.name()).toList());
        m.put("roleLabels", r.allowedRoles.stream().map(x -> x.label).toList());
        m.put("checkInOpens", r.checkInOpens);
        m.put("noShowGrace", r.noShowGrace);
        m.put("calendarSync", r.calendarSync);
        List<Map<String, Object>> maint = new ArrayList<>();
        for (MaintenanceWindow w : r.maintenance) {
            maint.add(Map.of("start", w.start(), "end", w.end(), "reason", w.reason()));
        }
        m.put("maintenance", maint);
        return m;
    }

    public static Map<String, Object> reservation(CampusData d, Reservation r) {
        Resource res = d.resource(r.resourceId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id);
        m.put("resourceId", res.id);
        m.put("resourceName", res.name);
        m.put("building", res.building);
        m.put("checkInOpens", res.checkInOpens);
        m.put("noShowGrace", res.noShowGrace);
        m.put("userId", r.userId);
        m.put("userName", d.user(r.userId).name);
        m.put("userRole", d.user(r.userId).role.label);
        m.put("start", r.start);
        m.put("end", r.end);
        m.put("status", r.state().name());
        m.put("purpose", r.purpose);
        m.put("attendees", r.attendees);
        m.put("waitingFor", r.steps.peek());
        m.put("steps", new ArrayList<>(r.steps));
        m.put("note", r.note);
        m.put("changeStart", r.changeStart);
        m.put("changeEnd", r.changeEnd);
        m.put("checkedInAt", r.checkedInAt);
        m.put("history", r.history);
        return m;
    }

    public static Map<String, Object> waitlist(CampusData d, WaitlistEntry w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.id);
        m.put("resourceId", w.resourceId);
        m.put("resourceName", d.resource(w.resourceId).name);
        m.put("userName", d.user(w.userId).name);
        m.put("start", w.start);
        m.put("end", w.end);
        m.put("joinedAt", w.joinedAt);
        m.put("notified", w.notified);
        m.put("holdUntil", w.holdUntil);
        return m;
    }

    public static Map<String, Object> notification(Notification n) {
        return Map.of("id", n.id, "message", n.message, "time", n.time, "read", n.read);
    }

    public static List<Map<String, Object>> schedule(CampusData d, LocalDate day, User viewer) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Resource res : d.root.leaves()) {
            Map<String, Object> row = resource(res);
            List<Map<String, Object>> bookings = new ArrayList<>();
            for (Reservation r : d.reservations) {
                if (r.resourceId.equals(res.id) && r.blocksSlot() && r.overlaps(day.atStartOfDay(), day.plusDays(1).atStartOfDay())) {
                    boolean mine = r.userId.equals(viewer.id);
                    boolean named = mine || viewer.role == Role.ADMIN;
                    Map<String, Object> b = new LinkedHashMap<>();
                    b.put("id", r.id);
                    b.put("start", r.start);
                    b.put("end", r.end);
                    b.put("status", r.state().name());
                    b.put("mine", mine);
                    b.put("label", named ? d.user(r.userId).name + " - " + r.purpose : "Reserved");
                    bookings.add(b);
                }
            }
            row.put("bookings", bookings);
            rows.add(row);
        }
        return rows;
    }

    public static List<Map<String, Object>> external(CampusData d, User viewer, LocalDate day) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (CalendarEvent e : d.externalEvents) {
            if (e.userId().equals(viewer.id) && e.start().toLocalDate().equals(day)) {
                out.add(Map.of("title", e.title(), "start", e.start(), "end", e.end()));
            }
        }
        return out;
    }
}
