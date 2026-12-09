package allocation;

import analysis.DemandAnalyser;
import analysis.DemandForecaster;
import model.DistributionCentre;
import inventory.Inventory;
import model.Product;
import model.RankEntry;
import network.RoadNetwork;
import structures.Sorter;
import model.Store;
import model.Transfer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StockRebalancer {
    private static final int MINIMUM_TRANSFER = 10;

    private final Inventory inventory;
    private final DemandAnalyser analyser;
    private final DemandForecaster forecaster;
    private RoadNetwork roads;

    public StockRebalancer(Inventory inventory, DemandAnalyser analyser, DemandForecaster forecaster) {
        this.inventory = inventory;
        this.analyser = analyser;
        this.forecaster = forecaster;
    }

    public void setRoadNetwork(RoadNetwork roads) {
        this.roads = roads;
    }

    public Map<String, String> nearestCentres() {
        Map<String, String> nearest = new HashMap<>();
        for (Store store : inventory.getStores()) {
            if (roads != null) {
                String centre = roads.nearestCentre(store.getId(), inventory.getCentres());
                if (centre != null) {
                    nearest.put(store.getId(), centre);
                    continue;
                }
            }
            DistributionCentre best = null;
            for (DistributionCentre centre : inventory.getCentres()) {
                if (best == null || centre.distanceTo(store) < best.distanceTo(store)) {
                    best = centre;
                }
            }
            if (best != null) {
                nearest.put(store.getId(), best.getId());
            }
        }
        return nearest;
    }

    public Map<String, Double> forecastNeedByCentre(String code, int asOfDay, int horizonDays, Map<String, String> nearest) {
        Map<String, Double> need = new HashMap<>();
        for (DistributionCentre centre : inventory.getCentres()) {
            need.put(centre.getId(), 0.0);
        }
        double productForecast = forecaster.forecastTotal(code, asOfDay, horizonDays);
        for (Map.Entry<String, String> entry : nearest.entrySet()) {
            double share = analyser.storeShare(entry.getKey(), code);
            need.put(entry.getValue(), need.get(entry.getValue()) + productForecast * share);
        }
        return need;
    }

    public List<Transfer> plan(int asOfDay, int horizonDays) {
        Map<String, String> nearest = nearestCentres();
        List<Transfer> transfers = new ArrayList<>();
        List<Product> products = new ArrayList<>(inventory.getProducts());
        Sorter.mergeSort(products, (a, b) -> a.getCode().compareTo(b.getCode()));
        for (Product product : products) {
            if (!product.isAvailable()) {
                continue;
            }
            String code = product.getCode();
            Map<String, Double> need = forecastNeedByCentre(code, asOfDay, horizonDays, nearest);
            List<RankEntry> shortOf = new ArrayList<>();
            List<RankEntry> spare = new ArrayList<>();
            for (DistributionCentre centre : inventory.getCentres()) {
                double balance = centre.getStock(code) - need.get(centre.getId());
                if (balance < 0) {
                    shortOf.add(new RankEntry(centre.getId(), -balance));
                } else if (balance > 0) {
                    spare.add(new RankEntry(centre.getId(), balance));
                }
            }
            Sorter.mergeSort(shortOf, (a, b) -> Double.compare(b.getValue(), a.getValue()));
            Sorter.mergeSort(spare, (a, b) -> Double.compare(b.getValue(), a.getValue()));
            double[] spareLeft = new double[spare.size()];
            for (int i = 0; i < spare.size(); i++) {
                spareLeft[i] = spare.get(i).getValue();
            }
            int donor = 0;
            for (RankEntry receiver : shortOf) {
                double stillNeeded = receiver.getValue();
                while (stillNeeded >= MINIMUM_TRANSFER && donor < spare.size()) {
                    int amount = (int) Math.min(stillNeeded, spareLeft[donor]);
                    if (amount >= MINIMUM_TRANSFER) {
                        transfers.add(new Transfer(code, spare.get(donor).getKey(), receiver.getKey(), amount, need.get(receiver.getKey())));
                        stillNeeded -= amount;
                        spareLeft[donor] -= amount;
                    }
                    if (spareLeft[donor] < MINIMUM_TRANSFER) {
                        donor++;
                    } else if (amount < MINIMUM_TRANSFER) {
                        break;
                    }
                }
            }
        }
        Sorter.mergeSort(transfers, (a, b) -> Integer.compare(b.getQuantity(), a.getQuantity()));
        return transfers;
    }

    public int apply(List<Transfer> transfers) {
        int moved = 0;
        for (Transfer t : transfers) {
            int available = inventory.getCentre(t.getFromCentre()).getStock(t.getProductCode());
            int amount = Math.min(available, t.getQuantity());
            if (amount > 0) {
                inventory.adjustCentreStock(t.getFromCentre(), t.getProductCode(), -amount);
                inventory.adjustCentreStock(t.getToCentre(), t.getProductCode(), amount);
                moved += amount;
            }
        }
        return moved;
    }
}
