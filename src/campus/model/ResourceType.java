package campus.model;

public enum ResourceType {
    ROOM("Study room"), LAB("Laboratory"), MEETING("Meeting space"), EQUIPMENT("Equipment");

    public final String label;

    ResourceType(String label) {
        this.label = label;
    }
}
