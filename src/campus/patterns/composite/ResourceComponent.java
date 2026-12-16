package campus.patterns.composite;

import campus.model.MaintenanceWindow;
import campus.model.Role;
import campus.model.ResourceType;
import campus.patterns.strategy.ApprovalStrategy;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class ResourceComponent {
    public final String id;
    public String name;

    protected ResourceComponent(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public abstract List<Resource> leaves();

    public abstract int totalCapacity();

    public abstract Map<String, Object> toTree();

    public void add(ResourceComponent child) {
        throw new UnsupportedOperationException(name + " cannot contain children");
    }

    public ResourceComponent find(String targetId) {
        return id.equals(targetId) ? this : null;
    }

    public static class Group extends ResourceComponent {
        public final String kind;
        private final List<ResourceComponent> children = new ArrayList<>();

        public Group(String id, String name, String kind) {
            super(id, name);
            this.kind = kind;
        }

        @Override
        public void add(ResourceComponent child) {
            children.add(child);
            if (child instanceof Resource r) {
                r.building = name;
            }
        }

        public List<ResourceComponent> children() {
            return children;
        }

        public void rename(String newName) {
            name = newName;
            for (Resource r : leaves()) {
                r.building = newName;
            }
        }

        @Override
        public List<Resource> leaves() {
            List<Resource> all = new ArrayList<>();
            for (ResourceComponent c : children) {
                all.addAll(c.leaves());
            }
            return all;
        }

        @Override
        public int totalCapacity() {
            int sum = 0;
            for (ResourceComponent c : children) {
                sum += c.totalCapacity();
            }
            return sum;
        }

        @Override
        public ResourceComponent find(String targetId) {
            if (id.equals(targetId)) {
                return this;
            }
            for (ResourceComponent c : children) {
                ResourceComponent hit = c.find(targetId);
                if (hit != null) {
                    return hit;
                }
            }
            return null;
        }

        @Override
        public Map<String, Object> toTree() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("kind", kind);
            m.put("leaf", false);
            m.put("capacity", totalCapacity());
            List<Map<String, Object>> kids = new ArrayList<>();
            for (ResourceComponent c : children) {
                kids.add(c.toTree());
            }
            m.put("children", kids);
            return m;
        }
    }

    public static class Resource extends ResourceComponent {
        public ResourceType type;
        public int capacity;
        public List<String> features = new ArrayList<>();
        public boolean accessible;
        public String owner = "";
        public String building = "";
        public String requiredTraining;
        public int openHour = 8, closeHour = 20;
        public int checkInOpens = 15, noShowGrace = 15;
        public boolean calendarSync = true;
        public final Set<Role> allowedRoles = EnumSet.allOf(Role.class);
        public ApprovalStrategy approval = new ApprovalStrategy.Immediate();
        public final List<MaintenanceWindow> maintenance = new ArrayList<>();

        public Resource(String id, String name) {
            super(id, name);
        }

        @Override
        public List<Resource> leaves() {
            return List.of(this);
        }

        @Override
        public int totalCapacity() {
            return capacity;
        }

        @Override
        public Map<String, Object> toTree() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("kind", type.label);
            m.put("leaf", true);
            m.put("capacity", capacity);
            return m;
        }
    }
}
