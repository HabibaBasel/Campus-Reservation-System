package campus.model;

import campus.patterns.composite.ResourceComponent.Resource;
import java.time.LocalDateTime;

public record BookingRequest(User user, Resource resource, LocalDateTime start, LocalDateTime end,
                             String purpose, int attendees) {
}
