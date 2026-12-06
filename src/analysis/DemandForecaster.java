package analysis;

import model.RankEntry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DemandForecaster {
    private final DemandAnalyser analyser;
    private final Map<String, double[]> seasonalCache = new HashMap<>();
    private final double[] weekdayIndex = new double[7];

    public DemandForecaster(DemandAnalyser analyser) {
        this.analyser = analyser;
        List<RankEntry> weekdays = analyser.weekdayPattern();
        double total = 0;
        for (RankEntry entry : weekdays) {
            total += entry.getValue();
        }
        for (int i = 0; i < 7; i++) {
            weekdayIndex[i] = total == 0 ? 1 : weekdays.get(i).getValue() / (total / 7);
        }
    }

    public double forecastDaily(String code, int asOfDay, int targetDay) {
        double weekday = weekdayIndex[((targetDay % 7) + 7) % 7];
        if (isSpiking(code, asOfDay) && targetDay - asOfDay < 7) {
            return average(code, asOfDay - 7, asOfDay) * weekday;
        }
        double level = deseasonalisedAverage(code, asOfDay - 56, asOfDay);
        double season = seasonalIndex(code, monthOf(targetDay));
        return Math.max(0, level * season * weekday);
    }

    public double forecastDaily(String storeId, String code, int asOfDay, int targetDay) {
        return forecastDaily(code, asOfDay, targetDay) * analyser.storeShare(storeId, code);
    }

    public double forecastTotal(String code, int asOfDay, int daysAhead) {
        double total = 0;
        for (int d = 0; d < daysAhead; d++) {
            total += forecastDaily(code, asOfDay, asOfDay + d);
        }
        return total;
    }

    public double forecastTotal(String storeId, String code, int asOfDay, int daysAhead) {
        return forecastTotal(code, asOfDay, daysAhead) * analyser.storeShare(storeId, code);
    }

    public boolean isSpiking(String code, int asOfDay) {
        double recent = average(code, asOfDay - 7, asOfDay);
        double baseline = average(code, asOfDay - 35, asOfDay - 7);
        return baseline > 0 && recent >= 1.5 * baseline;
    }

    private double deseasonalisedAverage(String code, int from, int to) {
        from = Math.max(0, from);
        to = Math.min(analyser.getDays(), to);
        if (to <= from) {
            return 0;
        }
        double[] daily = analyser.dailySeries(code, from, to);
        double sum = 0;
        for (int i = 0; i < daily.length; i++) {
            sum += daily[i] / Math.max(0.2, seasonalIndex(code, monthOf(from + i)));
        }
        return sum / daily.length;
    }

    private double average(String code, int from, int to) {
        from = Math.max(0, from);
        to = Math.min(analyser.getDays(), to);
        if (to <= from) {
            return 0;
        }
        double sum = 0;
        for (double v : analyser.dailySeries(code, from, to)) {
            sum += v;
        }
        return sum / (to - from);
    }

    private double seasonalIndex(String code, int month) {
        double[] monthly = seasonalCache.get(code);
        if (monthly == null) {
            monthly = analyser.monthlyDailyAverages(code);
            seasonalCache.put(code, monthly);
        }
        double yearly = analyser.averageDailyDemand(code);
        if (yearly == 0 || monthly[month] == 0) {
            return 1;
        }
        return monthly[month] / yearly;
    }

    private int monthOf(int day) {
        int days = analyser.getDays();
        int inYear = ((day % days) + days) % days;
        return inYear * 12 / days;
    }

    public double[] backtest(int horizon, double minAverageDaily) {
        double forecastError = 0;
        double naiveError = 0;
        double actualTotal = 0;
        for (int asOf = 84; asOf + horizon <= analyser.getDays(); asOf += 28) {
            for (RankEntry product : analyser.rankProductsByDemand()) {
                String code = product.getKey();
                if (analyser.averageDailyDemand(code) < minAverageDaily) {
                    continue;
                }
                double naive = average(code, 0, asOf) * horizon;
                double predicted = forecastTotal(code, asOf, horizon);
                double actual = 0;
                for (double v : analyser.dailySeries(code, asOf, asOf + horizon)) {
                    actual += v;
                }
                forecastError += Math.abs(predicted - actual);
                naiveError += Math.abs(naive - actual);
                actualTotal += actual;
            }
        }
        if (actualTotal == 0) {
            return new double[]{0, 0};
        }
        return new double[]{forecastError / actualTotal * 100, naiveError / actualTotal * 100};
    }
}
