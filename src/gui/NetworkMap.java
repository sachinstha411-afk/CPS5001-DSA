package gui;

import model.Allocation;
import allocation.AllocationEngine;
import model.DistributionCentre;
import inventory.Inventory;
import model.Location;
import model.Road;
import network.RoadNetwork;
import model.Store;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;

public class NetworkMap extends JPanel {
    private static final Color TEXT = new Color(45, 45, 55);
    private static final Color CENTRE = new Color(160, 40, 25);
    private static final Color SHIPMENT = new Color(0, 172, 200, 80);
    private static final Color OK = new Color(40, 170, 90);
    private static final Color WARN = new Color(245, 130, 20);
    private static final Color BAD = new Color(215, 50, 45);
    private static final int MARGIN = 30;

    private static final Color ROAD = new Color(225, 205, 195);
    private static final Color ROUTE = new Color(140, 70, 190);

    private Inventory inventory;
    private AllocationEngine engine;
    private RoadNetwork roads;
    private List<String> route = new ArrayList<>();

    public void setRoads(RoadNetwork roads) {
        this.roads = roads;
        repaint();
    }

    public void setRoute(List<String> route) {
        this.route = route;
        repaint();
    }

    private Location find(String id) {
        Location location = inventory.getCentre(id);
        return location != null ? location : inventory.getStore(id);
    }

    public NetworkMap() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(520, 480));
        setToolTipText("");
    }

    public void setSource(Inventory inventory, AllocationEngine engine) {
        this.inventory = inventory;
        this.engine = engine;
        repaint();
    }

    private double scale() {
        return Math.max(1, Math.min(getWidth() - 2 * MARGIN, getHeight() - 2 * MARGIN - 60)) / 100.0;
    }

    private int px(Location location) {
        return MARGIN + (int) Math.round(location.getX() * scale());
    }

    private int py(Location location) {
        return 46 + (int) Math.round(location.getY() * scale());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Font base = getFont();
        g2.setFont(base.deriveFont(Font.BOLD, 14f));
        g2.setColor(TEXT);
        g2.drawString("Distribution network (hover for details)", 14, 24);
        if (inventory == null) {
            g2.dispose();
            return;
        }
        int size = (int) (100 * scale());
        g2.setColor(new Color(253, 248, 244));
        g2.fillRoundRect(MARGIN - 10, 36, size + 20, size + 20, 16, 16);
        if (roads != null) {
            g2.setColor(ROAD);
            g2.setStroke(new BasicStroke(1.2f));
            for (Map.Entry<String, List<Road>> entry : roads.getAdjacency().entrySet()) {
                Location from = find(entry.getKey());
                for (Road road : entry.getValue()) {
                    Location to = find(road.getTo());
                    if (from != null && to != null && entry.getKey().compareTo(road.getTo()) < 0) {
                        g2.drawLine(px(from), py(from), px(to), py(to));
                    }
                }
            }
        }
        List<Allocation> allocations = engine.getAllocations();
        g2.setStroke(new BasicStroke(1.4f));
        g2.setColor(SHIPMENT);
        for (int i = Math.max(0, allocations.size() - 150); i < allocations.size(); i++) {
            Allocation a = allocations.get(i);
            DistributionCentre centre = inventory.getCentre(a.getCentreId());
            Store store = inventory.getStore(a.getStoreId());
            if (centre != null && store != null) {
                g2.drawLine(px(centre), py(centre), px(store), py(store));
            }
        }
        if (route.size() > 1) {
            g2.setColor(ROUTE);
            g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 1; i < route.size(); i++) {
                Location a = find(route.get(i - 1));
                Location b = find(route.get(i));
                if (a != null && b != null) {
                    g2.drawLine(px(a), py(a), px(b), py(b));
                }
            }
        }
        g2.setStroke(new BasicStroke(1f));
        for (Store store : inventory.getStores()) {
            int below = inventory.findStoreProductsBelowReorderLevel(store.getId()).size();
            g2.setColor(below <= 10 ? OK : below <= 50 ? WARN : BAD);
            g2.fillOval(px(store) - 6, py(store) - 6, 12, 12);
            g2.setColor(Color.WHITE);
            g2.drawOval(px(store) - 6, py(store) - 6, 12, 12);
        }
        g2.setFont(base.deriveFont(Font.BOLD, 11f));
        for (DistributionCentre centre : inventory.getCentres()) {
            g2.setColor(CENTRE);
            g2.fillRoundRect(px(centre) - 9, py(centre) - 9, 18, 18, 5, 5);
            g2.drawString(centre.getId(), px(centre) + 12, py(centre) + 4);
        }
        int ly = 36 + size + 40;
        g2.setFont(base.deriveFont(12f));
        int lx = MARGIN;
        lx = legend(g2, lx, ly, CENTRE, "Distribution centre", true);
        lx = legend(g2, lx, ly, OK, "Store OK", false);
        lx = legend(g2, lx, ly, WARN, "11-50 products low", false);
        lx = legend(g2, lx, ly, BAD, "51+ products low", false);
        g2.setColor(new Color(0, 172, 200));
        g2.drawLine(lx, ly - 4, lx + 20, ly - 4);
        g2.setColor(TEXT);
        g2.drawString("Shipments", lx + 26, ly);
        lx += 40 + g2.getFontMetrics().stringWidth("Shipments");
        g2.setColor(ROUTE);
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(lx, ly - 4, lx + 20, ly - 4);
        g2.setColor(TEXT);
        g2.drawString("Route", lx + 26, ly);
        g2.dispose();
    }

    private int legend(Graphics2D g2, int x, int y, Color color, String text, boolean square) {
        g2.setColor(color);
        if (square) {
            g2.fillRoundRect(x, y - 11, 12, 12, 4, 4);
        } else {
            g2.fillOval(x, y - 11, 12, 12);
        }
        g2.setColor(TEXT);
        g2.drawString(text, x + 17, y);
        return x + 30 + g2.getFontMetrics().stringWidth(text);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        if (inventory == null) {
            return null;
        }
        for (DistributionCentre centre : inventory.getCentres()) {
            if (Math.abs(px(centre) - event.getX()) <= 10 && Math.abs(py(centre) - event.getY()) <= 10) {
                long units = 0;
                for (int q : centre.getStockView().values()) {
                    units += q;
                }
                return "<html><b>" + centre + "</b><br>" + centre.getStockView().size() + " products held<br>"
                        + String.format("%,d", units) + " units in stock</html>";
            }
        }
        for (Store store : inventory.getStores()) {
            if (Math.abs(px(store) - event.getX()) <= 7 && Math.abs(py(store) - event.getY()) <= 7) {
                int below = inventory.findStoreProductsBelowReorderLevel(store.getId()).size();
                return "<html><b>" + store + "</b> (" + store.getRegion() + ")<br>" + below + " products below reorder level</html>";
            }
        }
        return null;
    }
}
