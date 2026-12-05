package structures;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Sorter {

    public static <T> void mergeSort(List<T> list, Comparator<T> comparator) {
        if (list.size() < 2) {
            return;
        }
        List<T> buffer = new ArrayList<>(list);
        mergeSort(list, buffer, 0, list.size() - 1, comparator);
    }

    private static <T> void mergeSort(List<T> list, List<T> buffer, int low, int high, Comparator<T> comparator) {
        if (low >= high) {
            return;
        }
        int mid = (low + high) / 2;
        mergeSort(list, buffer, low, mid, comparator);
        mergeSort(list, buffer, mid + 1, high, comparator);
        if (comparator.compare(list.get(mid), list.get(mid + 1)) <= 0) {
            return;
        }
        for (int i = low; i <= high; i++) {
            buffer.set(i, list.get(i));
        }
        int left = low;
        int right = mid + 1;
        int k = low;
        while (left <= mid && right <= high) {
            if (comparator.compare(buffer.get(left), buffer.get(right)) <= 0) {
                list.set(k, buffer.get(left));
                left++;
            } else {
                list.set(k, buffer.get(right));
                right++;
            }
            k++;
        }
        while (left <= mid) {
            list.set(k, buffer.get(left));
            left++;
            k++;
        }
        while (right <= high) {
            list.set(k, buffer.get(right));
            right++;
            k++;
        }
    }

    public static <T> void mergeSort(T[] array, Comparator<T> comparator) {
        if (array.length < 2) {
            return;
        }
        T[] buffer = array.clone();
        mergeSort(array, buffer, 0, array.length - 1, comparator);
    }

    private static <T> void mergeSort(T[] array, T[] buffer, int low, int high, Comparator<T> comparator) {
        if (low >= high) {
            return;
        }
        int mid = (low + high) / 2;
        mergeSort(array, buffer, low, mid, comparator);
        mergeSort(array, buffer, mid + 1, high, comparator);
        if (comparator.compare(array[mid], array[mid + 1]) <= 0) {
            return;
        }
        for (int i = low; i <= high; i++) {
            buffer[i] = array[i];
        }
        int left = low;
        int right = mid + 1;
        int k = low;
        while (left <= mid && right <= high) {
            if (comparator.compare(buffer[left], buffer[right]) <= 0) {
                array[k] = buffer[left];
                left++;
            } else {
                array[k] = buffer[right];
                right++;
            }
            k++;
        }
        while (left <= mid) {
            array[k] = buffer[left];
            left++;
            k++;
        }
        while (right <= high) {
            array[k] = buffer[right];
            right++;
            k++;
        }
    }

    public static <T> void insertionSort(T[] array, Comparator<T> comparator) {
        for (int i = 1; i < array.length; i++) {
            T current = array[i];
            int j = i - 1;
            while (j >= 0 && comparator.compare(array[j], current) > 0) {
                array[j + 1] = array[j];
                j--;
            }
            array[j + 1] = current;
        }
    }

    public static <T> List<T> topK(List<T> items, int k, Comparator<T> comparator) {
        List<T> result = new ArrayList<>();
        if (k <= 0) {
            return result;
        }
        MinHeap<T> heap = new MinHeap<>(comparator);
        for (T item : items) {
            if (heap.size() < k) {
                heap.add(item);
            } else if (comparator.compare(item, heap.peek()) > 0) {
                heap.poll();
                heap.add(item);
            }
        }
        while (!heap.isEmpty()) {
            result.add(0, heap.poll());
        }
        return result;
    }
}
