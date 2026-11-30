package model;

public class Road {
    private final String to;
    private final double length;

    public Road(String to, double length) {
        this.to = to;
        this.length = length;
    }

    public String getTo() { return to; }
    public double getLength() { return length; }
}
