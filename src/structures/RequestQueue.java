package structures;

import requests.ReplenishmentRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

public class RequestQueue {
    private ReplenishmentRequest[] heap = new ReplenishmentRequest[16];
    private int size;
    private final Map<Integer, Integer> positions = new HashMap<>();

    public void add(ReplenishmentRequest request) {
        if (positions.containsKey(request.getId())) {
            throw new IllegalArgumentException("Request already queued: " + request.getId());
        }
        if (size == heap.length) {
            ReplenishmentRequest[] bigger = new ReplenishmentRequest[heap.length * 2];
            System.arraycopy(heap, 0, bigger, 0, size);
            heap = bigger;
        }
        heap[size] = request;
        positions.put(request.getId(), size);
        size++;
        siftUp(size - 1);
    }

    public ReplenishmentRequest peek() {
        if (size == 0) {
            throw new NoSuchElementException();
        }
        return heap[0];
    }

    public ReplenishmentRequest poll() {
        if (size == 0) {
            throw new NoSuchElementException();
        }
        return removeAt(0);
    }

    public ReplenishmentRequest remove(int requestId) {
        Integer index = positions.get(requestId);
        if (index == null) {
            return null;
        }
        return removeAt(index);
    }

    public boolean update(int requestId) {
        Integer index = positions.get(requestId);
        if (index == null) {
            return false;
        }
        siftUp(index);
        siftDown(positions.get(requestId));
        return true;
    }

    public void rebuild() {
        for (int i = size / 2 - 1; i >= 0; i--) {
            siftDown(i);
        }
    }

    public boolean contains(int requestId) {
        return positions.containsKey(requestId);
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public List<ReplenishmentRequest> snapshot() {
        List<ReplenishmentRequest> list = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            list.add(heap[i]);
        }
        return list;
    }

    private ReplenishmentRequest removeAt(int index) {
        ReplenishmentRequest removed = heap[index];
        positions.remove(removed.getId());
        size--;
        if (index != size) {
            ReplenishmentRequest moved = heap[size];
            heap[index] = moved;
            positions.put(moved.getId(), index);
            heap[size] = null;
            siftUp(index);
            siftDown(positions.get(moved.getId()));
        } else {
            heap[size] = null;
        }
        return removed;
    }

    private boolean higher(ReplenishmentRequest a, ReplenishmentRequest b) {
        if (a.getScore() != b.getScore()) {
            return a.getScore() > b.getScore();
        }
        if (a.getCreatedAt() != b.getCreatedAt()) {
            return a.getCreatedAt() < b.getCreatedAt();
        }
        return a.getId() < b.getId();
    }

    private void swap(int a, int b) {
        ReplenishmentRequest temp = heap[a];
        heap[a] = heap[b];
        heap[b] = temp;
        positions.put(heap[a].getId(), a);
        positions.put(heap[b].getId(), b);
    }

    private void siftUp(int index) {
        while (index > 0) {
            int parent = (index - 1) / 2;
            if (!higher(heap[index], heap[parent])) {
                return;
            }
            swap(index, parent);
            index = parent;
        }
    }

    private void siftDown(int index) {
        while (true) {
            int left = 2 * index + 1;
            int right = left + 1;
            int best = index;
            if (left < size && higher(heap[left], heap[best])) {
                best = left;
            }
            if (right < size && higher(heap[right], heap[best])) {
                best = right;
            }
            if (best == index) {
                return;
            }
            swap(index, best);
            index = best;
        }
    }
}
