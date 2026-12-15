package campus.model;

import java.util.LinkedHashSet;
import java.util.Set;

public class User {
    public final String id, username, password, name;
    public final Role role;
    public final boolean safetyOfficer;
    public final Set<String> trainings = new LinkedHashSet<>();

    public User(String id, String username, String name, Role role, boolean safetyOfficer, String... trainings) {
        this.id = id;
        this.username = username;
        this.password = "1234";
        this.name = name;
        this.role = role;
        this.safetyOfficer = safetyOfficer;
        this.trainings.addAll(Set.of(trainings));
    }
}
