package campus.patterns.adapter;

import campus.model.CalendarEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public interface CalendarProvider {
    String export(List<CalendarEvent> events);

    List<CalendarEvent> importEvents(String payload, String userId);

    class IcsVendorCalendar {
        public String serialize(List<Map<String, String>> items) {
            StringBuilder sb = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Campus Mock//EN\r\n");
            for (Map<String, String> item : items) {
                sb.append("BEGIN:VEVENT\r\n");
                item.forEach((k, v) -> sb.append(k).append(':').append(v).append("\r\n"));
                sb.append("END:VEVENT\r\n");
            }
            return sb.append("END:VCALENDAR\r\n").toString();
        }

        public List<Map<String, String>> parse(String ics) {
            List<Map<String, String>> out = new ArrayList<>();
            Map<String, String> current = null;
            for (String raw : ics.split("\\r?\\n")) {
                String line = raw.trim();
                if (line.equals("BEGIN:VEVENT")) {
                    current = new LinkedHashMap<>();
                } else if (line.equals("END:VEVENT") && current != null) {
                    out.add(current);
                    current = null;
                } else if (current != null && line.contains(":")) {
                    int i = line.indexOf(':');
                    current.put(line.substring(0, i), line.substring(i + 1));
                }
            }
            return out;
        }
    }

    class IcsAdapter implements CalendarProvider {
        private static final DateTimeFormatter ICS = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
        private final IcsVendorCalendar vendor = new IcsVendorCalendar();

        public String export(List<CalendarEvent> events) {
            List<Map<String, String>> items = new ArrayList<>();
            for (CalendarEvent e : events) {
                Map<String, String> m = new LinkedHashMap<>();
                m.put("DTSTART", e.start().format(ICS));
                m.put("DTEND", e.end().format(ICS));
                m.put("SUMMARY", e.title());
                items.add(m);
            }
            return vendor.serialize(items);
        }

        public List<CalendarEvent> importEvents(String payload, String userId) {
            List<CalendarEvent> events = new ArrayList<>();
            for (Map<String, String> m : vendor.parse(payload)) {
                try {
                    events.add(new CalendarEvent(userId, m.getOrDefault("SUMMARY", "Busy"),
                            LocalDateTime.parse(m.get("DTSTART"), ICS), LocalDateTime.parse(m.get("DTEND"), ICS), "IMPORTED"));
                } catch (RuntimeException ignored) {
                }
            }
            return events;
        }
    }
}
