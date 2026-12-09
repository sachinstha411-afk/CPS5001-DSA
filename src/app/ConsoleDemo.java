package app;

import allocation.AllocationEngine;
import analysis.DataGenerator;
import analysis.DemandAnalyser;
import analysis.DemandForecaster;
import model.DistributionCentre;
import inventory.Inventory;
import model.Product;
import model.RankEntry;
import requests.ReplenishmentRequest;
import network.RoadNetwork;
import allocation.StockRebalancer;
import model.Store;
import model.Transfer;
import java.util.ArrayList;
import java.util.List;

public class ConsoleDemo {
    private static final int CENTRES = 5;
    private static final int STORES = 50;
    private static final int PRODUCTS = 500;
    private static final int DAYS = 364;
    private static final int LINES_PER_STORE_PER_DAY = 25;

    public static void main(String[] args) {
        heading("SETUP: generating simulated network and one year of sales");
        long start = System.currentTimeMillis();
        Inventory inventory = new Inventory();
        DemandAnalyser analyser = new DemandAnalyser(DAYS);
        DataGenerator generator = new DataGenerator(42);
        generator.buildNetwork(inventory, CENTRES, STORES, PRODUCTS);
        generator.generateSales(analyser, DAYS, LINES_PER_STORE_PER_DAY);
        System.out.println(CENTRES + " distribution centres, " + STORES + " stores, " + PRODUCTS + " products, "
                + inventory.getSuppliers().size() + " suppliers, " + inventory.getCategories().size() + " categories");
        System.out.println(analyser.getRecordCount() + " sales records aggregated in " + (System.currentTimeMillis() - start) + " ms");

        AllocationEngine engine = new AllocationEngine(inventory, analyser, DAYS);
        DemandForecaster forecaster = new DemandForecaster(analyser);
        RoadNetwork roads = RoadNetwork.build(inventory, 3);
        engine.setForecaster(forecaster);
        engine.setRoadNetwork(roads);

        inventoryDemo(inventory);
        String backorderProduct = requestDemo(inventory, engine);
        allocationDemo(inventory, engine);
        searchDemo(inventory, analyser, engine);
        demandDemo(inventory, analyser);
        dynamicDemo(inventory, engine, backorderProduct);
        forecastDemo(inventory, analyser, forecaster, roads);
    }

    private static void forecastDemo(Inventory inventory, DemandAnalyser analyser, DemandForecaster forecaster, RoadNetwork roads) {
        heading("7. FORECASTING, PROACTIVE POSITIONING AND ROAD ROUTES");
        for (int horizon : new int[]{7, 14, 28}) {
            double[] result = forecaster.backtest(horizon, 2.0);
            System.out.println(String.format("Backtest %2d days ahead: forecast error %.1f%%, simple average error %.1f%%", horizon, result[0], result[1]));
        }
        for (RankEntry entry : analyser.highDemandProducts(3)) {
            String code = entry.getKey();
            System.out.println(String.format("  %s next 7 days: %.0f units forecast (last year average %.0f)",
                    code, forecaster.forecastTotal(code, DAYS, 7), analyser.averageDailyDemand(code) * 7));
        }
        StockRebalancer rebalancer = new StockRebalancer(inventory, analyser, forecaster);
        rebalancer.setRoadNetwork(roads);
        List<Transfer> plan = rebalancer.plan(DAYS, 7);
        System.out.println("Proactive positioning plan: " + plan.size() + " transfers, largest:");
        for (int i = 0; i < 3 && i < plan.size(); i++) {
            System.out.println("  " + plan.get(i));
        }
        System.out.println("Units moved: " + rebalancer.apply(plan));
        System.out.println("Road network: " + roads.getLocationCount() + " locations, " + roads.getRoadCount() + " roads (adjacency list)");
        List<String> path = roads.shortestPath("DC01", "S0001");
        System.out.println(String.format("Dijkstra DC01 to S0001: %s (%.1f km)", RoadNetwork.pathToText(path), roads.roadDistance("DC01", "S0001")));
    }

