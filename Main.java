import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class Main {

    /**
     * Clave auxiliar que fuerza colisiones deliberadas para probar linear probing y tombstones.
     */
    record CollidingKey(String id) {
        @Override
        public int hashCode() {
            return 42; // Todas las claves colisionan en el mismo bucket inicial
        }

        @Override
        public boolean equals(Object o) {
            return (o instanceof CollidingKey other) && Objects.equals(this.id, other.id);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Fallo de verificación: " + message);
        }
    }

    public static void main(String[] args) {
        System.out.println("=== Test 1: Operaciones básicas y actualización ===");
        OpenHashMap<String, Integer> map = new OpenHashMap<>(4);
        check(map.isEmpty(), "El mapa debe iniciar vacío");
        check(map.put("uno", 1) == null, "put nuevo retorna null");
        check(map.put("dos", 2) == null, "put nuevo retorna null");
        check(Objects.equals(map.put("uno", 10), 1), "put existente retorna valor previo");
        check(Objects.equals(map.get("uno"), 10), "get retorna valor actualizado");
        check(map.size() == 2, "size debe ser 2");

        System.out.println("=== Test 2: Colisiones y tombstones ===");
        OpenHashMap<CollidingKey, String> collided = new OpenHashMap<>(8);
        CollidingKey k1 = new CollidingKey("A");
        CollidingKey k2 = new CollidingKey("B");
        CollidingKey k3 = new CollidingKey("C");
        collided.put(k1, "valorA");
        collided.put(k2, "valorB");
        collided.put(k3, "valorC");

        check("valorB".equals(collided.remove(k2)), "remove en cadena de colisión");
        check(collided.tombstoneCount() == 1, "debe quedar 1 tombstone");
        check(!collided.containsKey(k2), "k2 ya no debe existir");
        check("valorC".equals(collided.get(k3)), "k3 debe seguir accesible tras tombstone de k2");

        // Reinsertar reutilizando tombstone
        CollidingKey k4 = new CollidingKey("D");
        collided.put(k4, "valorD");
        check(collided.tombstoneCount() == 0, "tombstone reutilizado al insertar k4");
        check("valorD".equals(collided.get(k4)), "k4 accesible");

        System.out.println("=== Test 3: Redimensionamiento automático y limpieza ===");
        OpenHashMap<Integer, String> big = new OpenHashMap<>(4);
        int initialCap = big.capacity();
        for (int i = 0; i < 100; i++) {
            big.put(i, "v" + i);
        }
        check(big.capacity() > initialCap, "la capacidad debe crecer automáticamente");
        check(big.size() == 100, "deben existir 100 elementos");
        for (int i = 0; i < 100; i++) {
            check(("v" + i).equals(big.get(i)), "valor consistente para " + i);
        }

        System.out.println("=== Test 4: Iterador y detección de modificación concurrente ===");
        Set<Integer> seen = new HashSet<>();
        for (OpenHashMap.Entry<Integer, String> entry : big) {
            seen.add(entry.getKey());
        }
        check(seen.size() == 100, "el iterador debe recorrer los 100 elementos");

        boolean cmeThrown = false;
        try {
            var it = big.iterator();
            big.put(999, "extra");
            it.hasNext();
        } catch (ConcurrentModificationException e) {
            cmeThrown = true;
        }
        check(cmeThrown, "el iterador debe lanzar ConcurrentModificationException");

        System.out.println("Todos los tests de OpenHashMap pasaron correctamente. Capacidad final: " + big.capacity());
    }
}
