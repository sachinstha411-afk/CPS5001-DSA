package model;

public class SalesRecord {
    private final String storeId;
    private final String productCode;
    private final int day;
    private final int quantitySold;
    private final int unmetDemand;

    public SalesRecord(String storeId, String productCode, int day, int quantitySold, int unmetDemand) {
        this.storeId = storeId;
        this.productCode = productCode;
        this.day = day;
        this.quantitySold = quantitySold;
        this.unmetDemand = unmetDemand;
    }

    public String getStoreId() { return storeId; }
    public String getProductCode() { return productCode; }
    public int getDay() { return day; }
    public int getQuantitySold() { return quantitySold; }
    public int getUnmetDemand() { return unmetDemand; }
}
