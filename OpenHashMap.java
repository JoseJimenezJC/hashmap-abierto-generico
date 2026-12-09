import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Tabla hash genérica con direccionamiento abierto (linear probing + tombstones),
 * redimensionamiento automático e iterador fail-fast.
 */
public class OpenHashMap<K, V> implements Iterable<OpenHashMap.Entry<K, V>> {

    public static final class Entry<K, V> {
        private final K key;
        private V value;

        Entry(K key, V value) {
            this.key = key;
            this.value = value;
        }

        public K getKey() {
            return key;
        }

        public V getValue() {
            return value;
        }

        @Override
        public String toString() {
            return key + "=" + value;
        }
    }

    private enum SlotState {
        EMPTY, OCCUPIED, DELETED
    }

    private static final int DEFAULT_CAPACITY = 16;
    private static final double MAX_LOAD_FACTOR = 0.70;

    @SuppressWarnings("unchecked")
    private Entry<K, V>[] table;
    private SlotState[] states;
    private int size;
    private int tombstones;
    private int modCount;

    public OpenHashMap() {
        this(DEFAULT_CAPACITY);
    }

    @SuppressWarnings("unchecked")
    public OpenHashMap(int initialCapacity) {
        if (initialCapacity < 4) {
            initialCapacity = 4;
        }
        int cap = nextPowerOfTwo(initialCapacity);
        this.table = (Entry<K, V>[]) new Entry[cap];
        this.states = new SlotState[cap];
        for (int i = 0; i < cap; i++) {
            states[i] = SlotState.EMPTY;
        }
    }

    private static int nextPowerOfTwo(int n) {
        int v = 1;
        while (v < n) {
            v <<= 1;
        }
        return v;
    }

    private int indexFor(K key, int capacity) {
        int h = key.hashCode();
        h ^= (h >>> 16);
        return h & (capacity - 1);
    }

    public V put(K key, V value) {
        Objects.requireNonNull(key, "La clave no puede ser null");
        if ((double) (size + tombstones + 1) / table.length > MAX_LOAD_FACTOR) {
            int newCap = (size >= table.length / 2) ? table.length * 2 : table.length;
            rehash(newCap);
        }

        int cap = table.length;
        int idx = indexFor(key, cap);
        int firstTombstone = -1;

        for (int i = 0; i < cap; i++) {
            int probe = (idx + i) & (cap - 1);
            SlotState st = states[probe];

            if (st == SlotState.EMPTY) {
                int target = (firstTombstone != -1) ? firstTombstone : probe;
                if (states[target] == SlotState.DELETED) {
                    tombstones--;
                }
                table[target] = new Entry<>(key, value);
                states[target] = SlotState.OCCUPIED;
                size++;
                modCount++;
                return null;
            } else if (st == SlotState.DELETED) {
                if (firstTombstone == -1) {
                    firstTombstone = probe;
                }
            } else if (table[probe].key.equals(key)) {
                V old = table[probe].value;
                table[probe].value = value;
                return old;
            }
        }

        // Respaldo defensivo si toda la tabla eran tombstones
        rehash(cap * 2);
        return put(key, value);
    }

    public V get(K key) {
        int slot = findSlot(key);
        return slot >= 0 ? table[slot].value : null;
    }

    public boolean containsKey(K key) {
        return findSlot(key) >= 0;
    }

    public V remove(K key) {
        int slot = findSlot(key);
        if (slot < 0) {
            return null;
        }
        V old = table[slot].value;
        table[slot] = null;
        states[slot] = SlotState.DELETED;
        size--;
        tombstones++;
        modCount++;
        return old;
    }

    private int findSlot(K key) {
        Objects.requireNonNull(key, "La clave no puede ser null");
        int cap = table.length;
        int idx = indexFor(key, cap);
        for (int i = 0; i < cap; i++) {
            int probe = (idx + i) & (cap - 1);
            SlotState st = states[probe];
            if (st == SlotState.EMPTY) {
                return -1;
            }
            if (st == SlotState.OCCUPIED && table[probe].key.equals(key)) {
                return probe;
            }
        }
        return -1;
    }

    @SuppressWarnings("unchecked")
    private void rehash(int newCapacity) {
        Entry<K, V>[] oldTable = table;
        SlotState[] oldStates = states;

        table = (Entry<K, V>[]) new Entry[newCapacity];
        states = new SlotState[newCapacity];
        for (int i = 0; i < newCapacity; i++) {
            states[i] = SlotState.EMPTY;
        }
        size = 0;
        tombstones = 0;

        for (int i = 0; i < oldTable.length; i++) {
            if (oldStates[i] == SlotState.OCCUPIED) {
                Entry<K, V> e = oldTable[i];
                insertDuringRehash(e.key, e.value);
            }
        }
        modCount++;
    }

    private void insertDuringRehash(K key, V value) {
        int cap = table.length;
        int idx = indexFor(key, cap);
        for (int i = 0; i < cap; i++) {
            int probe = (idx + i) & (cap - 1);
            if (states[probe] == SlotState.EMPTY) {
                table[probe] = new Entry<>(key, value);
                states[probe] = SlotState.OCCUPIED;
                size++;
                return;
            }
        }
    }

    public void clear() {
        for (int i = 0; i < table.length; i++) {
            table[i] = null;
            states[i] = SlotState.EMPTY;
        }
        size = 0;
        tombstones = 0;
        modCount++;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int capacity() {
        return table.length;
    }

    public int tombstoneCount() {
        return tombstones;
    }

    @Override
    public Iterator<Entry<K, V>> iterator() {
        return new Iterator<>() {
            private final int expectedModCount = modCount;
            private int cursor = advance(0);

            private int advance(int from) {
                while (from < table.length && states[from] != SlotState.OCCUPIED) {
                    from++;
                }
                return from;
            }

            @Override
            public boolean hasNext() {
                if (expectedModCount != modCount) {
                    throw new ConcurrentModificationException();
                }
                return cursor < table.length;
            }

            @Override
            public Entry<K, V> next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                Entry<K, V> entry = table[cursor];
                cursor = advance(cursor + 1);
                return entry;
            }
        };
    }
}
