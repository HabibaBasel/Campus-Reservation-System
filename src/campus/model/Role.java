package campus.model;

public enum Role {
    STUDENT("Student", 3, 5, 7),
    TA("Teaching Assistant", 4, 6, 14),
    FACULTY("Faculty", 8, 8, 30),
    STAFF("Staff", 6, 6, 14),
    ADMIN("Administrator", 24, 20, 90);

    public final String label;
    public final int maxHours;
    public final int maxActive;
    public final int maxAdvanceDays;

    Role(String label, int maxHours, int maxActive, int maxAdvanceDays) {
        this.label = label;
        this.maxHours = maxHours;
        this.maxActive = maxActive;
        this.maxAdvanceDays = maxAdvanceDays;
    }
}