    private static void inventoryDemo(Inventory inventory) {
        heading("1. INVENTORY AND DISTRIBUTION NETWORK");
        inventory.addProduct(new Product("P90001", "Organic Oat Milk 1L", "Dairy", "SUP03", 1.85));
        inventory.setCentreStock("DC01", "P90001", 400);
        inventory.setCentreStock("DC03", "P90001", 150);
        System.out.println("Added product: " + inventory.findByCode("P90001"));
        System.out.println("Supplier: " + inventory.getSupplier(inventory.findByCode("P90001").getSupplierId()));
        System.out.println("Hash map lookup P00042: " + inventory.findByCode("P00042"));
        System.out.println("Binary search lookup P00042: " + inventory.findByCodeBinarySearch("P00042"));
        System.out.println("Name search 'oat milk': " + inventory.searchByName("oat milk"));
        System.out.println("Products in category Dairy: " + inventory.findByCategory("Dairy").size());
        System.out.println("Centres holding P90001: " + inventory.findCentresHolding("P90001"));
        System.out.println("Total centre stock of P90001: " + inventory.getTotalCentreStock("P90001"));
        inventory.adjustCentreStock("DC01", "P90001", 250);
        System.out.println("After delivery of 250 to DC01, total: " + inventory.getTotalCentreStock("P90001"));
        List<Product> low = inventory.findBelowThreshold(300);
        System.out.println("Products with total centre stock below 300 units: " + low.size());
        printProducts(inventory, low, 5);
        Store newStore = new Store("S9001", "Store Riverside", "London", 40, 60);
        inventory.addStore(newStore);
        inventory.setStoreStock("S9001", "P90001", 12);
        newStore.setReorderLevel("P90001", 20);
        System.out.println("Added store " + newStore + ", below reorder level: " + inventory.findStoreProductsBelowReorderLevel("S9001"));
        inventory.removeStore("S9001");
        System.out.println("Removed store S9001, exists now: " + (inventory.getStore("S9001") != null));
        inventory.removeProduct("P90001");
        System.out.println("Removed product P90001, exists now: " + (inventory.findByCode("P90001") != null)
                + ", centres holding it: " + inventory.findCentresHolding("P90001"));
    }

    private static String requestDemo(Inventory inventory, AllocationEngine engine) {
        heading("2. STOCK REPLENISHMENT REQUESTS");
        String scarce = "P00007";
        for (DistributionCentre centre : inventory.findCentresHolding(scarce)) {
            engine.centreRunsOut(centre.getId(), scarce);
        }
        inventory.setCentreStock("DC02", scarce, 60);
        System.out.println("Made " + scarce + " scarce: only " + inventory.getTotalCentreStock(scarce) + " units left in the network");

        int created = engine.submitForAllLowStock();
        System.out.println("Stores automatically raised " + created + " requests for products below their reorder level");
        ReplenishmentRequest manual = engine.submit("S0003", "P00012", 80, 5, 25, engine.getCurrentDay());
        System.out.println("Manual urgent request: " + manual);
        System.out.println("Highest priority request now: " + engine.peekNext());
        System.out.println("Top 5 of the priority queue:");
        List<ReplenishmentRequest> ordered = engine.getOpenRequestsInPriorityOrder();
        for (int i = 0; i < 5 && i < ordered.size(); i++) {
            System.out.println("  " + ordered.get(i));
        }
        ReplenishmentRequest toCancel = ordered.get(ordered.size() - 1);
        System.out.println("Cancelling lowest priority request #" + toCancel.getId() + ": " + engine.cancel(toCancel.getId())
                + " -> " + engine.getRequest(toCancel.getId()).getStatus());
        System.out.println("Open requests for scarce product " + scarce + ": " + engine.getOpenRequestsForProduct(scarce).size());
        return scarce;
    }

