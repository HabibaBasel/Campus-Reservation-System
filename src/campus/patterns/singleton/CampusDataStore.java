package campus.patterns.singleton;

import campus.data.CampusData;
import campus.data.SeedData;

public final class CampusDataStore {
    private static CampusDataStore instance;
    private final CampusData data;

    private CampusDataStore() {
        data = SeedData.create();
    }

    public static synchronized CampusDataStore getInstance() {
        if (instance == null) {
            instance = new CampusDataStore();
        }
        return instance;
    }

    public CampusData data() {
        return data;
    }
}
