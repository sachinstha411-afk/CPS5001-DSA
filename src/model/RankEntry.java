package model;

public class RankEntry {
    private final String key;
    private final double value;
    private final String detail;

    public RankEntry(String key, double value, String detail) {
        this.key = key;
        this.value = value;
        this.detail = detail;
    }

    public RankEntry(String key, double value) {
        this(key, value, "");
    }

    public String getKey() { return key; }
    public double getValue() { return value; }
    public String getDetail() { return detail; }

    @Override
    public String toString() {
        return String.format("%-8s %10.2f  %s", key, value, detail);
    }
}
