package model;

import java.util.HashMap;
import java.util.Map;

public class Store extends Location {
    private final String region;
    private final Map<String, Integer> reorderLevels = new HashMap<>();
    private int defaultReorderLevel = 20;

    public Store(String id, String name, String region, double x, double y) {
        super(id, name, x, y);
        this.region = region;
    }

    public String getRegion() { return region; }

    public int getReorderLevel(String productCode) {
        return reorderLevels.getOrDefault(productCode, defaultReorderLevel);
    }

    public void setReorderLevel(String productCode, int level) {
        reorderLevels.put(productCode, level);
    }

    public void setDefaultReorderLevel(int level) {
        defaultReorderLevel = level;
    }

    public Map<String, Integer> getReorderLevels() {
        return reorderLevels;
    }
}
