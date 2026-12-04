package allocation;

import model.Allocation;
import analysis.DemandAnalyser;
import analysis.DemandForecaster;
import model.DistributionCentre;
import inventory.Inventory;
import model.Product;
import model.RankEntry;
import requests.ReplenishmentRequest;
import structures.RequestQueue;
import requests.RequestStatus;
import network.RoadNetwork;
import structures.Sorter;
import model.Store;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AllocationEngine {
    private static final Comparator<ReplenishmentRequest> BY_PRIORITY = (a, b) -> {
        if (a.getScore() != b.getScore()) {
            return Double.compare(b.getScore(), a.getScore());
        }
        return Long.compare(a.getCreatedAt(), b.getCreatedAt());
    };

    private final Inventory inventory;
    private final DemandAnalyser analyser;
    private final RequestQueue queue = new RequestQueue();
    private final Map<Integer, ReplenishmentRequest> requests = new HashMap<>();
    private final Map<String, Set<Integer>> openByProduct = new HashMap<>();
    private final Map<String, Set<Integer>> openByStore = new HashMap<>();
    private final Map<String, Integer> openByStoreAndProduct = new HashMap<>();
    private final List<Allocation> allocations = new ArrayList<>();
    private int currentDay;
    private int nextId = 1;
    private long clock;
    private AllocationStrategy strategy;
    private DemandForecaster forecaster;
    private RoadNetwork roads;

    public AllocationEngine(Inventory inventory, DemandAnalyser analyser, int startDay) {
        this.inventory = inventory;
        this.analyser = analyser;
        this.currentDay = startDay;
        this.strategy = new FairShareStrategy(analyser, 3);
    }

    public ReplenishmentRequest submit(String storeId, String code, int quantity, int priority, double expectedDailyDemand, int deadlineDay) {
        Store store = inventory.getStore(storeId);
        Product product = inventory.getProduct(code);
        if (store == null || product == null) {
            throw new IllegalArgumentException("Unknown store or product: " + storeId + " " + code);
        }
        ReplenishmentRequest request = new ReplenishmentRequest(nextId++, storeId, code, quantity, store.getStock(code),
                priority, clock++, expectedDailyDemand, deadlineDay);
        requests.put(request.getId(), request);
        if (!product.isAvailable()) {
            request.setStatus(RequestStatus.UNAVAILABLE);
            return request;
        }
        request.computeScore(currentDay);
        track(request);
        return request;
    }

    public List<ReplenishmentRequest> submitForLowStock(String storeId) {
        Store store = inventory.getStore(storeId);
        List<ReplenishmentRequest> created = new ArrayList<>();
        for (String code : inventory.findStoreProductsBelowReorderLevel(storeId)) {
            if (openByStoreAndProduct.containsKey(storeId + "|" + code)) {
                continue;
            }
            int stock = store.getStock(code);
            int reorder = store.getReorderLevel(code);
            double expected;
            if (forecaster != null) {
                expected = Math.max(0.5, forecaster.forecastTotal(storeId, code, currentDay, 7) / 7);
            } else if (analyser != null) {
                expected = Math.max(0.5, analyser.averageDailyDemand(storeId, code));
            } else {
                expected = reorder / 5.0;
            }
            int target = Math.max(reorder * 2, (int) Math.ceil(expected * 7));
            int quantity = Math.max(1, target - stock);
            int priority = stock == 0 ? 5 : stock < reorder / 2 ? 4 : 3;
            int deadline = currentDay + Math.min(7, Math.max(1, (int) (stock / expected)));
            created.add(submit(storeId, code, quantity, priority, expected, deadline));
        }
        return created;
    }

    public int submitForAllLowStock() {
        int count = 0;
        for (Store store : new ArrayList<>(inventory.getStores())) {
            count += submitForLowStock(store.getId()).size();
        }
        return count;
    }

    public boolean cancel(int requestId) {
        ReplenishmentRequest request = requests.get(requestId);
        if (request == null || !request.isOpen()) {
            return false;
        }
        queue.remove(requestId);
        untrack(request);
        request.setStatus(RequestStatus.CANCELLED);
        return true;
    }

    public boolean escalate(int requestId, int newPriority) {
        ReplenishmentRequest request = requests.get(requestId);
        if (request == null || !request.isOpen()) {
            return false;
        }
        request.setPriority(newPriority);
        request.computeScore(currentDay);
        return queue.update(requestId);
    }

    public boolean updateExpectedDemand(int requestId, double newDailyDemand) {
        ReplenishmentRequest request = requests.get(requestId);
        if (request == null || !request.isOpen()) {
            return false;
        }
        request.setExpectedDailyDemand(newDailyDemand);
        request.computeScore(currentDay);
        return queue.update(requestId);
    }

    public boolean demandSurge(String storeId, String code, double factor) {
        Integer id = openByStoreAndProduct.get(storeId + "|" + code);
        if (id == null) {
            return false;
        }
        ReplenishmentRequest request = requests.get(id);
        return updateExpectedDemand(id, request.getExpectedDailyDemand() * factor);
    }

    public void advanceDay() {
        currentDay++;
        for (ReplenishmentRequest request : queue.snapshot()) {
            request.computeScore(currentDay);
        }
        queue.rebuild();
    }

    public ReplenishmentRequest processNext() {
        if (queue.isEmpty()) {
            return null;
        }
        ReplenishmentRequest request = queue.poll();
        int available = inventory.getTotalCentreStock(request.getProductCode());
        dispatch(request, Math.min(available, request.getRemaining()));
        if (request.isOpen()) {
            queue.add(request);
        } else {
            untrack(request);
        }
        return request;
    }

    public int processAll() {
        List<ReplenishmentRequest> ordered = new ArrayList<>();
        while (!queue.isEmpty()) {
            ordered.add(queue.poll());
        }
        Map<String, List<ReplenishmentRequest>> byProduct = new HashMap<>();
        for (ReplenishmentRequest request : ordered) {
            if (!byProduct.containsKey(request.getProductCode())) {
                byProduct.put(request.getProductCode(), new ArrayList<>());
            }
            byProduct.get(request.getProductCode()).add(request);
        }
        int total = 0;
        for (Map.Entry<String, List<ReplenishmentRequest>> entry : byProduct.entrySet()) {
            total += allocateProduct(entry.getKey(), entry.getValue());
        }
        for (ReplenishmentRequest request : ordered) {
            if (request.isOpen()) {
                queue.add(request);
            } else {
                untrack(request);
            }
        }
        return total;
    }

    public int reprocessProduct(String code) {
        Set<Integer> ids = openByProduct.get(code);
        if (ids == null) {
            return 0;
        }
        List<ReplenishmentRequest> list = new ArrayList<>();
        for (int id : new ArrayList<>(ids)) {
            list.add(queue.remove(id));
        }
        Sorter.mergeSort(list, BY_PRIORITY);
        int total = allocateProduct(code, list);
        for (ReplenishmentRequest request : list) {
            if (request.isOpen()) {
                queue.add(request);
            } else {
                untrack(request);
            }
        }
        return total;
    }

    public int receiveDelivery(String centreId, String code, int quantity) {
        inventory.adjustCentreStock(centreId, code, quantity);
        return reprocessProduct(code);
    }

    public int markProductUnavailable(String code) {
        Product product = inventory.getProduct(code);
        if (product == null) {
            return 0;
        }
        product.setAvailable(false);
        Set<Integer> ids = openByProduct.get(code);
        if (ids == null) {
            return 0;
        }
        int count = 0;
        for (int id : new ArrayList<>(ids)) {
            ReplenishmentRequest request = queue.remove(id);
            untrack(request);
            request.setStatus(RequestStatus.UNAVAILABLE);
            count++;
        }
        return count;
    }

    public void markProductAvailable(String code) {
        Product product = inventory.getProduct(code);
        if (product != null) {
            product.setAvailable(true);
        }
    }

    public void centreRunsOut(String centreId, String code) {
        inventory.setCentreStock(centreId, code, 0);
    }

    public int removeStore(String storeId) {
        int cancelled = 0;
        Set<Integer> ids = openByStore.get(storeId);
        if (ids != null) {
            for (int id : new ArrayList<>(ids)) {
                if (cancel(id)) {
                    cancelled++;
                }
            }
        }
        inventory.removeStore(storeId);
        return cancelled;
    }

    public int removeProduct(String code) {
        int closed = markProductUnavailable(code);
        inventory.removeProduct(code);
        return closed;
    }

    public int allocateProduct(String code, List<ReplenishmentRequest> ordered) {
        int available = inventory.getTotalCentreStock(code);
        if (available == 0 || ordered.isEmpty()) {
            return 0;
        }
        int[] shares = computeShares(ordered, available);
        int total = 0;
        for (int i = 0; i < ordered.size(); i++) {
            if (shares[i] > 0) {
                total += dispatch(ordered.get(i), shares[i]);
            }
        }
        return total;
    }

    public int[] computeShares(List<ReplenishmentRequest> ordered, int available) {
        return strategy.allocate(ordered, available);
    }

    private int dispatch(ReplenishmentRequest request, int quantity) {
        Store store = inventory.getStore(request.getStoreId());
        String code = request.getProductCode();
        int toSend = quantity;
        List<DistributionCentre> sources = inventory.findCentresHoldingByDistance(code, store);
        if (roads != null) {
            Sorter.mergeSort(sources, (a, b) -> Double.compare(roads.roadDistance(a.getId(), store.getId()), roads.roadDistance(b.getId(), store.getId())));
        }
        for (DistributionCentre centre : sources) {
            if (toSend == 0) {
                break;
            }
            int take = Math.min(centre.getStock(code), toSend);
            if (take <= 0) {
                continue;
            }
            inventory.adjustCentreStock(centre.getId(), code, -take);
            inventory.adjustStoreStock(store.getId(), code, take);
            request.allocate(take);
            allocations.add(new Allocation(request.getId(), store.getId(), centre.getId(), code, take, currentDay));
            toSend -= take;
        }
        return quantity - toSend;
    }

    private void track(ReplenishmentRequest request) {
        queue.add(request);
        addToIndex(openByProduct, request.getProductCode(), request.getId());
        addToIndex(openByStore, request.getStoreId(), request.getId());
        openByStoreAndProduct.put(request.getStoreId() + "|" + request.getProductCode(), request.getId());
    }

    private void untrack(ReplenishmentRequest request) {
        removeFromIndex(openByProduct, request.getProductCode(), request.getId());
        removeFromIndex(openByStore, request.getStoreId(), request.getId());
        openByStoreAndProduct.remove(request.getStoreId() + "|" + request.getProductCode());
    }

    private void addToIndex(Map<String, Set<Integer>> index, String key, int id) {
        if (!index.containsKey(key)) {
            index.put(key, new HashSet<>());
        }
        index.get(key).add(id);
    }

    private void removeFromIndex(Map<String, Set<Integer>> index, String key, int id) {
        Set<Integer> ids = index.get(key);
        if (ids != null) {
            ids.remove(id);
            if (ids.isEmpty()) {
                index.remove(key);
            }
        }
    }

    public List<RankEntry> storesWithGreatestRequirements(int k) {
        Map<String, Integer> totals = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (ReplenishmentRequest request : queue.snapshot()) {
            String store = request.getStoreId();
            totals.put(store, totals.getOrDefault(store, 0) + request.getRemaining());
            counts.put(store, counts.getOrDefault(store, 0) + 1);
        }
        List<RankEntry> list = new ArrayList<>();
        for (String store : totals.keySet()) {
            list.add(new RankEntry(store, totals.get(store), "units outstanding across " + counts.get(store) + " requests"));
        }
        return Sorter.topK(list, k, (a, b) -> Double.compare(a.getValue(), b.getValue()));
    }

    public List<ReplenishmentRequest> getOpenRequestsInPriorityOrder() {
        List<ReplenishmentRequest> list = queue.snapshot();
        Sorter.mergeSort(list, BY_PRIORITY);
        return list;
    }

    public List<ReplenishmentRequest> getOpenRequestsForProduct(String code) {
        List<ReplenishmentRequest> list = new ArrayList<>();
        Set<Integer> ids = openByProduct.get(code);
        if (ids != null) {
            for (int id : ids) {
                list.add(requests.get(id));
            }
        }
        Sorter.mergeSort(list, BY_PRIORITY);
        return list;
    }

    public ReplenishmentRequest getRequest(int id) { return requests.get(id); }
    public ReplenishmentRequest peekNext() { return queue.isEmpty() ? null : queue.peek(); }
    public List<Allocation> getAllocations() { return allocations; }
    public int getQueueSize() { return queue.size(); }
    public int getCurrentDay() { return currentDay; }
    public void setStrategy(AllocationStrategy strategy) { this.strategy = strategy; }
    public AllocationStrategy getStrategy() { return strategy; }
    public void setForecaster(DemandForecaster forecaster) { this.forecaster = forecaster; }
    public DemandForecaster getForecaster() { return forecaster; }
    public void setRoadNetwork(RoadNetwork roads) { this.roads = roads; }
    public RoadNetwork getRoadNetwork() { return roads; }
}
