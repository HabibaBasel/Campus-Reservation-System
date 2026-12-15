package campus.model;

import java.time.LocalDateTime;

public class Notification {
    public final String id, userId, message;
    public final LocalDateTime time;
    public boolean read;

    public Notification(String id, String userId, String message, LocalDateTime time) {
        this.id = id;
        this.userId = userId;
        this.message = message;
        this.time = time;
    }
}
