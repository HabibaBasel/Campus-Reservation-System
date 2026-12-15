package campus.model;

import java.time.LocalDateTime;

public class WaitlistEntry {
    public final String id, userId, resourceId;
    public final LocalDateTime start, end, joinedAt;
    public boolean notified;
    public LocalDateTime holdUntil;

    public WaitlistEntry(String id, String userId, String resourceId, LocalDateTime start, LocalDateTime end, LocalDateTime joinedAt) {
        this.id = id;
        this.userId = userId;
        this.resourceId = resourceId;
        this.start = start;
        this.end = end;
        this.joinedAt = joinedAt;
    }
}
