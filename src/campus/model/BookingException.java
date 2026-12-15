package campus.model;

public class BookingException extends RuntimeException {
    public final boolean conflict;

    public BookingException(String message) {
        this(message, false);
    }

    public BookingException(String message, boolean conflict) {
        super(message);
        this.conflict = conflict;
    }
}
