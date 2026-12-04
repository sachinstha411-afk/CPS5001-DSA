package allocation;

import requests.ReplenishmentRequest;
import java.util.List;

public interface AllocationStrategy {
    String getName();

    int[] allocate(List<ReplenishmentRequest> ordered, int available);
}