    private static void allocationDemo(Inventory inventory, AllocationEngine engine) {
        heading("3. STOCK ALLOCATION AND OPTIMISATION");
        System.out.println("Worked example from the brief: one centre has 500 units, five stores need 750 in total");
        Inventory small = new Inventory();
        small.addProduct(new Product("X1", "Bottled Water 6 pack", "Drinks", "SUP01", 2.5));
        small.addCentre(new DistributionCentre("DC01", "Central", 50, 50));
        small.setCentreStock("DC01", "X1", 500);
        String[] ids = {"A", "B", "C", "D", "E"};
        int[] stock = {0, 5, 40, 10, 60};
        int[] qty = {200, 150, 100, 180, 120};
        int[] priority = {5, 4, 2, 3, 1};
        double[] demand = {30, 20, 10, 25, 8};
        int[] deadline = {1, 2, 5, 2, 7};
        AllocationEngine example = new AllocationEngine(small, null, 0);
        List<ReplenishmentRequest> list = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) {
            small.addStore(new Store(ids[i], "Store " + ids[i], "Test", i * 10, 0));
            small.setStoreStock(ids[i], "X1", stock[i]);
            list.add(example.submit(ids[i], "X1", qty[i], priority[i], demand[i], deadline[i]));
        }
        List<ReplenishmentRequest> ordered = example.getOpenRequestsInPriorityOrder();
        int[] shares = example.computeShares(ordered, 500);
        System.out.println(String.format("  %-6s %6s %6s %5s %8s %9s %7s %7s", "Store", "Stock", "Need", "Prio", "Demand", "Deadline", "Score", "Gets"));
        int sum = 0;
        for (int i = 0; i < ordered.size(); i++) {
            ReplenishmentRequest r = ordered.get(i);
            System.out.println(String.format("  %-6s %6d %6d %5d %8.1f %9d %7.1f %7d", r.getStoreId(), r.getCurrentStock(), r.getQuantityRequired(),
                    r.getPriority(), r.getExpectedDailyDemand(), r.getDeadlineDay(), r.getScore(), shares[i]));
            sum += shares[i];
        }
        System.out.println("  Total allocated: " + sum + " of 500");
        example.processAll();
        System.out.println("  After processing, centre stock left: " + small.getTotalCentreStock("X1") + ", requests still open: " + example.getQueueSize());

