package gui;

import model.RankEntry;
import model.Transfer;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

public class ForecastTab {
    private static final int DAYS = Dashboard.DAYS;

    final JPanel panel = Gui.page();
    private final Dashboard app;
    private final LineChart chart = new LineChart();
    private final JLabel summary = new JLabel();
    private final DefaultTableModel transferModel = new DefaultTableModel(
            new String[]{"Product", "From", "To", "Units", "Forecast need at destination"}, 0);
    private final JLabel transferSummary = new JLabel(" ");
    private List<Transfer> planned = new ArrayList<>();

    public ForecastTab(Dashboard app) {
        this.app = app;
        panel.add(Gui.text("Forecast = average of the last 8 weeks with seasonality removed, x the seasonal index of the target month, "
                + "x the weekday index. If a product is spiking, the last 7 days are used instead. The forecast is used to size store requests "
                + "and to move stock between distribution centres before demand arrives."), BorderLayout.NORTH);

        List<RankEntry> candidates = new ArrayList<>();
        candidates.addAll(app.analyser.demandSpikes(7, 28, 3.0, 1.5, 2.0));
        candidates.addAll(Gui.top(app.analyser.seasonalProducts(1.8, 1.0), 5));
        candidates.addAll(app.analyser.highDemandProducts(10));
        List<String> choices = new ArrayList<>();
        for (RankEntry e : candidates) {
            if (!choices.contains(e.getKey())) {
                choices.add(e.getKey());
            }
        }
        JComboBox<String> productBox = Gui.combo(choices);
        productBox.addActionListener(e -> showForecast((String) productBox.getSelectedItem()));
        JPanel pick = Gui.flow();
        pick.add(new JLabel("Product:"));
        pick.add(productBox);
        summary.setBorder(new EmptyBorder(0, 14, 8, 14));
        JPanel left = Gui.whitePanel();
        left.add(pick, BorderLayout.NORTH);
        left.add(chart, BorderLayout.CENTER);
        left.add(summary, BorderLayout.SOUTH);
        if (productBox.getItemCount() > 0) {
            showForecast(productBox.getItemAt(0));
        }

        BarChart accuracy = new BarChart();
        accuracy.setFormat("%.1f%%");
        double[] ours = new double[3];
        double[] naive = new double[3];
        int[] days = {7, 14, 28};
        for (int i = 0; i < 3; i++) {
            double[] result = app.forecaster.backtest(days[i], 2.0);
            ours[i] = result[0];
            naive[i] = result[1];
        }
        accuracy.setData("Forecast error, backtest over the year (lower is better)", Gui.list("1 week ahead", "2 weeks ahead", "4 weeks ahead"),
                Gui.list("Our forecast", "Simple average"), Gui.series(ours, naive));

        JLabel title = new JLabel("Proactive stock positioning (next 7 days)");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        JPanel buttons = Gui.flow();
        buttons.add(Gui.button("Plan transfers", e -> planTransfers()));
        buttons.add(Gui.button("Apply planned transfers", e -> applyTransfers()));
        buttons.add(transferSummary);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(title, BorderLayout.NORTH);
        head.add(buttons, BorderLayout.CENTER);
        JPanel positioning = new JPanel(new BorderLayout(0, 6));
        positioning.setOpaque(false);
        positioning.setBorder(new EmptyBorder(10, 12, 10, 12));
        positioning.add(head, BorderLayout.NORTH);
        positioning.add(new JScrollPane(Gui.table(transferModel)), BorderLayout.CENTER);

        JPanel right = Gui.grid(2, 1);
        right.add(Gui.card(accuracy));
        right.add(Gui.card(positioning));
        JPanel grid = Gui.grid(1, 2);
        grid.add(Gui.card(left));
        grid.add(right);
        panel.add(grid, BorderLayout.CENTER);
    }

    private void showForecast(String code) {
        if (code == null) {
            return;
        }
        int history = 56;
        int ahead = 28;
        List<String> labels = new ArrayList<>();
        double[] actual = new double[history + ahead];
        double[] predicted = new double[history + ahead];
        double[] past = app.analyser.dailySeries(code, DAYS - history, DAYS);
        for (int i = 0; i < history + ahead; i++) {
            labels.add(String.valueOf(DAYS - history + i));
            actual[i] = i < history ? past[i] : Double.NaN;
            predicted[i] = i < history - 1 ? Double.NaN : i == history - 1 ? past[i] : app.forecaster.forecastDaily(code, DAYS, DAYS + i - history);
        }
        chart.setFormat("%.0f");
        chart.setData("Daily sales of " + code + ": last 8 weeks and 4-week forecast", labels, Gui.list("Actual sales", "Forecast"), Gui.series(actual, predicted));
        double nextWeek = app.forecaster.forecastTotal(code, DAYS, 7);
        summary.setText(String.format("<html>Next 7 days: <b>%,.0f units</b> (%.1f per day) &nbsp;|&nbsp; Last year average: %.1f per day &nbsp;|&nbsp; %s</html>",
                nextWeek, nextWeek / 7, app.analyser.averageDailyDemand(code),
                app.forecaster.isSpiking(code, DAYS) ? "<font color='#dc4646'><b>Spiking now</b></font>" : "No spike"));
    }

    private void planTransfers() {
        long start = System.nanoTime();
        planned = app.rebalancer.plan(app.engine.getCurrentDay(), 7);
        long ms = (System.nanoTime() - start) / 1_000_000;
        transferModel.setRowCount(0);
        int units = 0;
        for (Transfer t : planned) {
            units += t.getQuantity();
            if (transferModel.getRowCount() < 200) {
                transferModel.addRow(new Object[]{t.getProductCode(), t.getFromCentre(), t.getToCentre(), t.getQuantity(),
                        String.format("%.0f", t.getForecastNeed())});
            }
        }
        transferSummary.setText(String.format("%d transfers, %,d units (planned in %d ms)", planned.size(), units, ms));
        app.status("Planned " + planned.size() + " transfers so each centre can cover the forecast demand of its nearest stores");
    }

    private void applyTransfers() {
        if (planned.isEmpty()) {
            app.status("Plan the transfers first");
            return;
        }
        int moved = app.rebalancer.apply(planned);
        int count = planned.size();
        planned = new ArrayList<>();
        transferModel.setRowCount(0);
        transferSummary.setText("Applied");
        app.recordEvent(String.format("Proactive positioning: %,d units moved in %d transfers between centres", moved, count));
    }
}
