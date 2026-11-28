package model;

public class Product {
    private final String code;
    private final String name;
    private final String category;
    private final String supplierId;
    private final double unitPrice;
    private boolean available = true;

    public Product(String code, String name, String category, String supplierId, double unitPrice) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.supplierId = supplierId;
        this.unitPrice = unitPrice;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getSupplierId() { return supplierId; }
    public double getUnitPrice() { return unitPrice; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    @Override
    public String toString() {
        return code + " " + name + " [" + category + "]" + (available ? "" : " (UNAVAILABLE)");
    }
}