        System.out.println();
        System.out.println("Processing every open request in the full network...");
        int queued = engine.getQueueSize();
        long start = System.nanoTime();
        int units = engine.processAll();
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println(queued + " requests processed in " + ms + " ms, " + units + " units allocated in "
                + engine.getAllocations().size() + " shipments");
        System.out.println("Requests still waiting (backorders): " + engine.getQueueSize() + ", most urgent:");
        List<ReplenishmentRequest> backorders = engine.getOpenRequestsInPriorityOrder();
        for (int i = 0; i < 5 && i < backorders.size(); i++) {
            System.out.println("  " + backorders.get(i));
        }
        System.out.println("Sample shipments:");
        for (int i = 0; i < 3 && i < engine.getAllocations().size(); i++) {
            System.out.println("  " + engine.getAllocations().get(i));
        }
    }

    private static void searchDemo(Inventory inventory, DemandAnalyser analyser, AllocationEngine engine) {
        heading("4. PRODUCT SEARCHING AND RANKING");
        System.out.println("Top 10 highest-demand products (top-k heap):");
        print(analyser.highDemandProducts(10), 10);
        List<RankEntry> ranking = analyser.rankProductsByDemand();
        System.out.println("Full ranking by demand (merge sort) has " + ranking.size() + " products; positions 1, 250 and 500:");
        System.out.println("  1:   " + ranking.get(0));
        System.out.println("  250: " + ranking.get(249));
        System.out.println("  500: " + ranking.get(ranking.size() - 1));
        System.out.println("Centres holding P00042 nearest to S0001: " + inventory.findCentresHoldingByDistance("P00042", inventory.getStore("S0001")));
        engine.submitForAllLowStock();
        System.out.println("Stores with the greatest outstanding replenishment requirements:");
        print(engine.storesWithGreatestRequirements(5), 5);
    }

    private static void demandDemo(Inventory inventory, DemandAnalyser analyser) {
        heading("5. DEMAND ANALYSIS");
        System.out.println("Low-demand products:");
        print(analyser.lowDemandProducts(5), 5);
        System.out.println("Stores with consistently high demand (above median in at least 80% of weeks):");
        print(analyser.consistentlyHighDemandStores(0.8), 8);
        System.out.println("Seasonal products (peak month at least 1.8x yearly average):");
        List<RankEntry> seasonal = analyser.seasonalProducts(1.8, 1.0);
        System.out.println("  " + seasonal.size() + " found, strongest:");
        print(seasonal, 5);
        System.out.println("Weekly pattern (average units sold per weekday):");
        print(analyser.weekdayPattern(), 7);
        System.out.println("Products with unusually high demand in the last 7 days vs previous 28 (products selling at least 2/day):");
        print(analyser.demandSpikes(7, 28, 3.0, 1.5, 2.0), 10);
        System.out.println("Fastest rising products over the year:");
        print(analyser.trendingProducts(5, true), 5);
        System.out.println("Fastest falling products over the year:");
        print(analyser.trendingProducts(5, false), 5);
        System.out.println("Locations experiencing the most stock shortages:");
        print(analyser.shortageLocations(inventory, 5), 5);
    }

    private static void dynamicDemo(Inventory inventory, AllocationEngine engine, String scarce) {
        heading("6. DYNAMIC STOCK MANAGEMENT");
        List<ReplenishmentRequest> waiting = engine.getOpenRequestsForProduct(scarce);
        System.out.println("Requests waiting for " + scarce + ": " + waiting.size());
        int units = engine.receiveDelivery("DC04", scarce, 1000);
        System.out.println("Delivery of 1000 x " + scarce + " to DC04 -> only that product's queue reprocessed, " + units
                + " units allocated, still waiting: " + engine.getOpenRequestsForProduct(scarce).size());

        ReplenishmentRequest urgent = engine.submit("S0010", "P00020", 50, 5, 40, engine.getCurrentDay());
        System.out.println("New urgent request: " + urgent);
        System.out.println("Next in queue: #" + engine.peekNext().getId());

        ReplenishmentRequest normal = engine.submit("S0011", "P00021", 40, 2, 3, engine.getCurrentDay() + 6);
        System.out.println("Low priority request: " + normal);
        engine.demandSurge("S0011", "P00021", 10);
        System.out.println("Demand x10 at S0011 for P00021 -> rescored: " + engine.getRequest(normal.getId()));

        System.out.println("Store S0011 cancels request #" + normal.getId() + ": " + engine.cancel(normal.getId()));

        String discontinued = null;
        for (ReplenishmentRequest r : engine.getOpenRequestsInPriorityOrder()) {
            if (!r.getProductCode().equals("P00020")) {
                discontinued = r.getProductCode();
                break;
            }
        }
        if (discontinued != null) {
            int open = engine.getOpenRequestsForProduct(discontinued).size();
            int closed = engine.markProductUnavailable(discontinued);
            System.out.println(discontinued + " becomes unavailable from its supplier -> " + closed + " of " + open
                    + " open requests closed as UNAVAILABLE, queue now " + engine.getQueueSize());
        }

        DistributionCentre first = inventory.findCentresHolding("P00020").get(0);
        engine.centreRunsOut(first.getId(), "P00020");
        System.out.println(first.getId() + " runs out of P00020 -> centres still holding it: " + inventory.findCentresHolding("P00020"));

        engine.advanceDay();
        System.out.println("Advanced to day " + engine.getCurrentDay() + ", queue rescored, next: " + engine.peekNext());
        int before = engine.getAllocations().size();
        int allocated = engine.processAll();
        System.out.println("End of day processing: " + allocated + " units in " + (engine.getAllocations().size() - before)
                + " shipments, backorders left: " + engine.getQueueSize());
    }

    private static void printProducts(Inventory inventory, List<Product> products, int limit) {
        for (int i = 0; i < limit && i < products.size(); i++) {
            Product p = products.get(i);
            System.out.println("  " + p + " total=" + inventory.getTotalCentreStock(p.getCode()));
        }
    }

    private static void print(List<RankEntry> entries, int limit) {
        for (int i = 0; i < limit && i < entries.size(); i++) {
            System.out.println("  " + entries.get(i));
        }
    }

    private static void heading(String text) {
        System.out.println();
        System.out.println("=====================================================");
        System.out.println(text);
        System.out.println("=====================================================");
    }
}
