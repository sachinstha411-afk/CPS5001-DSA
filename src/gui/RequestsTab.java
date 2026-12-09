package gui;

import requests.ReplenishmentRequest;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableModel;

public class RequestsTab {
    private static final String[] COLUMNS = {"ID", "Store", "Product", "Requested", "Allocated", "Store stock", "Priority", "Demand/day", "Deadline", "Score", "Status"};

    final JPanel panel = Gui.page();
    private final Dashboard app;
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0);
    private final JTable table = Gui.table(model);
    private List<ReplenishmentRequest> shown = new ArrayList<>();
    private final BarChart storeNeedChart = new BarChart(BarChart.BLUE, "%,.0f");
    private final BarChart priorityChart = new BarChart(BarChart.RED, "%,.0f");

    public RequestsTab(Dashboard app) {
        this.app = app;
        JPanel tools = Gui.flow();
        tools.add(Gui.button("Raise low-stock requests", e -> app.raiseLowStock()));
        tools.add(Gui.button("New request...", e -> newRequest()));
        tools.add(Gui.button("Cancel selected", e -> cancelSelected()));
        tools.add(Gui.button("Escalate to priority 5", e -> escalateSelected()));
        tools.add(Gui.button("Demand x2", e -> doubleDemandSelected()));
        tools.add(Gui.button("Process next (heap poll)", e -> processNext()));
        tools.add(Gui.button("Process all requests", e -> app.processAll()));
        panel.add(tools, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JPanel charts = Gui.grid(2, 1);
        charts.add(Gui.card(storeNeedChart));
        charts.add(Gui.card(priorityChart));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(table), charts);
        split.setResizeWeight(0.62);
        split.setBorder(null);
        panel.add(split, BorderLayout.CENTER);
    }

    void refresh() {
        shown = app.engine.getOpenRequestsInPriorityOrder();
        Object[][] rows = new Object[shown.size()][];
        double[] byPriority = new double[5];
        for (int i = 0; i < shown.size(); i++) {
            ReplenishmentRequest r = shown.get(i);
            rows[i] = new Object[]{"#" + r.getId(), r.getStoreId(), r.getProductCode(), r.getQuantityRequired(), r.getQuantityAllocated(),
                    r.getCurrentStock(), r.getPriority(), String.format("%.1f", r.getExpectedDailyDemand()), "Day " + r.getDeadlineDay(),
                    String.format("%.1f", r.getScore()), r.getStatus()};
            byPriority[5 - r.getPriority()]++;
        }
        model.setDataVector(rows, COLUMNS);
        storeNeedChart.setData("Stores with the greatest outstanding requirements (units)", app.engine.storesWithGreatestRequirements(10));
        priorityChart.setData("Open requests by priority", Gui.list("Priority 5", "Priority 4", "Priority 3", "Priority 2", "Priority 1"), byPriority);
    }

    private void newRequest() {
        JComboBox<String> store = Gui.combo(app.storeIds);
        JTextField product = new JTextField("P00042");
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(100, 1, 100000, 10));
        JSpinner priority = new JSpinner(new SpinnerNumberModel(3, 1, 5, 1));
        JSpinner demand = new JSpinner(new SpinnerNumberModel(10.0, 0.0, 1000.0, 1.0));
        JSpinner deadline = new JSpinner(new SpinnerNumberModel(2, 0, 30, 1));
        JPanel form = Gui.form(new String[]{"Store", "Product code", "Quantity", "Priority (1-5)", "Expected demand per day", "Deadline (days from today)"},
                store, product, quantity, priority, demand, deadline);
        if (!Gui.confirm(app, form, "New replenishment request")) {
            return;
        }
        app.safely(() -> {
            ReplenishmentRequest r = app.engine.submit((String) store.getSelectedItem(), Gui.code(product),
                    (Integer) quantity.getValue(), (Integer) priority.getValue(), (Double) demand.getValue(),
                    app.engine.getCurrentDay() + (Integer) deadline.getValue());
            app.recordEvent("Request #" + r.getId() + " registered with score " + String.format("%.1f", r.getScore()) + " (" + r.getStatus() + ")");
        });
    }

    private ReplenishmentRequest selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            app.status("Select a request in the table first");
            return null;
        }
        return shown.get(row);
    }

    private void cancelSelected() {
        ReplenishmentRequest r = selected();
        if (r != null) {
            app.engine.cancel(r.getId());
            app.recordEvent("Request #" + r.getId() + " cancelled and removed from the heap");
        }
    }

    private void escalateSelected() {
        ReplenishmentRequest r = selected();
        if (r != null) {
            app.engine.escalate(r.getId(), 5);
            app.recordEvent("Request #" + r.getId() + " escalated to priority 5, new score " + String.format("%.1f", r.getScore()));
        }
    }

    private void doubleDemandSelected() {
        ReplenishmentRequest r = selected();
        if (r != null) {
            app.engine.updateExpectedDemand(r.getId(), r.getExpectedDailyDemand() * 2);
            app.recordEvent("Request #" + r.getId() + " demand doubled, new score " + String.format("%.1f", r.getScore()));
        }
    }

    private void processNext() {
        ReplenishmentRequest r = app.engine.processNext();
        if (r == null) {
            app.status("The queue is empty");
            return;
        }
        app.recordEvent("Processed request #" + r.getId() + " (" + r.getStoreId() + ", " + r.getProductCode() + "): "
                + r.getQuantityAllocated() + " of " + r.getQuantityRequired() + " allocated, " + r.getStatus());
    }
}
