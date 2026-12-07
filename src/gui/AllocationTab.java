package gui;

import allocation.AllocationEngine;
import allocation.AllocationStrategy;
import model.DistributionCentre;
import allocation.FairShareStrategy;
import allocation.FirstComeFirstServedStrategy;
import allocation.GreedyPriorityStrategy;
import inventory.Inventory;
import model.Product;
import requests.ReplenishmentRequest;
import model.Store;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class AllocationTab {
    private static final String[] STORES = {"A", "B", "C", "D", "E"};
    private static final int[] STOCK = {0, 5, 40, 10, 60};
    private static final int[] QUANTITY = {200, 150, 100, 180, 120};
    private static final int[] PRIORITY = {5, 4, 2, 3, 1};
    private static final double[] DEMAND = {30, 20, 10, 25, 8};
    private static final int[] DEADLINE = {1, 2, 5, 2, 7};

    final JPanel panel = Gui.page();
    private final BarChart chart = new BarChart();
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Store", "Stock", "Requested", "Priority", "Demand/day", "Deadline", "Score", "Allocated", "% filled"}, 0);
    private final DefaultTableModel comparisonModel = new DefaultTableModel(
            new String[]{"Strategy", "Stores short within 3 days", "Priority-weighted fill", "Lowest store fill"}, 0);
    private final JSlider stockSlider = new JSlider(0, 800, 500);
    private final JLabel summary = new JLabel();
    private final JComboBox<String> strategyBox = new JComboBox<>(new String[]{
            "Fair share (our algorithm)", "Greedy by priority score", "First come, first served"});

    public AllocationTab() {
        JLabel intro = new JLabel("<html><b>Worked example from the brief:</b> one distribution centre, five stores asking for 750 units in total. "
                + "Drag the slider to change how much stock the centre has and watch the allocation change.</html>");
        stockSlider.setMajorTickSpacing(100);
        stockSlider.setMinorTickSpacing(25);
        stockSlider.setPaintTicks(true);
        stockSlider.setPaintLabels(true);
        stockSlider.setOpaque(false);
        stockSlider.addChangeListener(e -> update());
        strategyBox.addActionListener(e -> update());
        summary.setFont(summary.getFont().deriveFont(Font.BOLD, 14f));
        summary.setForeground(Gui.HEADER);
        JPanel strategyRow = Gui.flow();
        strategyRow.add(new JLabel("Allocation strategy:"));
        strategyRow.add(strategyBox);
        JPanel introRow = new JPanel(new BorderLayout(12, 0));
        introRow.setOpaque(false);
        introRow.add(intro, BorderLayout.CENTER);
        introRow.add(strategyRow, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(12, 4));
        top.setOpaque(false);
        top.add(introRow, BorderLayout.NORTH);
        top.add(stockSlider, BorderLayout.CENTER);
        top.add(summary, BorderLayout.SOUTH);
        panel.add(top, BorderLayout.NORTH);

        JScrollPane tableScroll = new JScrollPane(Gui.table(tableModel));
        tableScroll.setPreferredSize(new Dimension(500, 150));
        JScrollPane comparisonScroll = new JScrollPane(Gui.table(comparisonModel));
        comparisonScroll.setPreferredSize(new Dimension(500, 135));
        comparisonScroll.setBorder(BorderFactory.createTitledBorder("Strategy comparison at this stock level"));
        JPanel tables = new JPanel(new BorderLayout(0, 8));
        tables.setOpaque(false);
        tables.add(tableScroll, BorderLayout.NORTH);
        tables.add(comparisonScroll, BorderLayout.CENTER);
        JEditorPane explanation = new JEditorPane("text/html", "<html><body style='font-family:sans-serif; font-size:11px'>"
                + "<b>How the allocation works</b><br><br>"
                + "<b>1. Priority score</b> for every request: 40% priority + 25% deadline closeness + 25% low days-of-cover + 10% demand.<br><br>"
                + "<b>2. Enough stock?</b> If total stock covers all requests, everyone gets everything.<br><br>"
                + "<b>3. Phase 1, critical cover:</b> in score order, each store gets enough for 3 days of expected demand, "
                + "so the stores about to run out are protected first.<br><br>"
                + "<b>4. Phase 2, weighted fair share:</b> the rest is split in proportion to score x historical demand, "
                + "capped at what each store still needs, repeating until stock runs out (water-filling).<br><br>"
                + "<b>5. Shipping:</b> each share is taken from the distribution centres nearest by road first (Dijkstra on the road graph). "
                + "Anything not filled stays in the heap as a backorder until a delivery arrives.<br><br>"
                + "<b>Complexity:</b> O(k) per round, at most k rounds, so O(k^2) worst case but usually about O(k) for k competing stores.<br><br>"
                + "<b>Compare:</b> use the drop-down to switch to greedy or first-come-first-served. Greedy gets the most stock to high priorities "
                + "but can leave a store with nothing. First-come-first-served ignores urgency completely."
                + "</body></html>");
        explanation.setEditable(false);
        explanation.setBorder(new EmptyBorder(12, 14, 12, 14));
        JScrollPane explanationScroll = new JScrollPane(explanation);
        explanationScroll.setBorder(BorderFactory.createLineBorder(Gui.BORDER));
        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.setOpaque(false);
        right.add(tables, BorderLayout.NORTH);
        right.add(explanationScroll, BorderLayout.CENTER);
        JPanel center = Gui.grid(1, 2);
        center.add(Gui.card(chart));
        center.add(right);
        panel.add(center, BorderLayout.CENTER);
        update();
    }

    private AllocationStrategy strategyAt(int index) {
        if (index == 1) {
            return new GreedyPriorityStrategy();
        }
        if (index == 2) {
            return new FirstComeFirstServedStrategy();
        }
        return new FairShareStrategy(null, 3);
    }

    private void update() {
        int available = stockSlider.getValue();
        Inventory small = new Inventory();
        small.addProduct(new Product("X1", "Bottled Water 6 pack", "Drinks", "SUP01", 2.5));
        small.addCentre(new DistributionCentre("DC01", "Central", 50, 50));
        AllocationEngine example = new AllocationEngine(small, null, 0);
        for (int i = 0; i < STORES.length; i++) {
            small.addStore(new Store(STORES[i], "Store " + STORES[i], "Example", i * 10, 0));
            small.setStoreStock(STORES[i], "X1", STOCK[i]);
            example.submit(STORES[i], "X1", QUANTITY[i], PRIORITY[i], DEMAND[i], DEADLINE[i]);
        }
        List<ReplenishmentRequest> ordered = example.getOpenRequestsInPriorityOrder();

        comparisonModel.setRowCount(0);
        for (int s = 0; s < strategyBox.getItemCount(); s++) {
            int[] result = strategyAt(s).allocate(ordered, available);
            int shortStores = 0;
            double weightedGiven = 0;
            double weightedNeeded = 0;
            double lowestFill = 100;
            for (int i = 0; i < ordered.size(); i++) {
                ReplenishmentRequest r = ordered.get(i);
                if (r.getCurrentStock() + result[i] < r.getExpectedDailyDemand() * 3) {
                    shortStores++;
                }
                weightedGiven += r.getPriority() * result[i];
                weightedNeeded += r.getPriority() * r.getQuantityRequired();
                lowestFill = Math.min(lowestFill, result[i] * 100.0 / r.getQuantityRequired());
            }
            comparisonModel.addRow(new Object[]{strategyBox.getItemAt(s), shortStores,
                    String.format("%.0f%%", weightedGiven * 100 / weightedNeeded), String.format("%.0f%%", lowestFill)});
        }

        int[] shares = strategyAt(strategyBox.getSelectedIndex()).allocate(ordered, available);
        List<String> labels = new ArrayList<>();
        double[] requested = new double[ordered.size()];
        double[] allocated = new double[ordered.size()];
        tableModel.setRowCount(0);
        int totalRequested = 0;
        int totalAllocated = 0;
        for (int i = 0; i < ordered.size(); i++) {
            ReplenishmentRequest r = ordered.get(i);
            labels.add("Store " + r.getStoreId() + " (P" + r.getPriority() + ")");
            requested[i] = r.getQuantityRequired();
            allocated[i] = shares[i];
            totalRequested += r.getQuantityRequired();
            totalAllocated += shares[i];
            tableModel.addRow(new Object[]{r.getStoreId(), r.getCurrentStock(), r.getQuantityRequired(), r.getPriority(),
                    String.format("%.0f", r.getExpectedDailyDemand()), r.getDeadlineDay(), String.format("%.1f", r.getScore()), shares[i],
                    String.format("%.0f%%", shares[i] * 100.0 / r.getQuantityRequired())});
        }
        chart.setData("Requested vs allocated (stores in priority order)", labels, Gui.list("Requested", "Allocated"), Gui.series(requested, allocated));
        summary.setText(String.format("Stock available: %d units    Requested: %d    Allocated: %d    Shortfall: %d",
                available, totalRequested, totalAllocated, totalRequested - totalAllocated));
    }
}
