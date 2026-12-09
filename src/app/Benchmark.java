package app;

import model.DistributionCentre;
import inventory.Inventory;
import model.Product;
import requests.ReplenishmentRequest;
import structures.RequestQueue;
import network.RoadNetwork;
import structures.Sorter;
import model.Store;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Benchmark {
    private static final int[] SIZES = {1_000, 10_000, 100_000};
    private static final int LOOKUPS = 1_000;

    public static void main(String[] args) {
        run(false);
        System.out.println("Times in milliseconds (average of 3 runs after a warm-up). '-' = skipped because it is too slow.");
        System.out.println();
        run(true);
    }

    private static void run(boolean print) {
        if (print) {
            System.out.println(String.format("%-46s %12s %12s %12s", "Operation", "n=1,000", "n=10,000", "n=100,000"));
        }
        String[][] rows = new String[14][SIZES.length + 1];
        String[] names = {
                "Add n products (hash map + category index)",
                "1,000 lookups by code: hash map",
                "1,000 lookups by code: binary search",
                "1,000 lookups by code: linear search",
                "Below-threshold query: first (sort + search)",
                "Below-threshold query: repeated (search)",
                "Update stock of 1,000 products",
                "Sort n values: merge sort",
                "Sort n values: insertion sort",
                "Queue n requests: indexed heap",
                "Poll all n requests: indexed heap",
                "Poll all n requests: unsorted list scan",
                "Top 10 of n: size-k heap",
                "Dijkstra on an n-location road grid"
        };
        for (int s = 0; s < SIZES.length; s++) {
            int n = SIZES[s];
            double[] results = new double[14];
            boolean[] skip = new boolean[14];
            for (int rep = 0; rep < 3; rep++) {
                measure(n, results, skip);
            }
            for (int i = 0; i < 14; i++) {
                rows[i][s] = skip[i] ? "-" : String.format("%.2f", results[i] / 3);
            }
        }
        if (print) {
            for (int i = 0; i < 14; i++) {
                System.out.println(String.format("%-46s %12s %12s %12s", names[i], rows[i][0], rows[i][1], rows[i][2]));
            }
        }
    }

    private static void measure(int n, double[] results, boolean[] skip) {
        Random random = new Random(n);
        Inventory inventory = new Inventory();
        inventory.addCentre(new DistributionCentre("DC01", "Bench", 0, 0));
        String[] categories = {"A", "B", "C", "D", "E", "F", "G", "H"};

        long t = System.nanoTime();
        for (int i = 0; i < n; i++) {
            inventory.addProduct(new Product(String.format("P%07d", i), "Item " + i, categories[i % 8], "SUP01", 1));
        }
        results[0] += ms(t);
        for (int i = 0; i < n; i++) {
            inventory.setCentreStock("DC01", String.format("P%07d", i), 1 + random.nextInt(1000));
        }

        String[] keys = new String[LOOKUPS];
        for (int i = 0; i < LOOKUPS; i++) {
            keys[i] = String.format("P%07d", random.nextInt(n));
        }
        t = System.nanoTime();
        for (String key : keys) {
            inventory.findByCode(key);
        }
        results[1] += ms(t);
        inventory.findByCodeBinarySearch(keys[0]);
        t = System.nanoTime();
        for (String key : keys) {
            inventory.findByCodeBinarySearch(key);
        }
        results[2] += ms(t);
        List<Product> all = new ArrayList<>(inventory.getProducts());
        t = System.nanoTime();
        for (String key : keys) {
            for (Product p : all) {
                if (p.getCode().equals(key)) {
                    break;
                }
            }
        }
        results[3] += ms(t);

        t = System.nanoTime();
        inventory.findBelowThreshold(100);
        results[4] += ms(t);
        t = System.nanoTime();
        inventory.findBelowThreshold(50);
        results[5] += ms(t);

        t = System.nanoTime();
        for (String key : keys) {
            inventory.adjustCentreStock("DC01", key, 10);
        }
        results[6] += ms(t);

        Integer[] values = new Integer[n];
        for (int i = 0; i < n; i++) {
            values[i] = random.nextInt(1_000_000);
        }
        Integer[] copy = values.clone();
        t = System.nanoTime();
        Sorter.mergeSort(copy, (a, b) -> Integer.compare(a, b));
        results[7] += ms(t);
        if (n <= 10_000) {
            copy = values.clone();
            t = System.nanoTime();
            Sorter.insertionSort(copy, (a, b) -> Integer.compare(a, b));
            results[8] += ms(t);
        } else {
            skip[8] = true;
        }

        List<ReplenishmentRequest> requests = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ReplenishmentRequest r = new ReplenishmentRequest(i, "S1", "P1", 1 + random.nextInt(100), random.nextInt(50),
                    1 + random.nextInt(5), i, 1 + random.nextInt(30), random.nextInt(7));
            r.computeScore(0);
            requests.add(r);
        }
        RequestQueue queue = new RequestQueue();
        t = System.nanoTime();
        for (ReplenishmentRequest r : requests) {
            queue.add(r);
        }
        results[9] += ms(t);
        t = System.nanoTime();
        while (!queue.isEmpty()) {
            queue.poll();
        }
        results[10] += ms(t);
        if (n <= 10_000) {
            List<ReplenishmentRequest> list = new ArrayList<>(requests);
            t = System.nanoTime();
            while (!list.isEmpty()) {
                int best = 0;
                for (int i = 1; i < list.size(); i++) {
                    if (list.get(i).getScore() > list.get(best).getScore()) {
                        best = i;
                    }
                }
                list.set(best, list.get(list.size() - 1));
                list.remove(list.size() - 1);
            }
            results[11] += ms(t);
        } else {
            skip[11] = true;
        }

        List<Integer> valueList = new ArrayList<>();
        for (Integer v : values) {
            valueList.add(v);
        }
        t = System.nanoTime();
        Sorter.topK(valueList, 10, (a, b) -> Integer.compare(a, b));
        double topK = ms(t);
        results[12] += topK;

        int side = (int) Math.sqrt(n);
        RoadNetwork grid = new RoadNetwork();
        for (int row = 0; row < side; row++) {
            for (int col = 0; col < side; col++) {
                grid.addLocation(new Store("G" + row + "_" + col, "Grid", "Bench", col, row));
            }
        }
        for (int row = 0; row < side; row++) {
            for (int col = 0; col < side; col++) {
                if (col + 1 < side) {
                    grid.addRoad("G" + row + "_" + col, "G" + row + "_" + (col + 1), 1 + random.nextInt(9));
                }
                if (row + 1 < side) {
                    grid.addRoad("G" + row + "_" + col, "G" + (row + 1) + "_" + col, 1 + random.nextInt(9));
                }
            }
        }
        t = System.nanoTime();
        grid.dijkstra("G0_0", null);
        results[13] += ms(t);
    }

    private static double ms(long start) {
        return (System.nanoTime() - start) / 1_000_000.0;
    }
}
