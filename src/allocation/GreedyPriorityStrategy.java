package allocation;

import requests.ReplenishmentRequest;
import java.util.List;

public class GreedyPriorityStrategy implements AllocationStrategy {
    @Override
    public String getName() {
        return "Greedy by priority score";
    }

    @Override
    public int[] allocate(List<ReplenishmentRequest> ordered, int available) {
        int[] give = new int[ordered.size()];
        int left = available;
        for (int i = 0; i < ordered.size(); i++) {
            give[i] = Math.min(left, ordered.get(i).getRemaining());
            left -= give[i];
        }
        return give;
    }
}
