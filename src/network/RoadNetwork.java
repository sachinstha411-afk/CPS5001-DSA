package network;

import model.DistributionCentre;
import inventory.Inventory;
import model.Location;
import structures.MinHeap;
import model.Road;
import structures.Sorter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

public class RoadNetwork {
    private final Map<String, List<Road>> adjacency = new HashMap<>();
    private final Map<String, Location> locations = new HashMap<>();
    private final List<String> ids = new ArrayList<>();
    private final Map<String, Map<String, Double>> distanceCache = new HashMap<>();
    private int roadCount;

    public void addLocation(Location location) {
        locations.put(location.getId(), location);
        if (!adjacency.containsKey(location.getId())) {
            adjacency.put(location.getId(), new ArrayList<>());
            ids.add(location.getId());
        }
        distanceCache.clear();
    }

    public void addRoad(String a, String b, double length) {
        if (!adjacency.containsKey(a) || !adjacency.containsKey(b) || a.equals(b) || hasRoad(a, b)) {
            return;
        }
        adjacency.get(a).add(new Road(b, length));
        adjacency.get(b).add(new Road(a, length));
        roadCount++;
        distanceCache.clear();
    }

    public boolean hasRoad(String a, String b) {
        List<Road> roads = adjacency.get(a);
        if (roads == null) {
            return false;
        }
        for (Road road : roads) {
            if (road.getTo().equals(b)) {
                return true;
            }
        }
        return false;
    }

    public static RoadNetwork build(Inventory inventory, int neighbours) {
        RoadNetwork network = new RoadNetwork();
        List<Location> all = new ArrayList<>();
        all.addAll(inventory.getCentres());
        all.addAll(inventory.getStores());
        Sorter.mergeSort(all, (a, b) -> a.getId().compareTo(b.getId()));
        for (Location location : all) {
            network.addLocation(location);
        }
        for (Location from : all) {
            List<Location> others = new ArrayList<>(all);
            others.remove(from);
            Sorter.mergeSort(others, (a, b) -> Double.compare(from.distanceTo(a), from.distanceTo(b)));
            for (int i = 0; i < neighbours && i < others.size(); i++) {
                network.addRoad(from.getId(), others.get(i).getId(), roadLength(from, others.get(i)));
            }
        }
        network.connectEverything();
        return network;
    }

    private static double roadLength(Location a, Location b) {
        return Math.round(a.distanceTo(b) * 1.2 * 10) / 10.0;
    }

    private void connectEverything() {
        if (ids.isEmpty()) {
            return;
        }
        Set<String> reached = reachableFrom(ids.get(0));
        while (reached.size() < ids.size()) {
            String bestFrom = null;
            String bestTo = null;
            double best = Double.MAX_VALUE;
            for (String a : reached) {
                for (String b : ids) {
                    if (!reached.contains(b)) {
                        double d = locations.get(a).distanceTo(locations.get(b));
                        if (d < best) {
                            best = d;
                            bestFrom = a;
                            bestTo = b;
                        }
                    }
                }
            }
            addRoad(bestFrom, bestTo, roadLength(locations.get(bestFrom), locations.get(bestTo)));
            reached = reachableFrom(ids.get(0));
        }
    }

    public Set<String> reachableFrom(String start) {
        Set<String> seen = new HashSet<>();
        Queue<String> queue = new LinkedList<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            String current = queue.remove();
            for (Road road : adjacency.get(current)) {
                if (!seen.contains(road.getTo())) {
                    seen.add(road.getTo());
                    queue.add(road.getTo());
                }
            }
        }
        return seen;
    }

    public Map<String, Double> dijkstra(String source, Map<String, String> previous) {
        Map<String, Double> distance = new HashMap<>();
        Set<String> done = new HashSet<>();
        MinHeap<Road> heap = new MinHeap<>((a, b) -> Double.compare(a.getLength(), b.getLength()));
        distance.put(source, 0.0);
        heap.add(new Road(source, 0));
        while (!heap.isEmpty()) {
            Road visit = heap.poll();
            String node = visit.getTo();
            if (done.contains(node)) {
                continue;
            }
            done.add(node);
            for (Road road : adjacency.get(node)) {
                double candidate = visit.getLength() + road.getLength();
                if (candidate < distance.getOrDefault(road.getTo(), Double.MAX_VALUE)) {
                    distance.put(road.getTo(), candidate);
                    if (previous != null) {
                        previous.put(road.getTo(), node);
                    }
                    heap.add(new Road(road.getTo(), candidate));
                }
            }
        }
        return distance;
    }

    public double roadDistance(String from, String to) {
        if (!adjacency.containsKey(from) || !adjacency.containsKey(to)) {
            return Double.MAX_VALUE;
        }
        Map<String, Double> distances = distanceCache.get(from);
        if (distances == null) {
            distances = dijkstra(from, null);
            distanceCache.put(from, distances);
        }
        return distances.getOrDefault(to, Double.MAX_VALUE);
    }

    public List<String> shortestPath(String from, String to) {
        Map<String, String> previous = new HashMap<>();
        Map<String, Double> distances = dijkstra(from, previous);
        List<String> path = new ArrayList<>();
        if (!distances.containsKey(to)) {
            return path;
        }
        String current = to;
        while (current != null) {
            path.add(0, current);
            if (current.equals(from)) {
                current = null;
            } else {
                current = previous.get(current);
            }
        }
        return path;
    }

    public static String pathToText(List<String> path) {
        String text = "";
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) {
                text += " > ";
            }
            text += path.get(i);
        }
        return text;
    }

    public String nearestCentre(String storeId, Collection<DistributionCentre> centres) {
        String best = null;
        double bestDistance = Double.MAX_VALUE;
        for (DistributionCentre centre : centres) {
            double d = roadDistance(centre.getId(), storeId);
            if (d < bestDistance) {
                bestDistance = d;
                best = centre.getId();
            }
        }
        return best;
    }

    public Map<String, List<Road>> getAdjacency() { return adjacency; }
    public int getRoadCount() { return roadCount; }
    public int getLocationCount() { return adjacency.size(); }
}
