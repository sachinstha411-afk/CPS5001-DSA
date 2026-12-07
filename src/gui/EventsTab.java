package gui;

import allocation.AllocationEngine;
import model.Product;
import requests.ReplenishmentRequest;
import requests.RequestStatus;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;

public class EventsTab {
    final JPanel panel = Gui.page();
    private final Dashboard app;
    private final LineChart timelineChart = new LineChart();
    private final LineChart shippedChart = new LineChart();
    private final JTextArea eventLog = new JTextArea();
    private final List<String> timelineLabels = new ArrayList<>();
    private final List<Double> timelineOpen = new ArrayList<>();
    private final List<Double> timelineBackorders = new ArrayList<>();
    private final List<Double> timelineShipped = new ArrayList<>();

    public EventsTab(Dashboard app) {
        this.app = app;
        AllocationEngine engine = app.engine;
        JPanel controls = new JPanel();
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.setBackground(Color.WHITE);
        controls.setBorder(new EmptyBorder(8, 8, 8, 8));
        ReplenishmentRequest sample = engine.peekNext();
        String sampleStore = sample == null ? "S0001" : sample.getStoreId();
        String sampleProduct = sample == null ? "P00001" : sample.getProductCode();

        JComboBox<String> deliveryCentre = Gui.combo(app.centreIds);
        List<Product> outOfStock = app.inventory.findBelowThreshold(1);
        JTextField deliveryProduct = new JTextField(outOfStock.isEmpty() ? "P00007" : outOfStock.get(0).getCode(), 7);
        JSpinner deliveryQty = new JSpinner(new SpinnerNumberModel(500, 1, 100000, 50));
        controls.add(Gui.section("A delivery arrives at a distribution centre",
                Gui.label("Centre"), deliveryCentre, Gui.label("Product"), deliveryProduct, Gui.label("Qty"), deliveryQty,
                Gui.button("Receive delivery", e -> app.safely(() -> {
                    String code = Gui.code(deliveryProduct);
                    int qty = (Integer) deliveryQty.getValue();
                    int sent = engine.receiveDelivery((String) deliveryCentre.getSelectedItem(), code, qty);
                    app.recordEvent(String.format("Delivery of %,d x %s at %s: only %s's requests reprocessed, %,d units sent to stores",
                            qty, code, deliveryCentre.getSelectedItem(), code, sent));
                }))));

        JComboBox<String> urgentStore = Gui.combo(app.storeIds);
        JTextField urgentProduct = new JTextField("P00012", 7);
        JSpinner urgentQty = new JSpinner(new SpinnerNumberModel(80, 1, 10000, 10));
        controls.add(Gui.section("A store submits a new urgent request",
                Gui.label("Store"), urgentStore, Gui.label("Product"), urgentProduct, Gui.label("Qty"), urgentQty,
                Gui.button("Submit urgent request", e -> app.safely(() -> {
                    String store = (String) urgentStore.getSelectedItem();
                    String code = Gui.code(urgentProduct);
                    double demand = Math.max(5, app.analyser.averageDailyDemand(store, code) * 5);
                    ReplenishmentRequest r = engine.submit(store, code, (Integer) urgentQty.getValue(), 5, demand, engine.getCurrentDay());
                    app.recordEvent("Urgent request #" + r.getId() + " from " + store + " for " + code + " went into the heap with score "
                            + String.format("%.1f", r.getScore()));
                }))));

        JTextField unavailableProduct = new JTextField(sampleProduct, 7);
        controls.add(Gui.section("A product becomes unavailable",
                Gui.label("Product"), unavailableProduct,
                Gui.button("Mark unavailable", e -> app.safely(() -> {
                    String code = Gui.code(unavailableProduct);
                    int closed = engine.markProductUnavailable(code);
                    app.recordEvent(code + " unavailable: " + closed + " open requests closed using the per-product index");
                })),
                Gui.button("Make available", e -> app.safely(() -> {
                    String code = Gui.code(unavailableProduct);
                    engine.markProductAvailable(code);
                    app.recordEvent(code + " is available again");
                }))));

        JComboBox<String> emptyCentre = Gui.combo(app.centreIds);
        JTextField emptyProduct = new JTextField("P00020", 7);
        controls.add(Gui.section("A distribution centre runs out of a product",
                Gui.label("Centre"), emptyCentre, Gui.label("Product"), emptyProduct,
                Gui.button("Empty the stock", e -> app.safely(() -> {
                    String code = Gui.code(emptyProduct);
                    engine.centreRunsOut((String) emptyCentre.getSelectedItem(), code);
                    app.recordEvent(emptyCentre.getSelectedItem() + " ran out of " + code + ", centres still holding it: "
                            + app.inventory.findCentresHolding(code).size());
                }))));

        JTextField cancelId = new JTextField(sample == null ? "1" : String.valueOf(sample.getId()), 6);
        controls.add(Gui.section("A store cancels a request",
                Gui.label("Request ID"), cancelId,
                Gui.button("Cancel request", e -> app.safely(() -> {
                    int id = Integer.parseInt(cancelId.getText().trim());
                    boolean done = engine.cancel(id);
                    app.recordEvent(done ? "Request #" + id + " cancelled, removed from the heap in O(log n)" : "Request #" + id + " is not open");
                }))));

        JComboBox<String> surgeStore = Gui.combo(app.storeIds);
        surgeStore.setSelectedItem(sampleStore);
        JTextField surgeProduct = new JTextField(sampleProduct, 7);
        JSpinner surgeFactor = new JSpinner(new SpinnerNumberModel(3, 2, 20, 1));
        controls.add(Gui.section("Demand unexpectedly increases",
                Gui.label("Store"), surgeStore, Gui.label("Product"), surgeProduct, Gui.label("x"), surgeFactor,
                Gui.button("Apply surge", e -> app.safely(() -> {
                    String store = (String) surgeStore.getSelectedItem();
                    String code = Gui.code(surgeProduct);
                    boolean done = engine.demandSurge(store, code, (Integer) surgeFactor.getValue());
                    app.recordEvent(done ? "Demand x" + surgeFactor.getValue() + " for " + code + " at " + store + ": request rescored and moved in the heap"
                            : "No open request for " + code + " at " + store + " (pick one from the Requests tab)");
                }))));

        controls.add(Gui.section("Time",
                Gui.button("Advance one day", e -> app.safely(() -> {
                    engine.advanceDay();
                    app.recordEvent("New day: every request rescored and heap rebuilt bottom-up in O(n)");
                })),
                Gui.button("Raise low-stock requests", e -> app.raiseLowStock()),
                Gui.button("Process all requests", e -> app.processAll())));

        JScrollPane controlScroll = new JScrollPane(controls, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        controlScroll.getVerticalScrollBar().setUnitIncrement(16);
        controlScroll.setPreferredSize(new Dimension(500, 600));
        controlScroll.setBorder(BorderFactory.createLineBorder(Gui.BORDER));

        eventLog.setEditable(false);
        eventLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        eventLog.setBorder(new EmptyBorder(8, 8, 8, 8));
        JScrollPane logScroll = new JScrollPane(eventLog);
        logScroll.setBorder(BorderFactory.createTitledBorder("Event log"));
        JPanel right = Gui.grid(3, 1);
        right.add(Gui.card(timelineChart));
        right.add(Gui.card(shippedChart));
        right.add(logScroll);
        panel.add(controlScroll, BorderLayout.WEST);
        panel.add(right, BorderLayout.CENTER);
    }

    void log(String message) {
        int backorders = 0;
        for (ReplenishmentRequest r : app.engine.getOpenRequestsInPriorityOrder()) {
            if (r.getStatus() == RequestStatus.PARTIALLY_FULFILLED) {
                backorders++;
            }
        }
        timelineLabels.add(String.valueOf(timelineLabels.size()));
        timelineOpen.add((double) app.engine.getQueueSize());
        timelineBackorders.add((double) backorders);
        timelineShipped.add((double) app.unitsShipped());
        eventLog.append(String.format("Day %d | %s%n", app.engine.getCurrentDay(), message));
        eventLog.setCaretPosition(eventLog.getDocument().getLength());
    }

    void refresh() {
        timelineChart.setData("Requests after each event", timelineLabels, Gui.list("Open requests", "Backorders (partly filled)"),
                Gui.series(Gui.toArray(timelineOpen), Gui.toArray(timelineBackorders)));
        shippedChart.setData("Total units shipped after each event", timelineLabels, Gui.list("Units shipped"),
                Gui.series(Gui.toArray(timelineShipped)));
    }
}
