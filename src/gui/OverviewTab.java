package gui;

import model.Product;
import model.RankEntry;
import network.RoadNetwork;
import structures.Sorter;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;

public class OverviewTab {
    private static final String[] NAMES = {"Distribution centres", "Stores", "Products", "Sales records analysed", "Open requests", "Units shipped"};

    final JPanel panel = Gui.page();
    private final Dashboard app;
    private final JLabel[] kpis = new JLabel[NAMES.length];
    private final NetworkMap map = new NetworkMap();
    private final BarChart centreChart = new BarChart(BarChart.CYAN, "%,.0f");
    private final BarChart categoryChart = new BarChart(BarChart.PURPLE, "%,.0f");

    public OverviewTab(Dashboard app) {
        this.app = app;
        JPanel cards = Gui.grid(1, NAMES.length);
        for (int i = 0; i < NAMES.length; i++) {
            kpis[i] = new JLabel("0");
            kpis[i].setFont(kpis[i].getFont().deriveFont(Font.BOLD, 24f));
            kpis[i].setForeground(Gui.HEADER);
            JLabel name = new JLabel(NAMES[i]);
            name.setForeground(Gui.MUTED);
            JPanel card = Gui.whitePanel();
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Gui.BORDER), new EmptyBorder(10, 14, 10, 14)));
            card.add(kpis[i], BorderLayout.CENTER);
            card.add(name, BorderLayout.SOUTH);
            cards.add(card);
        }
        panel.add(cards, BorderLayout.NORTH);

        map.setSource(app.inventory, app.engine);
        map.setRoads(app.roads);
        JComboBox<String> from = Gui.combo(app.centreIds);
        JComboBox<String> to = Gui.combo(app.storeIds);
        JPanel routeBar = Gui.flow();
        routeBar.add(new JLabel("Shortest road route (Dijkstra) from"));
        routeBar.add(from);
        routeBar.add(new JLabel("to"));
        routeBar.add(to);
        routeBar.add(Gui.button("Show route", e -> showRoute((String) from.getSelectedItem(), (String) to.getSelectedItem())));
        JPanel mapPanel = Gui.whitePanel();
        mapPanel.add(routeBar, BorderLayout.NORTH);
        mapPanel.add(map, BorderLayout.CENTER);
        JPanel right = Gui.grid(2, 1);
        right.add(Gui.card(centreChart));
        right.add(Gui.card(categoryChart));
        JPanel charts = Gui.grid(1, 2);
        charts.add(Gui.card(mapPanel));
        charts.add(right);
        panel.add(charts, BorderLayout.CENTER);
    }

    private void showRoute(String from, String to) {
        long start = System.nanoTime();
        List<String> path = app.roads.shortestPath(from, to);
        long micros = (System.nanoTime() - start) / 1000;
        map.setRoute(path);
        app.status(String.format("Route %s: %s, %.1f km by road, found by Dijkstra in %d microseconds (%d locations, %d roads)",
                from + " to " + to, RoadNetwork.pathToText(path), app.roads.roadDistance(from, to), micros,
                app.roads.getLocationCount(), app.roads.getRoadCount()));
    }

    void refresh() {
        long[] values = {app.inventory.getCentres().size(), app.inventory.getStores().size(), app.inventory.getProducts().size(),
                app.analyser.getRecordCount(), app.engine.getQueueSize(), app.unitsShipped()};
        for (int i = 0; i < values.length; i++) {
            kpis[i].setText(String.format("%,d", values[i]));
        }

        double[] centreUnits = new double[app.centreIds.size()];
        for (int i = 0; i < app.centreIds.size(); i++) {
            for (int q : app.inventory.getCentre(app.centreIds.get(i)).getStockView().values()) {
                centreUnits[i] += q;
            }
        }
        centreChart.setData("Units in stock at each distribution centre", app.centreIds, centreUnits);

        List<RankEntry> categories = new ArrayList<>();
        for (String category : app.inventory.getCategories()) {
            long sold = 0;
            for (Product p : app.inventory.findByCategory(category)) {
                sold += app.analyser.totalSold(p.getCode());
            }
            categories.add(new RankEntry(category, sold));
        }
        Sorter.mergeSort(categories, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        categoryChart.setData("Units sold per product category (last year)", categories);
        map.repaint();
    }
}
