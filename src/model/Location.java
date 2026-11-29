package model;

import java.util.HashMap;
import java.util.Map;

public abstract class Location {
    private final String id;
    private final String name;
    private final double x;
    private final double y;
    private final Map<String, Integer> stock = new HashMap<>();

    protected Location(String id, String name, double x, double y) {
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public double getX() { return x; }
    public double getY() { return y; }

    public int getStock(String productCode) {
        return stock.getOrDefault(productCode, 0);
    }

    public void setStock(String productCode, int quantity) {
        if (quantity <= 0) {
            stock.remove(productCode);
        } else {
            stock.put(productCode, quantity);
        }
    }

    public Map<String, Integer> getStockView() {
        return new HashMap<>(stock);
    }

    public double distanceTo(Location other) {
        double dx = x - other.x;
        double dy = y - other.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    @Override
    public String toString() {
        return id + " " + name;
    }
}
