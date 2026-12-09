package gui;

import analysis.DemandAnalyser;
import model.RankEntry;
import structures.Sorter;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;

public class DemandTab {
    private static final int DAYS = Dashboard.DAYS;

    final JTabbedPane panel = new JTabbedPane();
    private final Dashboard app;
    private final DemandAnalyser analyser;
    private final BarChart belowReorderChart = new BarChart(BarChart.ORANGE, "%,.0f");

    public DemandTab(Dashboard app) {
        this.app = app;
        this.analyser = app.analyser;

        BarChart high = new BarChart(BarChart.BLUE, "%,.0f");
        high.setData("Top 10 highest-demand products (units sold, top-k heap)", analyser.highDemandProducts(10));
        BarChart low = new BarChart(BarChart.ORANGE, "%,.0f");
        low.setData("10 lowest-demand products (units sold)", analyser.lowDemandProducts(10));
        panel.addTab("Best & worst sellers", Gui.analysisPage("Sales are aggregated per product as each sale arrives (O(1) each). "
                + "A size-k min-heap finds the top or bottom k in O(n log k) without sorting everything.", high, low));

        BarChart storeTotals = new BarChart(BarChart.CYAN, "%,.0f");
        storeTotals.setData("Top 15 stores by units sold (merge sort ranking)", Gui.top(analyser.rankStoresByDemand(), 15));
        BarChart consistent = new BarChart(BarChart.GREEN, "%.0f%%");
        consistent.setData("Consistently high-demand stores (% of weeks above the median)", Gui.top(analyser.consistentlyHighDemandStores(0.8), 15));
        panel.addTab("Stores", Gui.analysisPage("For every week the store totals are merge sorted to find the median. "
                + "A store is consistently high if it beats the median in at least 80% of weeks.", storeTotals, consistent));

        List<RankEntry> seasonal = analyser.seasonalProducts(1.8, 1.0);
        BarChart seasonalChart = new BarChart(BarChart.PURPLE, "%.2f");
        seasonalChart.setData("Most seasonal products (peak month / yearly average)", Gui.top(seasonal, 12));
        LineChart seasonalLine = new LineChart();
        seasonalLine.setFormat("%.1f");
        JComboBox<String> seasonalBox = new JComboBox<>();
        for (RankEntry entry : Gui.top(seasonal, 20)) {
            seasonalBox.addItem(entry.getKey());
        }
        seasonalBox.addActionListener(e -> showSeasonal(seasonalLine, (String) seasonalBox.getSelectedItem()));
        if (seasonalBox.getItemCount() > 0) {
            showSeasonal(seasonalLine, seasonalBox.getItemAt(0));
        }
        JPanel pick = Gui.flow();
        pick.add(new JLabel("Product:"));
        pick.add(seasonalBox);
        JPanel seasonalLeft = Gui.whitePanel();
        seasonalLeft.add(pick, BorderLayout.NORTH);
        seasonalLeft.add(seasonalLine, BorderLayout.CENTER);
        panel.addTab("Seasonal patterns", Gui.analysisPage("Seasonal index = average daily sales in a month / yearly average. "
                + seasonal.size() + " products have a peak month of 1.8x or more. Pick a product to see its year.", seasonalLeft, seasonalChart));

        List<RankEntry> weekdays = analyser.weekdayPattern();
        BarChart weekdayChart = new BarChart(BarChart.ORANGE, "%,.0f");
        weekdayChart.setData("Average units sold per day of the week", weekdays);
        List<String> dayNames = new ArrayList<>();
        double[] dayValues = new double[weekdays.size()];
        for (int i = 0; i < weekdays.size(); i++) {
            dayNames.add(weekdays.get(i).getKey());
            dayValues[i] = weekdays.get(i).getValue();
        }
        LineChart weekdayLine = new LineChart();
        weekdayLine.setData("Weekly demand shape", dayNames, Gui.list("All products"), Gui.series(dayValues));
        panel.addTab("Weekly pattern", Gui.analysisPage("Periodic pattern: sales grouped by weekday. "
                + "Weekends are busiest, so stock should be positioned before Friday.", weekdayChart, weekdayLine));

        List<RankEntry> spikes = analyser.demandSpikes(7, 28, 3.0, 1.5, 2.0);
        BarChart spikeChart = new BarChart(BarChart.RED, "%.1fx");
        spikeChart.setData("Unusually high demand: last 7 days vs normal", spikes);
        List<String> spikeDays = new ArrayList<>();
        for (int d = DAYS - 35; d < DAYS; d++) {
            spikeDays.add(String.valueOf(d));
        }
        List<String> spikeNames = new ArrayList<>();
        List<double[]> spikeSeries = new ArrayList<>();
        for (int i = 0; i < 3 && i < spikes.size(); i++) {
            spikeNames.add(spikes.get(i).getKey());
            spikeSeries.add(analyser.dailySeries(spikes.get(i).getKey(), DAYS - 35, DAYS));
        }
        LineChart spikeLine = new LineChart();
        spikeLine.setData("Daily sales over the last 35 days", spikeDays, spikeNames, spikeSeries);
        panel.addTab("Demand spikes", Gui.analysisPage("Each product's last 7 days are compared with the 28 days before. "
                + "It is flagged when the z-score is at least 3 and sales are at least 1.5x normal.", spikeChart, spikeLine));

        BarChart rising = new BarChart(BarChart.GREEN, "%+.2f%%");
        rising.setData("Fastest rising products (% change per week)", analyser.trendingProducts(10, true));
        BarChart falling = new BarChart(BarChart.RED, "%+.2f%%");
        falling.setData("Fastest falling products (% change per week)", analyser.trendingProducts(10, false));
        panel.addTab("Trends", Gui.analysisPage("Trend = least-squares slope of weekly sales, shown as % of the average week. O(n) per product.", rising, falling));

        BarChart shortages = new BarChart(BarChart.PURPLE, "%,.0f");
        shortages.setData("Stores with the most unmet demand over the year (units)", analyser.shortageLocations(app.inventory, 10));
        panel.addTab("Stock shortages", Gui.analysisPage("Unmet demand is recorded when a sale could not be completed. "
                + "The right chart updates live with products currently below reorder level.", shortages, belowReorderChart));
    }

    private void showSeasonal(LineChart chart, String code) {
        if (code == null) {
            return;
        }
        double[] monthly = analyser.monthlyDailyAverages(code);
        double[] average = new double[12];
        List<String> months = new ArrayList<>();
        for (int m = 0; m < 12; m++) {
            months.add(DemandAnalyser.monthName(m));
            average[m] = analyser.averageDailyDemand(code);
        }
        chart.setData("Average daily sales of " + code + " by month", months, Gui.list("Monthly average", "Yearly average"), Gui.series(monthly, average));
    }

    void refresh() {
        List<RankEntry> below = new ArrayList<>();
        for (String id : app.storeIds) {
            if (app.inventory.getStore(id) != null) {
                below.add(new RankEntry(id, app.inventory.findStoreProductsBelowReorderLevel(id).size()));
            }
        }
        belowReorderChart.setData("Stores with the most products below reorder level right now",
                Sorter.topK(below, 10, (a, b) -> Double.compare(a.getValue(), b.getValue())));
    }
}
