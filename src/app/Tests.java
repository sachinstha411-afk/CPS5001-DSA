package app;

import allocation.AllocationEngine;
import allocation.AllocationStrategy;
import analysis.DataGenerator;
import analysis.DemandAnalyser;
import analysis.DemandForecaster;
import model.DistributionCentre;
import allocation.FairShareStrategy;
import allocation.FirstComeFirstServedStrategy;
import allocation.GreedyPriorityStrategy;
import inventory.Inventory;
import model.Location;
import model.Product;
import model.RankEntry;
import requests.ReplenishmentRequest;
import structures.RequestQueue;
import requests.RequestStatus;
import network.RoadNetwork;
import model.SalesRecord;
import structures.Searcher;
import structures.Sorter;
import allocation.StockRebalancer;
import model.Store;
import model.Transfer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Tests {
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        mergeSortSortsCorrectly();
        mergeSortIsStable();
        binarySearchFindsAndMisses();
        lowerBoundFindsThreshold();
        topKReturnsLargest();
        heapPollsInPriorityOrder();
        heapRemoveAndUpdateKeepOrder();
        inventoryIndexesStayConsistent();
        belowThresholdMatchesLinearScan();
        productRemovalCleansIndexes();
        allocationNeverExceedsStockOrNeed();
        allocationFavoursUrgentRequests();
        enoughStockFulfilsEveryone();
        nearestCentreIsUsedFirst();
        deliveryTriggersBackorders();
        cancelRemovesFromQueue();
        unavailableProductClosesRequests();
        invalidInputIsRejected();
        demandAnalysisAggregates();
        spikeIsDetected();
        everyStrategyRespectsLimits();
        firstComeFirstServedUsesArrivalOrder();
        fairShareIsFairerThanGreedy();
        forecastFollowsASpike();
        forecastBeatsSimpleAverage();
        rebalancerMovesStockToShortCentre();
        dijkstraFindsShortestPath();
        roadNetworkIsConnected();
        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }

    private static void mergeSortSortsCorrectly() {
        Random random = new Random(1);
        Integer[] values = new Integer[1000];
        for (int i = 0; i < values.length; i++) {
            values[i] = random.nextInt(500) - 250;
        }
        Sorter.mergeSort(values, (a, b) -> Integer.compare(a, b));
        boolean ok = true;
        for (int i = 1; i < values.length; i++) {
            ok &= values[i - 1] <= values[i];
        }
        Integer[] empty = new Integer[0];
        Sorter.mergeSort(empty, (a, b) -> Integer.compare(a, b));
        check("merge sort orders 1000 random values and handles empty input", ok);
    }

    private static void mergeSortIsStable() {
        List<RankEntry> list = new ArrayList<>();
        list.add(new RankEntry("a", 1));
        list.add(new RankEntry("b", 0));
        list.add(new RankEntry("c", 1));
        list.add(new RankEntry("d", 0));
        Sorter.mergeSort(list, (a, b) -> Double.compare(a.getValue(), b.getValue()));
        check("merge sort is stable", list.get(0).getKey().equals("b") && list.get(1).getKey().equals("d")
                && list.get(2).getKey().equals("a") && list.get(3).getKey().equals("c"));
    }

    private static void binarySearchFindsAndMisses() {
        String[] codes = {"A1", "B2", "C3", "D4", "E5"};
        check("binary search finds present keys", Searcher.binarySearch(codes, "D4") == 3
                && Searcher.binarySearch(codes, "A1") == 0);
        check("binary search returns -1 for missing keys", Searcher.binarySearch(codes, "C4") == -1);
    }

    private static void lowerBoundFindsThreshold() {
        int[] sorted = {1, 3, 3, 5, 9};
        check("lower bound gives count of values below threshold", Searcher.lowerBound(sorted, 3) == 1
                && Searcher.lowerBound(sorted, 6) == 4 && Searcher.lowerBound(sorted, 100) == 5 && Searcher.lowerBound(sorted, 0) == 0);
    }

    private static void topKReturnsLargest() {
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            values.add((i * 37) % 100);
        }
        List<Integer> top = Sorter.topK(values, 3, (a, b) -> Integer.compare(a, b));
        check("top-k returns the k largest in descending order", top.size() == 3 && top.get(0) == 99 && top.get(1) == 98 && top.get(2) == 97);
    }

    private static ReplenishmentRequest request(int id, int priority, int stock, double demand, int deadline) {
        ReplenishmentRequest r = new ReplenishmentRequest(id, "S", "P", 10, stock, priority, id, demand, deadline);
        r.computeScore(0);
        return r;
    }

    private static void heapPollsInPriorityOrder() {
        Random random = new Random(7);
        RequestQueue queue = new RequestQueue();
        for (int i = 0; i < 500; i++) {
            queue.add(request(i, 1 + random.nextInt(5), random.nextInt(40), 1 + random.nextInt(20), random.nextInt(10)));
        }
        double last = Double.MAX_VALUE;
        boolean ok = true;
        while (!queue.isEmpty()) {
            double score = queue.poll().getScore();
            ok &= score <= last;
            last = score;
        }
        check("indexed heap polls 500 requests in descending score order", ok);
    }

    private static void heapRemoveAndUpdateKeepOrder() {
        RequestQueue queue = new RequestQueue();
        List<ReplenishmentRequest> list = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            ReplenishmentRequest r = request(i, 1 + i % 5, i, 5, 5);
            list.add(r);
            queue.add(r);
        }
        queue.remove(10);
        queue.remove(0);
        ReplenishmentRequest boosted = list.get(30);
        boosted.setPriority(5);
        boosted.setExpectedDailyDemand(500);
        boosted.computeScore(5);
        queue.update(30);
        boolean ok = queue.size() == 48 && !queue.contains(10) && queue.peek().getId() == 30;
        double last = Double.MAX_VALUE;
        while (!queue.isEmpty()) {
            double score = queue.poll().getScore();
            ok &= score <= last;
            last = score;
        }
        check("heap remove and update keep heap order", ok);
    }

    private static Inventory smallInventory() {
        Inventory inventory = new Inventory();
        inventory.addProduct(new Product("P1", "Milk", "Dairy", "SUP1", 1));
        inventory.addProduct(new Product("P2", "Bread", "Bakery", "SUP1", 1));
        inventory.addProduct(new Product("P3", "Cheese", "Dairy", "SUP1", 1));
        inventory.addCentre(new DistributionCentre("DC1", "Near", 0, 0));
        inventory.addCentre(new DistributionCentre("DC2", "Far", 100, 100));
        inventory.addStore(new Store("S1", "One", "R", 1, 1));
        inventory.addStore(new Store("S2", "Two", "R", 2, 2));
        inventory.addStore(new Store("S3", "Three", "R", 3, 3));
        return inventory;
    }

    private static void inventoryIndexesStayConsistent() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 100);
        inventory.setCentreStock("DC2", "P1", 50);
        inventory.adjustCentreStock("DC1", "P1", -100);
        check("total stock and holder index update together", inventory.getTotalCentreStock("P1") == 50
                && inventory.findCentresHolding("P1").size() == 1 && inventory.findCentresHolding("P1").get(0).getId().equals("DC2"));
        check("category index groups products", inventory.findByCategory("Dairy").size() == 2 && inventory.findByCategory("Toys").isEmpty());
        check("hash and binary lookups agree", inventory.findByCode("P3") == inventory.findByCodeBinarySearch("P3")
                && inventory.findByCodeBinarySearch("P9") == null);
    }

    private static void belowThresholdMatchesLinearScan() {
        Random random = new Random(3);
        Inventory inventory = new Inventory();
        inventory.addCentre(new DistributionCentre("DC1", "C", 0, 0));
        for (int i = 0; i < 300; i++) {
            inventory.addProduct(new Product("P" + i, "Item", "Cat", "SUP", 1));
            inventory.setCentreStock("DC1", "P" + i, random.nextInt(200));
        }
        int expected = 0;
        for (Product p : inventory.getProducts()) {
            if (inventory.getTotalCentreStock(p.getCode()) < 75) {
                expected++;
            }
        }
        int first = inventory.findBelowThreshold(75).size();
        inventory.setCentreStock("DC1", "P0", 0);
        inventory.setCentreStock("DC1", "P1", 199);
        int expectedAfter = 0;
        for (Product p : inventory.getProducts()) {
            if (inventory.getTotalCentreStock(p.getCode()) < 75) {
                expectedAfter++;
            }
        }
        check("below-threshold search matches a linear scan, also after updates", first == expected
                && inventory.findBelowThreshold(75).size() == expectedAfter);
    }

    private static void productRemovalCleansIndexes() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 10);
        inventory.setStoreStock("S1", "P1", 5);
        inventory.removeProduct("P1");
        check("removing a product cleans every index", inventory.findByCode("P1") == null && inventory.findByCodeBinarySearch("P1") == null
                && inventory.findCentresHolding("P1").isEmpty() && inventory.getStore("S1").getStock("P1") == 0
                && inventory.findByCategory("Dairy").size() == 1);
    }

    private static void allocationNeverExceedsStockOrNeed() {
        Random random = new Random(11);
        boolean ok = true;
        for (int trial = 0; trial < 200; trial++) {
            Inventory inventory = smallInventory();
            int available = random.nextInt(300);
            if (available > 0) {
                inventory.setCentreStock("DC1", "P1", available);
            }
            AllocationEngine engine = new AllocationEngine(inventory, null, 0);
            for (String store : new String[]{"S1", "S2", "S3"}) {
                engine.submit(store, "P1", 1 + random.nextInt(150), 1 + random.nextInt(5), random.nextInt(30), random.nextInt(5));
            }
            List<ReplenishmentRequest> ordered = engine.getOpenRequestsInPriorityOrder();
            int[] shares = engine.computeShares(ordered, available);
            int sum = 0;
            int totalNeed = 0;
            for (int i = 0; i < shares.length; i++) {
                ok &= shares[i] >= 0 && shares[i] <= ordered.get(i).getRemaining();
                sum += shares[i];
                totalNeed += ordered.get(i).getRemaining();
            }
            ok &= sum == Math.min(available, totalNeed);
            engine.processAll();
            ok &= inventory.getTotalCentreStock("P1") == available - sum;
        }
        check("allocation uses all stock it can, never over-allocates (200 random cases)", ok);
    }

    private static void allocationFavoursUrgentRequests() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 100);
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        ReplenishmentRequest urgent = engine.submit("S1", "P1", 100, 5, 20, 0);
        ReplenishmentRequest relaxed = engine.submit("S2", "P1", 100, 1, 2, 7);
        inventory.setStoreStock("S2", "P1", 50);
        engine.processAll();
        check("urgent request gets more than relaxed request when stock is short",
                urgent.getQuantityAllocated() > relaxed.getQuantityAllocated() && relaxed.getQuantityAllocated() > 0);
    }

    private static void enoughStockFulfilsEveryone() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 1000);
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        engine.submit("S1", "P1", 100, 3, 5, 2);
        engine.submit("S2", "P1", 200, 1, 5, 2);
        engine.processAll();
        check("with enough stock every request is fulfilled", engine.getQueueSize() == 0 && inventory.getTotalCentreStock("P1") == 700
                && inventory.getStore("S2").getStock("P1") == 200);
    }

    private static void nearestCentreIsUsedFirst() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 30);
        inventory.setCentreStock("DC2", "P1", 100);
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        engine.submit("S1", "P1", 50, 3, 5, 2);
        engine.processAll();
        check("nearest centre is emptied before the further one", inventory.getCentre("DC1").getStock("P1") == 0
                && inventory.getCentre("DC2").getStock("P1") == 80);
    }

    private static void deliveryTriggersBackorders() {
        Inventory inventory = smallInventory();
        inventory.setCentreStock("DC1", "P1", 10);
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        ReplenishmentRequest r = engine.submit("S1", "P1", 50, 3, 5, 2);
        engine.processAll();
        boolean partial = r.getStatus() == RequestStatus.PARTIALLY_FULFILLED && engine.getQueueSize() == 1;
        engine.receiveDelivery("DC2", "P1", 100);
        check("partial fill becomes a backorder and a delivery completes it", partial && r.getStatus() == RequestStatus.FULFILLED
                && engine.getQueueSize() == 0 && inventory.getTotalCentreStock("P1") == 60);
    }

    private static void cancelRemovesFromQueue() {
        Inventory inventory = smallInventory();
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        ReplenishmentRequest a = engine.submit("S1", "P1", 50, 5, 5, 0);
        engine.submit("S2", "P1", 50, 1, 5, 5);
        boolean cancelled = engine.cancel(a.getId());
        check("cancel removes request and second cancel fails", cancelled && !engine.cancel(a.getId())
                && engine.getQueueSize() == 1 && a.getStatus() == RequestStatus.CANCELLED);
    }

    private static void unavailableProductClosesRequests() {
        Inventory inventory = smallInventory();
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        engine.submit("S1", "P2", 50, 5, 5, 0);
        engine.submit("S2", "P2", 50, 1, 5, 5);
        engine.submit("S3", "P1", 50, 1, 5, 5);
        int closed = engine.markProductUnavailable("P2");
        ReplenishmentRequest later = engine.submit("S3", "P2", 10, 3, 5, 5);
        check("unavailable product closes only its own requests", closed == 2 && engine.getQueueSize() == 1
                && later.getStatus() == RequestStatus.UNAVAILABLE);
    }

    private static void invalidInputIsRejected() {
        Inventory inventory = smallInventory();
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        int errors = 0;
        try {
            engine.submit("S1", "P1", 0, 3, 5, 1);
        } catch (IllegalArgumentException e) {
            errors++;
        }
        try {
            engine.submit("S1", "P1", 10, 9, 5, 1);
        } catch (IllegalArgumentException e) {
            errors++;
        }
        try {
            engine.submit("NOPE", "P1", 10, 3, 5, 1);
        } catch (IllegalArgumentException e) {
            errors++;
        }
        try {
            inventory.adjustCentreStock("DC1", "P1", -5);
        } catch (IllegalArgumentException e) {
            errors++;
        }
        try {
            inventory.addProduct(new Product("P1", "Dup", "Dairy", "S", 1));
        } catch (IllegalArgumentException e) {
            errors++;
        }
        check("invalid quantities, priorities, ids, negative stock and duplicates are rejected", errors == 5);
    }

    private static void demandAnalysisAggregates() {
        DemandAnalyser analyser = new DemandAnalyser(14);
        analyser.record(new SalesRecord("S1", "P1", 0, 10, 0));
        analyser.record(new SalesRecord("S1", "P1", 1, 20, 5));
        analyser.record(new SalesRecord("S2", "P1", 1, 30, 0));
        analyser.record(new SalesRecord("S2", "P2", 3, 4, 0));
        List<RankEntry> ranking = analyser.rankProductsByDemand();
        check("aggregation totals and ranking are correct", analyser.totalSold("P1") == 60 && ranking.get(0).getKey().equals("P1")
                && analyser.lowDemandProducts(1).get(0).getKey().equals("P2")
                && Math.abs(analyser.relativeStoreDemand("S2", "P1") - 1.0) < 1e-9);
    }

    private static List<ReplenishmentRequest> exampleRequests() {
        Inventory inventory = smallInventory();
        AllocationEngine engine = new AllocationEngine(inventory, null, 0);
        inventory.setStoreStock("S2", "P1", 40);
        engine.submit("S2", "P1", 100, 1, 5, 6);
        engine.submit("S1", "P1", 150, 5, 30, 1);
        engine.submit("S3", "P1", 120, 3, 20, 2);
        return engine.getOpenRequestsInPriorityOrder();
    }

    private static void everyStrategyRespectsLimits() {
        Random random = new Random(21);
        AllocationStrategy[] strategies = {new FairShareStrategy(null, 3), new GreedyPriorityStrategy(), new FirstComeFirstServedStrategy()};
        boolean ok = true;
        for (int trial = 0; trial < 100; trial++) {
            List<ReplenishmentRequest> ordered = exampleRequests();
            int available = random.nextInt(500);
            for (AllocationStrategy strategy : strategies) {
                int[] shares = strategy.allocate(ordered, available);
                int sum = 0;
                for (int i = 0; i < shares.length; i++) {
                    ok &= shares[i] >= 0 && shares[i] <= ordered.get(i).getRemaining();
                    sum += shares[i];
                }
                ok &= sum == Math.min(available, 370);
            }
        }
        check("all three strategies use all stock they can and never over-allocate", ok);
    }

    private static void firstComeFirstServedUsesArrivalOrder() {
        List<ReplenishmentRequest> ordered = exampleRequests();
        int[] shares = new FirstComeFirstServedStrategy().allocate(ordered, 120);
        int earliest = 0;
        for (int i = 1; i < ordered.size(); i++) {
            if (ordered.get(i).getCreatedAt() < ordered.get(earliest).getCreatedAt()) {
                earliest = i;
            }
        }
        check("first come first served gives everything to the earliest request", shares[earliest] == 100 && shares[0] + shares[1] + shares[2] == 120);
    }

    private static void fairShareIsFairerThanGreedy() {
        List<ReplenishmentRequest> ordered = exampleRequests();
        int[] fair = new FairShareStrategy(null, 3).allocate(ordered, 200);
        int[] greedy = new GreedyPriorityStrategy().allocate(ordered, 200);
        int fairMin = Integer.MAX_VALUE;
        int greedyMin = Integer.MAX_VALUE;
        for (int i = 0; i < fair.length; i++) {
            fairMin = Math.min(fairMin, fair[i]);
            greedyMin = Math.min(greedyMin, greedy[i]);
        }
        check("fair share gives every store something, greedy leaves one with nothing", fairMin > 0 && greedyMin == 0);
    }

    private static DemandAnalyser steadyThenSpike(int days, int spikeFrom) {
        DemandAnalyser analyser = new DemandAnalyser(days);
        Random random = new Random(9);
        for (int d = 0; d < days; d++) {
            analyser.record(new SalesRecord("S1", "STEADY", d, 18 + random.nextInt(5), 0));
            analyser.record(new SalesRecord("S1", "SPIKE", d, d >= spikeFrom ? 60 : 18 + random.nextInt(5), 0));
        }
        return analyser;
    }

    private static void forecastFollowsASpike() {
        DemandAnalyser analyser = steadyThenSpike(140, 133);
        DemandForecaster forecaster = new DemandForecaster(analyser);
        double steady = forecaster.forecastTotal("STEADY", 140, 7) / 7;
        double spike = forecaster.forecastTotal("SPIKE", 140, 7) / 7;
        check("forecast stays near 20/day for a steady product and rises for a spiking one",
                steady > 15 && steady < 25 && spike > 40 && forecaster.isSpiking("SPIKE", 140) && !forecaster.isSpiking("STEADY", 140));
    }

    private static void forecastBeatsSimpleAverage() {
        Inventory inventory = new Inventory();
        DemandAnalyser analyser = new DemandAnalyser(364);
        DataGenerator generator = new DataGenerator(42);
        generator.buildNetwork(inventory, 3, 20, 150);
        generator.generateSales(analyser, 364, 25);
        double[] result = new DemandForecaster(analyser).backtest(28, 2.0);
        check(String.format("forecast error %.1f%% is lower than the simple average's %.1f%%", result[0], result[1]), result[0] < result[1]);
    }

    private static void rebalancerMovesStockToShortCentre() {
        Inventory inventory = smallInventory();
        DemandAnalyser analyser = steadyThenSpike(70, 100);
        inventory.addProduct(new Product("STEADY", "Steady", "Test", "SUP1", 1));
        inventory.addProduct(new Product("SPIKE", "Spike", "Test", "SUP1", 1));
        inventory.setCentreStock("DC2", "STEADY", 1000);
        StockRebalancer rebalancer = new StockRebalancer(inventory, analyser, new DemandForecaster(analyser));
        List<Transfer> plan = rebalancer.plan(70, 7);
        int before = inventory.getTotalCentreStock("STEADY");
        rebalancer.apply(plan);
        boolean movedToNear = inventory.getCentre("DC1").getStock("STEADY") > 100;
        check("rebalancer moves stock to the centre whose stores need it, total unchanged",
                !plan.isEmpty() && movedToNear && inventory.getTotalCentreStock("STEADY") == before);
    }

    private static void dijkstraFindsShortestPath() {
        Inventory inventory = smallInventory();
        RoadNetwork roads = new RoadNetwork();
        for (Location l : new Location[]{inventory.getCentre("DC1"), inventory.getStore("S1"), inventory.getStore("S2"), inventory.getStore("S3")}) {
            roads.addLocation(l);
        }
        roads.addRoad("DC1", "S1", 10);
        roads.addRoad("S1", "S3", 10);
        roads.addRoad("DC1", "S2", 4);
        roads.addRoad("S2", "S3", 5);
        List<String> path = roads.shortestPath("DC1", "S3");
        check("Dijkstra picks the cheaper route DC1 > S2 > S3 (9) over DC1 > S1 > S3 (20)",
                roads.roadDistance("DC1", "S3") == 9 && path.size() == 3 && path.get(1).equals("S2"));
    }

    private static void roadNetworkIsConnected() {
        Inventory inventory = new Inventory();
        DataGenerator generator = new DataGenerator(5);
        generator.buildNetwork(inventory, 5, 60, 10);
        RoadNetwork roads = RoadNetwork.build(inventory, 2);
        check("generated road network connects all " + roads.getLocationCount() + " locations",
                roads.reachableFrom("DC01").size() == roads.getLocationCount());
    }

    private static void spikeIsDetected() {
        DemandAnalyser analyser = new DemandAnalyser(35);
        Random random = new Random(5);
        for (int d = 0; d < 35; d++) {
            analyser.record(new SalesRecord("S1", "STEADY", d, 10 + random.nextInt(3), 0));
            analyser.record(new SalesRecord("S1", "SPIKE", d, d >= 28 ? 40 : 10 + random.nextInt(3), 0));
        }
        List<RankEntry> spikes = analyser.demandSpikes(7, 28, 3, 1.5, 1);
        check("spike detection flags only the spiking product", spikes.size() == 1 && spikes.get(0).getKey().equals("SPIKE"));
    }
}
