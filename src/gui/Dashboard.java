package gui;

import model.Allocation;
import allocation.AllocationEngine;
import analysis.DataGenerator;
import analysis.DemandAnalyser;
import analysis.DemandForecaster;
import model.DistributionCentre;
import inventory.Inventory;
import network.RoadNetwork;
import structures.Sorter;
import allocation.StockRebalancer;
import model.Store;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

public class Dashboard extends JFrame {
    public static final int DAYS = 364;

    final Inventory inventory = new Inventory();
    final DemandAnalyser analyser = new DemandAnalyser(DAYS);
    final AllocationEngine engine;
    final DemandForecaster forecaster;
    final StockRebalancer rebalancer;
    final RoadNetwork roads;
    final List<String> storeIds = new ArrayList<>();
    final List<String> centreIds = new ArrayList<>();

    private final JLabel statusBar = new JLabel(" Ready");
    private final JLabel dayLabel = new JLabel();
    private final OverviewTab overviewTab;
    private final InventoryTab inventoryTab;
    private final RequestsTab requestsTab;
    private final DemandTab demandTab;
    private final EventsTab eventsTab;

    public Dashboard() {
        super("Retail Distribution and Stock Optimisation System");
        DataGenerator generator = new DataGenerator(42);
        generator.buildNetwork(inventory, 5, 50, 500);
        generator.generateSales(analyser, DAYS, 25);
        engine = new AllocationEngine(inventory, analyser, DAYS);
        forecaster = new DemandForecaster(analyser);
        engine.setForecaster(forecaster);
        rebalancer = new StockRebalancer(inventory, analyser, forecaster);
        roads = RoadNetwork.build(inventory, 3);
        engine.setRoadNetwork(roads);
        rebalancer.setRoadNetwork(roads);
        for (Store store : inventory.getStores()) {
            storeIds.add(store.getId());
        }
        for (DistributionCentre centre : inventory.getCentres()) {
            centreIds.add(centre.getId());
        }
        Sorter.mergeSort(storeIds, (a, b) -> a.compareTo(b));
        Sorter.mergeSort(centreIds, (a, b) -> a.compareTo(b));
        engine.submitForAllLowStock();

        overviewTab = new OverviewTab(this);
        inventoryTab = new InventoryTab(this);
        requestsTab = new RequestsTab(this);
        demandTab = new DemandTab(this);
        eventsTab = new EventsTab(this);

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1380, 880);
        setMinimumSize(new Dimension(1100, 700));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Gui.BACKGROUND);
        root.add(buildHeader(), BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(tabs.getFont().deriveFont(Font.BOLD, 13f));
        tabs.addTab("Overview", overviewTab.panel);
        tabs.addTab("1. Inventory", inventoryTab.panel);
        tabs.addTab("2. Requests", requestsTab.panel);
        tabs.addTab("3. Allocation", new AllocationTab().panel);
        tabs.addTab("4-5. Demand Analysis", demandTab.panel);
        tabs.addTab("6. Live Events", eventsTab.panel);
        tabs.addTab("7. Forecast & Positioning", new ForecastTab(this).panel);
        root.add(tabs, BorderLayout.CENTER);
        statusBar.setBorder(new EmptyBorder(6, 12, 6, 12));
        statusBar.setForeground(Gui.MUTED);
        root.add(statusBar, BorderLayout.SOUTH);
        setContentPane(root);

        inventoryTab.showAll();
        recordEvent("Start: " + engine.getQueueSize() + " low-stock requests raised by stores");
    }

    public static void launch() {
        Gui.applyTheme();
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception e) {
            System.out.println("Using default look and feel");
        }
        SwingUtilities.invokeLater(() -> new Dashboard().setVisible(true));
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Gui.HEADER);
        header.setBorder(new EmptyBorder(12, 18, 12, 18));
        JLabel title = new JLabel("Retail Distribution & Stock Optimisation");
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        JLabel subtitle = new JLabel("CPS5001 Data Structures and Algorithms");
        subtitle.setForeground(new Color(255, 215, 185));
        JPanel text = new JPanel(new GridLayout(2, 1));
        text.setOpaque(false);
        text.add(title);
        text.add(subtitle);
        header.add(text, BorderLayout.WEST);
        dayLabel.setForeground(Color.WHITE);
        dayLabel.setFont(dayLabel.getFont().deriveFont(Font.BOLD, 15f));
        header.add(dayLabel, BorderLayout.EAST);
        return header;
    }

    void recordEvent(String message) {
        eventsTab.log(message);
        status(message);
        dayLabel.setText("Simulation day " + engine.getCurrentDay());
        overviewTab.refresh();
        inventoryTab.refresh();
        requestsTab.refresh();
        demandTab.refresh();
        eventsTab.refresh();
    }

    long unitsShipped() {
        long total = 0;
        for (Allocation a : engine.getAllocations()) {
            total += a.getQuantity();
        }
        return total;
    }

    void raiseLowStock() {
        int created = engine.submitForAllLowStock();
        recordEvent(created + " new requests raised for products below their reorder level");
    }

    void processAll() {
        int requests = engine.getQueueSize();
        int shipmentsBefore = engine.getAllocations().size();
        long start = System.nanoTime();
        int units = engine.processAll();
        long ms = (System.nanoTime() - start) / 1_000_000;
        recordEvent(String.format("Processed %,d requests in %d ms: %,d units in %,d shipments, %d backorders left",
                requests, ms, units, engine.getAllocations().size() - shipmentsBefore, engine.getQueueSize()));
    }

    void safely(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Cannot do that", JOptionPane.WARNING_MESSAGE);
        }
    }

    void status(String message) {
        statusBar.setText(" " + message);
    }
}
