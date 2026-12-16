package campus.patterns.template;

import campus.data.CampusData;
import campus.model.Reservation;
import campus.model.User;
import campus.patterns.composite.ResourceComponent.Resource;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public abstract class ReportTemplate {
    public final Map<String, Object> generate(CampusData data) {
        List<List<Object>> rows = collectRows(data);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("title", title());
        report.put("columns", columns());
        report.put("rows", rows);
        report.put("summary", summarize(rows));
        return report;
    }

    protected abstract String title();

    protected abstract List<String> columns();

    protected abstract List<List<Object>> collectRows(CampusData data);

    protected abstract String summarize(List<List<Object>> rows);

    public static class UtilizationReport extends ReportTemplate {
        protected String title() { return "Resource utilization (next 7 days)"; }

        protected List<String> columns() {
            return List.of("Resource", "Building", "Bookings", "Booked hours", "Utilization", "No-shows");
        }

        protected List<List<Object>> collectRows(CampusData d) {
            LocalDateTime from = d.now().toLocalDate().atStartOfDay();
            LocalDateTime to = from.plusDays(7);
            List<List<Object>> rows = new ArrayList<>();
            for (Resource res : d.root.leaves()) {
                long minutes = 0;
                int count = 0, noShows = 0;
                for (Reservation r : d.reservations) {
                    String s = r.state().name();
                    boolean counted = s.equals("CONFIRMED") || s.equals("CHANGE_PENDING") || s.equals("CHECKED_IN") || s.equals("NO_SHOW");
                    if (!r.resourceId.equals(res.id) || !counted || !r.overlaps(from, to)) {
                        continue;
                    }
                    count++;
                    if (s.equals("NO_SHOW")) {
                        noShows++;
                    }
                    minutes += Duration.between(r.start.isBefore(from) ? from : r.start, r.end.isAfter(to) ? to : r.end).toMinutes();
                }
                double available = (res.closeHour - res.openHour) * 60.0 * 7;
                rows.add(new ArrayList<>(List.of(res.name, res.building, count,
                        Math.round(minutes / 6.0) / 10.0, Math.round(minutes * 1000 / available) / 10.0 + "%", noShows)));
            }
            rows.sort((a, b) -> Double.compare(Double.parseDouble(((String) b.get(4)).replace("%", "")),
                    Double.parseDouble(((String) a.get(4)).replace("%", ""))));
            return rows;
        }

        protected String summarize(List<List<Object>> rows) {
            if (rows.isEmpty()) {
                return "No resources in the catalog.";
            }
            double avg = rows.stream().mapToDouble(r -> Double.parseDouble(((String) r.get(4)).replace("%", ""))).average().orElse(0);
            return "Busiest: " + rows.get(0).get(0) + " (" + rows.get(0).get(4) + "). Average utilization: " + Math.round(avg * 10) / 10.0 + "%.";
        }
    }

    public static class CancellationReport extends ReportTemplate {
        private int frequent;

        protected String title() { return "Cancellations by user"; }

        protected List<String> columns() {
            return List.of("User", "Role", "Reservations", "Cancelled", "Cancel rate", "Flag");
        }

        protected List<List<Object>> collectRows(CampusData d) {
            frequent = 0;
            List<List<Object>> rows = new ArrayList<>();
            for (User u : d.users.values()) {
                int total = 0, cancelled = 0;
                for (Reservation r : d.reservations) {
                    if (r.userId.equals(u.id)) {
                        total++;
                        if (r.state().name().equals("CANCELLED")) {
                            cancelled++;
                        }
                    }
                }
                if (total == 0) {
                    continue;
                }
                boolean flag = cancelled >= 2;
                if (flag) {
                    frequent++;
                }
                rows.add(new ArrayList<>(List.of(u.name, u.role.label, total, cancelled,
                        Math.round(cancelled * 1000.0 / total) / 10.0 + "%", flag ? "Frequent cancellations" : "")));
            }
            rows.sort((a, b) -> Integer.compare((int) b.get(3), (int) a.get(3)));
            return rows;
        }

        protected String summarize(List<List<Object>> rows) {
            return frequent + " user(s) flagged for frequent cancellations (2 or more).";
        }
    }
}
