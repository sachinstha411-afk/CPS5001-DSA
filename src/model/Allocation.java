package model;

public class Allocation {
    private final int requestId;
    private final String storeId;
    private final String centreId;
    private final String productCode;
    private final int quantity;
    private final int day;

    public Allocation(int requestId, String storeId, String centreId, String productCode, int quantity, int day) {
        this.requestId = requestId;
        this.storeId = storeId;
        this.centreId = centreId;
        this.productCode = productCode;
        this.quantity = quantity;
        this.day = day;
    }

    public int getRequestId() { return requestId; }
    public String getStoreId() { return storeId; }
    public String getCentreId() { return centreId; }
    public String getProductCode() { return productCode; }
    public int getQuantity() { return quantity; }
    public int getDay() { return day; }

    @Override
    public String toString() {
        return "Day " + day + ": " + quantity + " x " + productCode + " from " + centreId + " to " + storeId
                + " (request #" + requestId + ")";
    }
}
