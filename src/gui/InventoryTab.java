package gui;

import model.Product;
import structures.Sorter;
import model.Supplier;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class InventoryTab {
    private static final String[] COLUMNS = {"Code", "Name", "Category", "Supplier", "Centre stock", "Centres holding", "Status"};

    final JPanel panel = Gui.page();
    private final Dashboard app;
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0);
    private final JTable table = Gui.table(model);
    private List<Product> shown = new ArrayList<>();
    private final BarChart stockChart = new BarChart(BarChart.CYAN, "%,.0f");
    private final JLabel info = new JLabel();
    private final JTextField searchField = new JTextField("P00042", 10);
    private final JComboBox<String> categoryBox = new JComboBox<>();
    private final JSpinner thresholdSpinner = new JSpinner(new SpinnerNumberModel(300, 0, 100000, 50));

    public InventoryTab(Dashboard app) {
        this.app = app;
        JPanel row1 = Gui.flow();
        row1.add(new JLabel("Code or name:"));
        row1.add(searchField);
        row1.add(Gui.button("Find by code", e -> findByCode()));
        row1.add(Gui.button("Search by name", e -> searchByName()));
        row1.add(new JLabel("    Category:"));
        categoryBox.addItem("All categories");
        List<String> categories = new ArrayList<>(app.inventory.getCategories());
        Sorter.mergeSort(categories, (a, b) -> a.compareTo(b));
        for (String category : categories) {
            categoryBox.addItem(category);
        }
        categoryBox.addActionListener(e -> filterCategory());
        row1.add(categoryBox);
        row1.add(new JLabel("    Centre stock below:"));
        row1.add(thresholdSpinner);
        row1.add(Gui.button("Find below threshold", e -> findBelowThreshold()));
        JPanel row2 = Gui.flow();
        row2.add(Gui.button("Show all", e -> showAll()));
        row2.add(Gui.button("Rank by stock (merge sort)", e -> rankByStock()));
        row2.add(Gui.button("Add product...", e -> addProduct()));
        row2.add(Gui.button("Remove selected", e -> removeSelected()));
        row2.add(Gui.button("Set stock at a centre...", e -> setStock()));
        JPanel tools = new JPanel(new GridLayout(2, 1, 0, 2));
        tools.setOpaque(false);
        tools.add(row1);
        tools.add(row2);
        panel.add(tools, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelected();
            }
        });
        JPanel detail = Gui.whitePanel();
        info.setBorder(new EmptyBorder(12, 14, 4, 14));
        info.setVerticalAlignment(JLabel.TOP);
        detail.add(info, BorderLayout.NORTH);
        detail.add(stockChart, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(table), Gui.card(detail));
        split.setResizeWeight(0.6);
        split.setBorder(null);
        panel.add(split, BorderLayout.CENTER);
    }

    private void findByCode() {
        String code = Gui.code(searchField);
        long start = System.nanoTime();
        Product product = app.inventory.findByCodeBinarySearch(code);
        long binaryNs = System.nanoTime() - start;
        start = System.nanoTime();
        app.inventory.findByCode(code);
        long hashNs = System.nanoTime() - start;
        List<Product> result = new ArrayList<>();
        if (product != null) {
            result.add(product);
        }
        show(result, product == null ? "No product with code " + code
                : String.format("Found %s: binary search %,d ns, hash map %,d ns", code, binaryNs, hashNs));
    }

    private void searchByName() {
        String text = searchField.getText().trim();
        List<Product> result = app.inventory.searchByName(text);
        Sorter.mergeSort(result, (a, b) -> a.getCode().compareTo(b.getCode()));
        show(result, result.size() + " products whose name contains \"" + text + "\" (linear search, O(n))");
    }

    private void filterCategory() {
        if (categoryBox.getSelectedIndex() <= 0) {
            showAll();
            return;
        }
        String category = (String) categoryBox.getSelectedItem();
        List<Product> result = app.inventory.findByCategory(category);
        Sorter.mergeSort(result, (a, b) -> a.getCode().compareTo(b.getCode()));
        show(result, result.size() + " products in " + category + " (category index, O(1) + k)");
    }

    private void findBelowThreshold() {
        int threshold = (Integer) thresholdSpinner.getValue();
        long start = System.nanoTime();
        List<Product> result = app.inventory.findBelowThreshold(threshold);
        long micros = (System.nanoTime() - start) / 1000;
        show(result, result.size() + " products with total centre stock below " + threshold
                + " (sorted array + binary search, " + micros + " microseconds)");
    }

    void showAll() {
        List<Product> all = new ArrayList<>(app.inventory.getProducts());
        Sorter.mergeSort(all, (a, b) -> a.getCode().compareTo(b.getCode()));
        show(all, "Showing all " + all.size() + " products sorted by code (merge sort)");
    }

    private void rankByStock() {
        List<Product> all = new ArrayList<>(app.inventory.getProducts());
        Sorter.mergeSort(all, (a, b) -> Integer.compare(app.inventory.getTotalCentreStock(b.getCode()), app.inventory.getTotalCentreStock(a.getCode())));
        show(all, "All products ranked by total centre stock, highest first (merge sort, O(n log n))");
    }

    private void show(List<Product> products, String message) {
        shown = products;
        fillTable();
        app.status(message);
        if (!products.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        } else {
            info.setText("");
            stockChart.setData("Stock at each distribution centre", new ArrayList<>(), new double[0]);
        }
    }

    private void fillTable() {
        Object[][] rows = new Object[shown.size()][];
        for (int i = 0; i < shown.size(); i++) {
            Product p = shown.get(i);
            String code = p.getCode();
            String status = app.inventory.findByCode(code) == null ? "Removed" : p.isAvailable() ? "Available" : "Unavailable";
            rows[i] = new Object[]{code, p.getName(), p.getCategory(), p.getSupplierId(),
                    String.format("%,d", app.inventory.getTotalCentreStock(code)), app.inventory.findCentresHolding(code).size(), status};
        }
        model.setDataVector(rows, COLUMNS);
    }

    void refresh() {
        int row = table.getSelectedRow();
        fillTable();
        if (row >= 0 && row < shown.size()) {
            table.setRowSelectionInterval(row, row);
        }
    }

    private Product selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : shown.get(row);
    }

    private void showSelected() {
        Product product = selected();
        if (product == null) {
            return;
        }
        String code = product.getCode();
        Supplier supplier = app.inventory.getSupplier(product.getSupplierId());
        String gap = "&nbsp;&nbsp;|&nbsp;&nbsp;";
        info.setText("<html><font size='5'><b>" + code + "</b>&nbsp;&nbsp;" + product.getName() + "</font>&nbsp;&nbsp;&nbsp;"
                + (product.isAvailable() ? "<font color='#28aa6e'><b>Available</b></font>" : "<font color='#dc4646'><b>Unavailable</b></font>")
                + "<br>Category:&nbsp;" + product.getCategory() + gap + "Supplier:&nbsp;"
                + (supplier == null ? product.getSupplierId() : supplier.toString()) + gap
                + String.format("Price:&nbsp;&pound;%.2f", product.getUnitPrice())
                + String.format("<br>Total centre stock:&nbsp;<b>%,d</b>", app.inventory.getTotalCentreStock(code)) + gap
                + "Open requests:&nbsp;<b>" + app.engine.getOpenRequestsForProduct(code).size() + "</b>" + gap
                + String.format("Sold last year:&nbsp;<b>%,d</b>&nbsp;(%.1f per day)</html>", app.analyser.totalSold(code), app.analyser.averageDailyDemand(code)));
        double[] values = new double[app.centreIds.size()];
        for (int i = 0; i < app.centreIds.size(); i++) {
            values[i] = app.inventory.getCentre(app.centreIds.get(i)).getStock(code);
        }
        stockChart.setData("Stock of " + code + " at each distribution centre", app.centreIds, values);
    }

    private void addProduct() {
        JTextField code = new JTextField("P90001");
        JTextField name = new JTextField("New product");
        JComboBox<String> category = new JComboBox<>();
        for (int i = 1; i < categoryBox.getItemCount(); i++) {
            category.addItem(categoryBox.getItemAt(i));
        }
        JComboBox<String> supplier = new JComboBox<>();
        for (Supplier s : app.inventory.getSuppliers()) {
            supplier.addItem(s.getId());
        }
        JSpinner price = new JSpinner(new SpinnerNumberModel(1.99, 0.01, 1000.0, 0.10));
        JComboBox<String> centre = Gui.combo(app.centreIds);
        JSpinner stock = new JSpinner(new SpinnerNumberModel(500, 0, 100000, 50));
        JPanel form = Gui.form(new String[]{"Code", "Name", "Category", "Supplier", "Price", "Initial centre", "Initial stock"},
                code, name, category, supplier, price, centre, stock);
        if (!Gui.confirm(app, form, "Add product")) {
            return;
        }
        app.safely(() -> {
            String newCode = Gui.code(code);
            app.inventory.addProduct(new Product(newCode, name.getText().trim(), (String) category.getSelectedItem(),
                    (String) supplier.getSelectedItem(), (Double) price.getValue()));
            app.analyser.registerProduct(newCode);
            app.inventory.setCentreStock((String) centre.getSelectedItem(), newCode, (Integer) stock.getValue());
            searchField.setText(newCode);
            app.recordEvent("Product " + newCode + " added to the hash map and category index");
            findByCode();
        });
    }

    private void removeSelected() {
        Product product = selected();
        if (product == null) {
            app.status("Select a product first");
            return;
        }
        if (JOptionPane.showConfirmDialog(app, "Remove " + product + "?", "Remove product", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        int closed = app.engine.removeProduct(product.getCode());
        app.recordEvent("Product " + product.getCode() + " removed from every index, " + closed + " open requests closed");
        showAll();
    }

    private void setStock() {
        Product product = selected();
        if (product == null) {
            app.status("Select a product first");
            return;
        }
        String code = product.getCode();
        JComboBox<String> centre = Gui.combo(app.centreIds);
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(app.inventory.getCentre(app.centreIds.get(0)).getStock(code), 0, 100000, 50));
        centre.addActionListener(e -> quantity.setValue(app.inventory.getCentre((String) centre.getSelectedItem()).getStock(code)));
        if (!Gui.confirm(app, Gui.form(new String[]{"Centre", "New stock level"}, centre, quantity), "Set stock of " + code)) {
            return;
        }
        app.safely(() -> {
            app.inventory.setCentreStock((String) centre.getSelectedItem(), code, (Integer) quantity.getValue());
            int sent = app.engine.reprocessProduct(code);
            app.recordEvent("Stock of " + code + " at " + centre.getSelectedItem() + " set to " + quantity.getValue()
                    + ", " + sent + " units sent to waiting stores");
        });
    }
}
