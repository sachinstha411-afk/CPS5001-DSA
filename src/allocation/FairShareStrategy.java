package allocation;

import analysis.DemandAnalyser;
import requests.ReplenishmentRequest;
import java.util.List;

public class FairShareStrategy implements AllocationStrategy {
    private final DemandAnalyser analyser;
    private final int coverDays;

    public FairShareStrategy(DemandAnalyser analyser, int coverDays) {
        this.analyser = analyser;
        this.coverDays = coverDays;
    }

    @Override
    public String getName() {
        return "Fair share (critical cover + weighted split)";
    }

    @Override
    public int[] allocate(List<ReplenishmentRequest> ordered, int available) {
        int k = ordered.size();
        int[] give = new int[k];
        int[] need = new int[k];
        int totalNeed = 0;
        for (int i = 0; i < k; i++) {
            need[i] = ordered.get(i).getRemaining();
            totalNeed += need[i];
        }
        if (totalNeed <= available) {
            return need;
        }
        int left = available;
        for (int i = 0; i < k && left > 0; i++) {
            ReplenishmentRequest r = ordered.get(i);
            int critical = (int) Math.ceil(r.getExpectedDailyDemand() * coverDays) - r.getCurrentStock();
            critical = Math.max(0, Math.min(critical, need[i]));
            int given = Math.min(critical, left);
            give[i] = given;
            left -= given;
        }
        double[] weight = new double[k];
        for (int i = 0; i < k; i++) {
            weight[i] = ordered.get(i).getScore() * historicalFactor(ordered.get(i));
        }
        while (left > 0) {
            double weightSum = 0;
            for (int i = 0; i < k; i++) {
                if (give[i] < need[i]) {
                    weightSum += weight[i];
                }
            }
            if (weightSum == 0) {
                break;
            }
            int distributed = 0;
            for (int i = 0; i < k; i++) {
                if (give[i] < need[i]) {
                    int portion = (int) Math.floor(left * weight[i] / weightSum);
                    portion = Math.min(portion, need[i] - give[i]);
                    give[i] += portion;
                    distributed += portion;
                }
            }
            left -= distributed;
            if (distributed == 0) {
                for (int i = 0; i < k && left > 0; i++) {
                    if (give[i] < need[i]) {
                        give[i]++;
                        left--;
                    }
                }
            }
        }
        return give;
    }

    private double historicalFactor(ReplenishmentRequest request) {
        if (analyser == null) {
            return 1.0;
        }
        double relative = analyser.relativeStoreDemand(request.getStoreId(), request.getProductCode());
        return Math.max(0.5, Math.min(2.0, relative));
    }
}
