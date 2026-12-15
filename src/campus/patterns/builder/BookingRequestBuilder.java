package campus.patterns.builder;

import campus.model.BookingException;
import campus.model.BookingRequest;
import campus.model.User;
import campus.patterns.composite.ResourceComponent.Resource;
import java.time.LocalDateTime;

public class BookingRequestBuilder {
    private User user;
    private Resource resource;
    private LocalDateTime start, end;
    private String purpose = "";
    private int attendees = 1;

    public static BookingRequestBuilder forUser(User user) {
        BookingRequestBuilder b = new BookingRequestBuilder();
        b.user = user;
        return b;
    }

    public BookingRequestBuilder resource(Resource resource) {
        this.resource = resource;
        return this;
    }

    public BookingRequestBuilder from(LocalDateTime start) {
        this.start = start;
        return this;
    }

    public BookingRequestBuilder to(LocalDateTime end) {
        this.end = end;
        return this;
    }

    public BookingRequestBuilder purpose(String purpose) {
        this.purpose = purpose == null ? "" : purpose.trim();
        return this;
    }

    public BookingRequestBuilder attendees(int attendees) {
        this.attendees = attendees;
        return this;
    }

    public BookingRequest build() {
        if (user == null || resource == null || start == null || end == null) {
            throw new BookingException("Resource, date and time are required");
        }
        if (attendees < 1) {
            throw new BookingException("At least one attendee is required");
        }
        if (attendees > resource.capacity) {
            throw new BookingException(resource.name + " holds at most " + resource.capacity);
        }
        return new BookingRequest(user, resource, start, end, purpose.isEmpty() ? "Reservation" : purpose, attendees);
    }
}
