package analysis;

import model.DistributionCentre;
import inventory.Inventory;
import model.Product;
import model.SalesRecord;
import structures.Searcher;
import model.Store;
import model.Supplier;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class DataGenerator {
    private static final String[] CATEGORIES = {"Dairy", "Bakery", "Produce", "Meat", "Frozen", "Drinks", "Snacks", "Household", "Toiletries", "Seasonal"};
    private static final String[] REGIONS = {"London", "South East", "Midlands", "North West", "Scotland"};

    private final Random random;
    private final List<Product> productList = new ArrayList<>();
    private final List<Store> storeList = new ArrayList<>();
    private double[] popularity;
    private int[] seasonalPeakMonth;
    private double[] dailyTrend;
    private boolean[] spike;
    private double[] storeSize;
    private double[] storeShortageRate;

    public DataGenerator(long seed) {
        random = new Random(seed);
    }

    public void buildNetwork(Inventory inventory, int centreCount, int storeCount, int productCount) {
        for (int i = 1; i <= 20; i++) {
            inventory.addSupplier(new Supplier(String.format("SUP%02d", i), "Supplier " + i, 1 + random.nextInt(7)));
        }
        popularity = new double[productCount];
        seasonalPeakMonth = new int[productCount];
        dailyTrend = new double[productCount];
        spike = new boolean[productCount];
        for (int i = 0; i < productCount; i++) {
            String category = CATEGORIES[random.nextInt(CATEGORIES.length)];
            String code = String.format("P%05d", i + 1);
            String supplier = String.format("SUP%02d", 1 + random.nextInt(20));
            Product product = new Product(code, category + " item " + (i + 1), category, supplier, 0.5 + random.nextInt(1000) / 100.0);
            inventory.addProduct(product);
            productList.add(product);
            popularity[i] = 0.2 + Math.pow(random.nextDouble(), 3) * 10;
            seasonalPeakMonth[i] = category.equals("Seasonal") || random.nextDouble() < 0.05 ? random.nextInt(12) : -1;
            dailyTrend[i] = random.nextDouble() < 0.05 ? (random.nextDouble() - 0.3) * 0.006 : 0;
        }
        for (int i = 0; i < Math.min(5, productCount); i++) {
            spike[random.nextInt(productCount)] = true;
        }
        for (int i = 1; i <= centreCount; i++) {
            DistributionCentre centre = new DistributionCentre(String.format("DC%02d", i), "Distribution Centre " + i,
                    random.nextDouble() * 100, random.nextDouble() * 100);
            inventory.addCentre(centre);
            for (Product product : productList) {
                if (random.nextDouble() < 0.7) {
                    inventory.setCentreStock(centre.getId(), product.getCode(), 200 + random.nextInt(1800));
                }
            }
        }
        storeSize = new double[storeCount];
        storeShortageRate = new double[storeCount];
        for (int i = 0; i < storeCount; i++) {
            Store store = new Store(String.format("S%04d", i + 1), "Store " + (i + 1), REGIONS[random.nextInt(REGIONS.length)],
                    random.nextDouble() * 100, random.nextDouble() * 100);
            inventory.addStore(store);
            storeList.add(store);
            storeSize[i] = 0.5 + random.nextDouble() * 1.5;
            storeShortageRate[i] = random.nextDouble() < 0.1 ? 0.25 : 0.03;
            for (Product product : productList) {
                store.setReorderLevel(product.getCode(), 10 + random.nextInt(21));
                inventory.setStoreStock(store.getId(), product.getCode(), random.nextInt(121));
            }
        }
    }

    public void generateSales(DemandAnalyser analyser, int days, int linesPerStorePerDay) {
        for (Product product : productList) {
            analyser.registerProduct(product.getCode());
        }
        for (Store store : storeList) {
            analyser.registerStore(store.getId());
        }
        double[] cumulative = new double[popularity.length];
        double running = 0;
        for (int i = 0; i < popularity.length; i++) {
            running += popularity[i];
            cumulative[i] = running;
        }
        for (int day = 0; day < days; day++) {
            int month = day * 12 / days;
            int weekday = day % 7;
            double weekdayFactor = weekday >= 5 ? 1.4 : weekday == 4 ? 1.2 : 1.0;
            for (int s = 0; s < storeList.size(); s++) {
                for (int line = 0; line < linesPerStorePerDay; line++) {
                    int p = Searcher.upperBound(cumulative, random.nextDouble() * running);
                    if (p >= popularity.length) {
                        p = popularity.length - 1;
                    }
                    double expected = 3 * storeSize[s] * weekdayFactor * seasonalFactor(p, month) * (1 + dailyTrend[p] * day);
                    if (spike[p] && day >= days - 7) {
                        expected *= 4;
                    }
                    int demand = (int) Math.round(expected * (0.5 + random.nextDouble()));
                    if (demand <= 0) {
                        continue;
                    }
                    int unmet = random.nextDouble() < storeShortageRate[s] ? 1 + random.nextInt(demand) : 0;
                    analyser.record(new SalesRecord(storeList.get(s).getId(), productList.get(p).getCode(), day, demand - unmet, unmet));
                }
            }
        }
    }

    private double seasonalFactor(int product, int month) {
        if (seasonalPeakMonth[product] < 0) {
            return 1.0;
        }
        int distance = Math.abs(month - seasonalPeakMonth[product]);
        distance = Math.min(distance, 12 - distance);
        return 0.6 + 2.5 * Math.exp(-(distance * distance) / 2.0);
    }
}
