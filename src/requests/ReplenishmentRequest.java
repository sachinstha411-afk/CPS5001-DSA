package requests;

public class ReplenishmentRequest {
    private final int id;
    private final String storeId;
    private final String productCode;
    private final int quantityRequired;
    private int currentStock;
    private int priority;
    private final long createdAt;
    private double expectedDailyDemand;
    private final int deadlineDay;
    private int quantityAllocated;
    private RequestStatus status = RequestStatus.PENDING;
    private double score;

    public ReplenishmentRequest(int id, String storeId, String productCode, int quantityRequired, int currentStock,
                                int priority, long createdAt, double expectedDailyDemand, int deadlineDay) {
        if (quantityRequired <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        if (priority < 1 || priority > 5) {
            throw new IllegalArgumentException("Priority must be between 1 and 5");
        }
        this.id = id;
        this.storeId = storeId;
        this.productCode = productCode;
        this.quantityRequired = quantityRequired;
        this.currentStock = currentStock;
        this.priority = priority;
        this.createdAt = createdAt;
        this.expectedDailyDemand = expectedDailyDemand;
        this.deadlineDay = deadlineDay;
    }

    public void computeScore(int currentDay) {
        double priorityPart = priority / 5.0;
        int daysLeft = Math.max(0, deadlineDay - currentDay);
        double deadlinePart = 1.0 / (1 + daysLeft);
        double daysOfCover = currentStock / Math.max(0.1, expectedDailyDemand);
        double coverPart = 1.0 / (1 + daysOfCover);
        double demandPart = expectedDailyDemand / (expectedDailyDemand + 20);
        score = 40 * priorityPart + 25 * deadlinePart + 25 * coverPart + 10 * demandPart;
    }

    public void allocate(int quantity) {
        quantityAllocated += quantity;
        currentStock += quantity;
        if (quantityAllocated >= quantityRequired) {
            status = RequestStatus.FULFILLED;
        } else if (quantityAllocated > 0) {
            status = RequestStatus.PARTIALLY_FULFILLED;
        }
    }

    public int getRemaining() { return quantityRequired - quantityAllocated; }

    public boolean isOpen() {
        return status == RequestStatus.PENDING || status == RequestStatus.PARTIALLY_FULFILLED;
    }

    public int getId() { return id; }
    public String getStoreId() { return storeId; }
    public String getProductCode() { return productCode; }
    public int getQuantityRequired() { return quantityRequired; }
    public int getCurrentStock() { return currentStock; }
    public int getPriority() { return priority; }
    public long getCreatedAt() { return createdAt; }
    public double getExpectedDailyDemand() { return expectedDailyDemand; }
    public int getDeadlineDay() { return deadlineDay; }
    public int getQuantityAllocated() { return quantityAllocated; }
    public RequestStatus getStatus() { return status; }
    public double getScore() { return score; }

    public void setPriority(int priority) {
        if (priority < 1 || priority > 5) {
            throw new IllegalArgumentException("Priority must be between 1 and 5");
        }
        this.priority = priority;
    }

    public void setExpectedDailyDemand(double expectedDailyDemand) { this.expectedDailyDemand = expectedDailyDemand; }
    public void setCurrentStock(int currentStock) { this.currentStock = currentStock; }
    public void setStatus(RequestStatus status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("#%d %s %s need=%d got=%d stock=%d prio=%d demand=%.1f/day deadline=day %d score=%.1f %s",
                id, storeId, productCode, quantityRequired, quantityAllocated, currentStock, priority,
                expectedDailyDemand, deadlineDay, score, status);
    }
}
