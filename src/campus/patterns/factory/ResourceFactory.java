package campus.patterns.factory;

import campus.model.ResourceType;
import campus.model.Role;
import campus.patterns.composite.ResourceComponent.Resource;
import campus.patterns.strategy.ApprovalStrategy;
import java.util.List;
import java.util.Set;

public abstract class ResourceFactory {
    public final Resource create(String id, String name, int capacity, List<String> features, boolean accessible,
                                 String owner, int open, int close, String training, Set<Role> roles) {
        Resource r = createResource(id, name, capacity);
        r.features.addAll(features);
        r.accessible = accessible;
        r.owner = owner;
        r.openHour = open;
        r.closeHour = close;
        if (training != null && !training.isBlank()) {
            r.requiredTraining = training;
        }
        if (roles != null && !roles.isEmpty()) {
            r.allowedRoles.clear();
            r.allowedRoles.addAll(roles);
        }
        return r;
    }

    protected abstract Resource createResource(String id, String name, int capacity);

    public static ResourceFactory forType(ResourceType type) {
        return switch (type) {
            case ROOM -> new RoomFactory();
            case LAB -> new LabFactory();
            case MEETING -> new MeetingSpaceFactory();
            case EQUIPMENT -> new EquipmentFactory();
        };
    }

    public static class RoomFactory extends ResourceFactory {
        protected Resource createResource(String id, String name, int capacity) {
            Resource r = new Resource(id, name);
            r.type = ResourceType.ROOM;
            r.capacity = capacity;
            return r;
        }
    }

    public static class LabFactory extends ResourceFactory {
        protected Resource createResource(String id, String name, int capacity) {
            Resource r = new Resource(id, name);
            r.type = ResourceType.LAB;
            r.capacity = capacity;
            r.requiredTraining = "lab-safety";
            r.approval = new ApprovalStrategy.SafetyReview();
            r.allowedRoles.remove(Role.STAFF);
            r.checkInOpens = 10;
            r.noShowGrace = 10;
            return r;
        }
    }

    public static class MeetingSpaceFactory extends ResourceFactory {
        protected Resource createResource(String id, String name, int capacity) {
            Resource r = new Resource(id, name);
            r.type = ResourceType.MEETING;
            r.capacity = capacity;
            r.approval = new ApprovalStrategy.AdminApproval();
            r.allowedRoles.remove(Role.STUDENT);
            r.noShowGrace = 20;
            return r;
        }
    }

    public static class EquipmentFactory extends ResourceFactory {
        protected Resource createResource(String id, String name, int capacity) {
            Resource r = new Resource(id, name);
            r.type = ResourceType.EQUIPMENT;
            r.capacity = capacity;
            r.checkInOpens = 30;
            r.noShowGrace = 30;
            r.calendarSync = false;
            return r;
        }
    }
}
