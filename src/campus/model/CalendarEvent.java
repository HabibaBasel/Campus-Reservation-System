package campus.model;

import java.time.LocalDateTime;

public record CalendarEvent(String userId, String title, LocalDateTime start, LocalDateTime end, String source) {
}
