# 01 — HashMap con Direccionamiento Abierto Genérico (`OpenHashMap<K, V>`)

- **Nivel:** Medio
- **Qué hace:** Implementa desde cero una tabla hash genérica basada en direccionamiento abierto con *linear probing*, marcadores de borrado (*tombstones*), redimensionamiento dinámico al superar el factor de carga (0.70) e iterador *fail-fast*.
- **Conceptos clave:** Tablas hash, resolución de colisiones por sondeo lineal, tombstones para preservar cadenas de búsqueda, *rehashing*, potencias de dos con máscara de bits y detección de modificación concurrente (`modCount`).
- **Cómo ejecutarlo:**
  ```bash
  javac *.java && java Main
  ```
