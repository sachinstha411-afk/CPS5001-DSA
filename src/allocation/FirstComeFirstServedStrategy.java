package allocation;

import requests.ReplenishmentRequest;
import structures.Sorter;
import java.util.ArrayList;
import java.util.List;

public class FirstComeFirstServedStrategy implements AllocationStrategy {
    @Override
    public String getName() {
        return "First come, first served";
    }

    @Override
    public int[] allocate(List<ReplenishmentRequest> ordered, int available) {
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            positions.add(i);
        }
        Sorter.mergeSort(positions, (a, b) -> Long.compare(ordered.get(a).getCreatedAt(), ordered.get(b).getCreatedAt()));
        int[] give = new int[ordered.size()];
        int left = available;
        for (int i : positions) {
            give[i] = Math.min(left, ordered.get(i).getRemaining());
            left -= give[i];
        }
        return give;
    }
}
