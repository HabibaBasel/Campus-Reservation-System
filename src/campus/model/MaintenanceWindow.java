package campus.model;

import java.time.LocalDateTime;

public record MaintenanceWindow(LocalDateTime start, LocalDateTime end, String reason) {
}
