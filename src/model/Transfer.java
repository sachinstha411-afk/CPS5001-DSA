package model;

public class Transfer {
    private final String productCode;
    private final String fromCentre;
    private final String toCentre;
    private final int quantity;
    private final double forecastNeed;

    public Transfer(String productCode, String fromCentre, String toCentre, int quantity, double forecastNeed) {
        this.productCode = productCode;
        this.fromCentre = fromCentre;
        this.toCentre = toCentre;
        this.quantity = quantity;
        this.forecastNeed = forecastNeed;
    }

    public String getProductCode() { return productCode; }
    public String getFromCentre() { return fromCentre; }
    public String getToCentre() { return toCentre; }
    public int getQuantity() { return quantity; }
    public double getForecastNeed() { return forecastNeed; }

    @Override
    public String toString() {
        return String.format("Move %d x %s from %s to %s (forecast need at %s: %.0f)", quantity, productCode, fromCentre, toCentre, toCentre, forecastNeed);
    }
}
