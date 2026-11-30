package inventory;

import model.DistributionCentre;
import model.Product;
import structures.Searcher;
import structures.Sorter;
import model.Store;
import model.Supplier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Inventory {
    private final Map<String, Product> products = new HashMap<>();
    private final Map<String, Supplier> suppliers = new HashMap<>();
    private final Map<String, DistributionCentre> centres = new HashMap<>();
    private final Map<String, Store> stores = new HashMap<>();
    private final Map<String, List<Product>> productsByCategory = new HashMap<>();
    private final Map<String, Set<String>> centresHoldingProduct = new HashMap<>();
    private final Map<String, Integer> totalCentreStock = new HashMap<>();

    private Product[] productsSortedByCode = new Product[0];
    private String[] sortedCodes = new String[0];
    private boolean codeIndexDirty = true;
    private Product[] productsSortedByStock = new Product[0];
    private int[] sortedStockLevels = new int[0];
    private boolean stockIndexDirty = true;

    public void addSupplier(Supplier supplier) {
        suppliers.put(supplier.getId(), supplier);
    }

    public Supplier getSupplier(String id) {
        return suppliers.get(id);
    }

    public Collection<Supplier> getSuppliers() {
        return suppliers.values();
    }

    public void addProduct(Product product) {
        if (products.containsKey(product.getCode())) {
            throw new IllegalArgumentException("Product already exists: " + product.getCode());
        }
        products.put(product.getCode(), product);
        if (!productsByCategory.containsKey(product.getCategory())) {
            productsByCategory.put(product.getCategory(), new ArrayList<>());
        }
        productsByCategory.get(product.getCategory()).add(product);
        totalCentreStock.put(product.getCode(), 0);
        codeIndexDirty = true;
        stockIndexDirty = true;
    }

    public Product removeProduct(String code) {
        Product product = products.remove(code);
        if (product == null) {
            return null;
        }
        List<Product> sameCategory = productsByCategory.get(product.getCategory());
        sameCategory.remove(product);
        if (sameCategory.isEmpty()) {
            productsByCategory.remove(product.getCategory());
        }
        Set<String> holders = centresHoldingProduct.remove(code);
        if (holders != null) {
            for (String centreId : holders) {
                centres.get(centreId).setStock(code, 0);
            }
        }
        for (Store store : stores.values()) {
            store.setStock(code, 0);
        }
        totalCentreStock.remove(code);
        codeIndexDirty = true;
        stockIndexDirty = true;
        return product;
    }

    public void addCentre(DistributionCentre centre) {
        if (centres.containsKey(centre.getId())) {
            throw new IllegalArgumentException("Centre already exists: " + centre.getId());
        }
        centres.put(centre.getId(), centre);
    }

    public void addStore(Store store) {
        if (stores.containsKey(store.getId())) {
            throw new IllegalArgumentException("Store already exists: " + store.getId());
        }
        stores.put(store.getId(), store);
    }

    public Store removeStore(String id) {
        return stores.remove(id);
    }

    public Product getProduct(String code) { return products.get(code); }
    public Store getStore(String id) { return stores.get(id); }
    public DistributionCentre getCentre(String id) { return centres.get(id); }
    public Collection<Product> getProducts() { return products.values(); }
    public Collection<Store> getStores() { return stores.values(); }
    public Collection<DistributionCentre> getCentres() { return centres.values(); }
    public Set<String> getCategories() { return productsByCategory.keySet(); }

    public void setCentreStock(String centreId, String code, int quantity) {
        DistributionCentre centre = requireCentre(centreId);
        requireProduct(code);
        if (quantity < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        int old = centre.getStock(code);
        centre.setStock(code, quantity);
        totalCentreStock.put(code, totalCentreStock.get(code) - old + quantity);
        if (quantity > 0) {
            if (!centresHoldingProduct.containsKey(code)) {
                centresHoldingProduct.put(code, new HashSet<>());
            }
            centresHoldingProduct.get(code).add(centreId);
        } else {
            Set<String> holders = centresHoldingProduct.get(code);
            if (holders != null) {
                holders.remove(centreId);
                if (holders.isEmpty()) {
                    centresHoldingProduct.remove(code);
                }
            }
        }
        stockIndexDirty = true;
    }

    public void adjustCentreStock(String centreId, String code, int change) {
        int newLevel = requireCentre(centreId).getStock(code) + change;
        if (newLevel < 0) {
            throw new IllegalArgumentException("Not enough stock of " + code + " at " + centreId);
        }
        setCentreStock(centreId, code, newLevel);
    }

    public void setStoreStock(String storeId, String code, int quantity) {
        Store store = requireStore(storeId);
        requireProduct(code);
        if (quantity < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        store.setStock(code, quantity);
    }

    public void adjustStoreStock(String storeId, String code, int change) {
        int newLevel = requireStore(storeId).getStock(code) + change;
        setStoreStock(storeId, code, Math.max(0, newLevel));
    }

    public int getTotalCentreStock(String code) {
        return totalCentreStock.getOrDefault(code, 0);
    }

    public Product findByCode(String code) {
        return products.get(code);
    }

    public Product findByCodeBinarySearch(String code) {
        if (codeIndexDirty) {
            productsSortedByCode = products.values().toArray(new Product[0]);
            Sorter.mergeSort(productsSortedByCode, (a, b) -> a.getCode().compareTo(b.getCode()));
            sortedCodes = new String[productsSortedByCode.length];
            for (int i = 0; i < productsSortedByCode.length; i++) {
                sortedCodes[i] = productsSortedByCode[i].getCode();
            }
            codeIndexDirty = false;
        }
        int index = Searcher.binarySearch(sortedCodes, code);
        if (index < 0) {
            return null;
        }
        return productsSortedByCode[index];
    }

    public List<Product> searchByName(String text) {
        String lower = text.toLowerCase();
        List<Product> result = new ArrayList<>();
        for (Product product : products.values()) {
            if (product.getName().toLowerCase().contains(lower)) {
                result.add(product);
            }
        }
        return result;
    }

    public List<Product> findByCategory(String category) {
        List<Product> list = productsByCategory.get(category);
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    public List<Product> findBelowThreshold(int threshold) {
        if (stockIndexDirty) {
            productsSortedByStock = products.values().toArray(new Product[0]);
            Sorter.mergeSort(productsSortedByStock, (a, b) -> Integer.compare(getTotalCentreStock(a.getCode()), getTotalCentreStock(b.getCode())));
            sortedStockLevels = new int[productsSortedByStock.length];
            for (int i = 0; i < productsSortedByStock.length; i++) {
                sortedStockLevels[i] = getTotalCentreStock(productsSortedByStock[i].getCode());
            }
            stockIndexDirty = false;
        }
        int end = Searcher.lowerBound(sortedStockLevels, threshold);
        List<Product> result = new ArrayList<>();
        for (int i = 0; i < end; i++) {
            result.add(productsSortedByStock[i]);
        }
        return result;
    }

    public List<String> findStoreProductsBelowReorderLevel(String storeId) {
        Store store = requireStore(storeId);
        List<String> result = new ArrayList<>();
        for (String code : store.getReorderLevels().keySet()) {
            Product product = products.get(code);
            if (product != null && product.isAvailable() && store.getStock(code) < store.getReorderLevel(code)) {
                result.add(code);
            }
        }
        return result;
    }

    public List<DistributionCentre> findCentresHolding(String code) {
        List<DistributionCentre> result = new ArrayList<>();
        Set<String> holders = centresHoldingProduct.get(code);
        if (holders != null) {
            for (String id : holders) {
                result.add(centres.get(id));
            }
        }
        return result;
    }

    public List<DistributionCentre> findCentresHoldingByDistance(String code, Store store) {
        List<DistributionCentre> result = findCentresHolding(code);
        Sorter.mergeSort(result, (a, b) -> Double.compare(a.distanceTo(store), b.distanceTo(store)));
        return result;
    }

    private Store requireStore(String id) {
        Store store = stores.get(id);
        if (store == null) {
            throw new IllegalArgumentException("Unknown store: " + id);
        }
        return store;
    }

    private DistributionCentre requireCentre(String id) {
        DistributionCentre centre = centres.get(id);
        if (centre == null) {
            throw new IllegalArgumentException("Unknown centre: " + id);
        }
        return centre;
    }

    private Product requireProduct(String code) {
        Product product = products.get(code);
        if (product == null) {
            throw new IllegalArgumentException("Unknown product: " + code);
        }
        return product;
    }
}
