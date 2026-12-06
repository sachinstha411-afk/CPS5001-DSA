package analysis;

import inventory.Inventory;
import model.RankEntry;
import model.SalesRecord;
import structures.Sorter;
import model.Store;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DemandAnalyser {
    private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    private static final String[] WEEKDAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    private final int days;
    private final int weeks;
    private final Set<String> productCodes = new HashSet<>();
    private final Set<String> storeIds = new HashSet<>();
    private final Map<String, int[]> productDaily = new HashMap<>();
    private final Map<String, int[]> storeWeekly = new HashMap<>();
    private final Map<String, Long> productTotals = new HashMap<>();
    private final Map<String, Long> storeTotals = new HashMap<>();
    private final Map<String, Long> storeProductTotals = new HashMap<>();
    private final Map<String, Integer> storesSellingProduct = new HashMap<>();
    private final Map<String, Long> storeUnmet = new HashMap<>();
    private final long[] weekdayTotals = new long[7];
    private long recordCount;

    public DemandAnalyser(int days) {
        this.days = days;
        this.weeks = (days + 6) / 7;
    }

    public void registerProduct(String code) {
        productCodes.add(code);
    }

    public void registerStore(String storeId) {
        storeIds.add(storeId);
    }

    public void record(SalesRecord sale) {
        int day = sale.getDay();
        if (day < 0 || day >= days) {
            throw new IllegalArgumentException("Day out of range: " + day);
        }
        String code = sale.getProductCode();
        String store = sale.getStoreId();
        int qty = sale.getQuantitySold();
        productCodes.add(code);
        storeIds.add(store);
        if (!productDaily.containsKey(code)) {
            productDaily.put(code, new int[days]);
        }
        productDaily.get(code)[day] += qty;
        if (!storeWeekly.containsKey(store)) {
            storeWeekly.put(store, new int[weeks]);
        }
        storeWeekly.get(store)[day / 7] += qty;
        productTotals.put(code, productTotals.getOrDefault(code, 0L) + qty);
        storeTotals.put(store, storeTotals.getOrDefault(store, 0L) + qty);
        String pairKey = store + "|" + code;
        if (!storeProductTotals.containsKey(pairKey)) {
            storesSellingProduct.put(code, storesSellingProduct.getOrDefault(code, 0) + 1);
        }
        storeProductTotals.put(pairKey, storeProductTotals.getOrDefault(pairKey, 0L) + qty);
        if (sale.getUnmetDemand() > 0) {
            storeUnmet.put(store, storeUnmet.getOrDefault(store, 0L) + sale.getUnmetDemand());
        }
        weekdayTotals[day % 7] += qty;
        recordCount++;
    }

    public long getRecordCount() { return recordCount; }
    public int getDays() { return days; }

    public long totalSold(String code) {
        return productTotals.getOrDefault(code, 0L);
    }

    public double averageDailyDemand(String code) {
        return totalSold(code) / (double) days;
    }

    public double averageDailyDemand(String storeId, String code) {
        return storeProductTotals.getOrDefault(storeId + "|" + code, 0L) / (double) days;
    }

    public double relativeStoreDemand(String storeId, String code) {
        long productTotal = totalSold(code);
        Long pair = storeProductTotals.get(storeId + "|" + code);
        if (productTotal == 0 || pair == null) {
            return 1.0;
        }
        return pair * storesSellingProduct.get(code) / (double) productTotal;
    }

    public double storeShare(String storeId, String code) {
        long productTotal = totalSold(code);
        if (productTotal == 0) {
            return 0;
        }
        return storeProductTotals.getOrDefault(storeId + "|" + code, 0L) / (double) productTotal;
    }

    public List<RankEntry> rankProductsByDemand() {
        List<RankEntry> list = new ArrayList<>();
        for (String code : productCodes) {
            list.add(new RankEntry(code, totalSold(code), String.format("avg %.1f/day", averageDailyDemand(code))));
        }
        Sorter.mergeSort(list, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list;
    }

    public List<RankEntry> highDemandProducts(int k) {
        return Sorter.topK(productEntries(), k, (a, b) -> Double.compare(a.getValue(), b.getValue()));
    }

    public List<RankEntry> lowDemandProducts(int k) {
        return Sorter.topK(productEntries(), k, (a, b) -> Double.compare(b.getValue(), a.getValue()));
    }

    private List<RankEntry> productEntries() {
        List<RankEntry> list = new ArrayList<>();
        for (String code : productCodes) {
            list.add(new RankEntry(code, totalSold(code), String.format("avg %.1f/day", averageDailyDemand(code))));
        }
        return list;
    }

    public List<RankEntry> rankStoresByDemand() {
        List<RankEntry> list = new ArrayList<>();
        for (String store : storeIds) {
            list.add(new RankEntry(store, storeTotals.getOrDefault(store, 0L)));
        }
        Sorter.mergeSort(list, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list;
    }

    public List<RankEntry> consistentlyHighDemandStores(double minFractionOfWeeks) {
        List<String> stores = new ArrayList<>(storeIds);
        int fullWeeks = days / 7;
        int[] weeksAbove = new int[stores.size()];
        for (int w = 0; w < fullWeeks; w++) {
            Integer[] values = new Integer[stores.size()];
            for (int s = 0; s < stores.size(); s++) {
                int[] weekly = storeWeekly.get(stores.get(s));
                values[s] = weekly == null ? 0 : weekly[w];
            }
            Integer[] sorted = values.clone();
            Sorter.mergeSort(sorted, (a, b) -> Integer.compare(a, b));
            double median = sorted.length % 2 == 1 ? sorted[sorted.length / 2]
                    : (sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2]) / 2.0;
            for (int s = 0; s < stores.size(); s++) {
                if (values[s] > median) {
                    weeksAbove[s]++;
                }
            }
        }
        List<RankEntry> result = new ArrayList<>();
        for (int s = 0; s < stores.size(); s++) {
            double fraction = fullWeeks == 0 ? 0 : weeksAbove[s] / (double) fullWeeks;
            if (fraction >= minFractionOfWeeks) {
                result.add(new RankEntry(stores.get(s), fraction * 100,
                        "% of weeks above median, total sold " + storeTotals.getOrDefault(stores.get(s), 0L)));
            }
        }
        Sorter.mergeSort(result, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return result;
    }

    public List<RankEntry> seasonalProducts(double minPeakIndex, double minAverageDaily) {
        List<RankEntry> result = new ArrayList<>();
        for (String code : productCodes) {
            int[] daily = productDaily.get(code);
            if (daily == null || averageDailyDemand(code) < minAverageDaily) {
                continue;
            }
            double[] monthTotals = new double[12];
            int[] monthDays = new int[12];
            for (int d = 0; d < days; d++) {
                int month = d * 12 / days;
                monthTotals[month] += daily[d];
                monthDays[month]++;
            }
            double overall = averageDailyDemand(code);
            int peak = 0;
            double peakIndex = 0;
            for (int m = 0; m < 12; m++) {
                if (monthDays[m] == 0) {
                    continue;
                }
                double index = (monthTotals[m] / monthDays[m]) / overall;
                if (index > peakIndex) {
                    peakIndex = index;
                    peak = m;
                }
            }
            if (peakIndex >= minPeakIndex) {
                result.add(new RankEntry(code, peakIndex, "peak month " + MONTHS[peak] + " (index = month avg / yearly avg)"));
            }
        }
        Sorter.mergeSort(result, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return result;
    }

    public List<RankEntry> weekdayPattern() {
        int[] dayCounts = new int[7];
        for (int d = 0; d < days; d++) {
            dayCounts[d % 7]++;
        }
        long total = 0;
        for (long t : weekdayTotals) {
            total += t;
        }
        double overallDailyAverage = total / (double) days;
        List<RankEntry> result = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            double average = weekdayTotals[i] / (double) Math.max(1, dayCounts[i]);
            result.add(new RankEntry(WEEKDAYS[i], average, String.format("index %.2f", average / overallDailyAverage)));
        }
        return result;
    }

    public List<RankEntry> demandSpikes(int recentDays, int baselineDays, double minZScore, double minRatio, double minAverageDaily) {
        List<RankEntry> result = new ArrayList<>();
        int recentStart = days - recentDays;
        int baselineStart = Math.max(0, recentStart - baselineDays);
        for (String code : productCodes) {
            int[] daily = productDaily.get(code);
            if (daily == null || averageDailyDemand(code) < minAverageDaily) {
                continue;
            }
            double sum = 0;
            for (int d = baselineStart; d < recentStart; d++) {
                sum += daily[d];
            }
            int n = recentStart - baselineStart;
            double mean = sum / n;
            double squares = 0;
            for (int d = baselineStart; d < recentStart; d++) {
                squares += (daily[d] - mean) * (daily[d] - mean);
            }
            double std = Math.max(0.5, Math.sqrt(squares / n));
            double recentSum = 0;
            for (int d = recentStart; d < days; d++) {
                recentSum += daily[d];
            }
            double recentMean = recentSum / recentDays;
            double z = (recentMean - mean) / (std / Math.sqrt(recentDays));
            double ratio = mean == 0 ? recentMean : recentMean / mean;
            if (z >= minZScore && ratio >= minRatio) {
                result.add(new RankEntry(code, ratio, String.format("x normal (recent %.1f/day vs %.1f/day, z=%.1f)", recentMean, mean, z)));
            }
        }
        Sorter.mergeSort(result, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return result;
    }

    public double[] monthlyDailyAverages(String code) {
        double[] totals = new double[12];
        int[] counts = new int[12];
        int[] daily = productDaily.get(code);
        for (int d = 0; d < days; d++) {
            int month = d * 12 / days;
            counts[month]++;
            if (daily != null) {
                totals[month] += daily[d];
            }
        }
        for (int m = 0; m < 12; m++) {
            totals[m] = counts[m] == 0 ? 0 : totals[m] / counts[m];
        }
        return totals;
    }

    public double[] dailySeries(String code, int fromDay, int toDay) {
        int[] daily = productDaily.get(code);
        double[] result = new double[toDay - fromDay];
        for (int d = fromDay; d < toDay; d++) {
            result[d - fromDay] = daily == null ? 0 : daily[d];
        }
        return result;
    }

    public static String monthName(int month) {
        return MONTHS[month];
    }

    public double weeklyTrendPercent(String code) {
        int[] daily = productDaily.get(code);
        int fullWeeks = days / 7;
        if (daily == null || fullWeeks < 2) {
            return 0;
        }
        double[] y = new double[fullWeeks];
        for (int d = 0; d < fullWeeks * 7; d++) {
            y[d / 7] += daily[d];
        }
        double meanX = (fullWeeks - 1) / 2.0;
        double meanY = 0;
        for (double v : y) {
            meanY += v;
        }
        meanY /= fullWeeks;
        double top = 0;
        double bottom = 0;
        for (int i = 0; i < fullWeeks; i++) {
            top += (i - meanX) * (y[i] - meanY);
            bottom += (i - meanX) * (i - meanX);
        }
        if (meanY == 0) {
            return 0;
        }
        return (top / bottom) / meanY * 100;
    }

    public List<RankEntry> trendingProducts(int k, boolean rising) {
        List<RankEntry> list = new ArrayList<>();
        for (String code : productCodes) {
            if (averageDailyDemand(code) >= 1) {
                list.add(new RankEntry(code, weeklyTrendPercent(code), "% change per week (least-squares slope)"));
            }
        }
        if (rising) {
            return Sorter.topK(list, k, (a, b) -> Double.compare(a.getValue(), b.getValue()));
        }
        return Sorter.topK(list, k, (a, b) -> Double.compare(b.getValue(), a.getValue()));
    }

    public List<RankEntry> shortageLocations(Inventory inventory, int k) {
        List<RankEntry> list = new ArrayList<>();
        for (Store store : inventory.getStores()) {
            long unmet = storeUnmet.getOrDefault(store.getId(), 0L);
            int belowNow = inventory.findStoreProductsBelowReorderLevel(store.getId()).size();
            long sold = storeTotals.getOrDefault(store.getId(), 0L);
            double unmetRate = sold + unmet == 0 ? 0 : unmet * 100.0 / (sold + unmet);
            list.add(new RankEntry(store.getId(), unmet,
                    String.format("units of unmet demand (%.1f%% of demand), %d product(s) below reorder level now", unmetRate, belowNow)));
        }
        return Sorter.topK(list, k, (a, b) -> Double.compare(a.getValue(), b.getValue()));
    }
}
