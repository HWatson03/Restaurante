package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.DetalleConteoInventario;

public interface DetalleConteoInventarioRepository extends JpaRepository<DetalleConteoInventario,Long> {
    List<DetalleConteoInventario> findAllByIdConteoInventarioOrderByIdProducto(Long countId);
    Optional<DetalleConteoInventario> findByIdConteoInventarioAndIdProducto(Long countId,Long productId);
    @Query(value = """
            SELECT count(*)
            FROM detalle_conteo_inventario d
            JOIN conteos_inventario c ON c.id_conteo_inventario = d.id_conteo_inventario
            WHERE d.id_conteo_inventario = :countId
              AND d.id_producto = :productId
              AND c.estado = 'ABIERTO'
            """, nativeQuery = true)
    long existeArticuloEnConteoAbierto(@Param("countId") Long countId,@Param("productId") Long productId);
    @Query(value = """
            SELECT count(*)
            FROM detalle_conteo_inventario d
            JOIN conteos_inventario c ON c.id_conteo_inventario = d.id_conteo_inventario
            WHERE d.id_producto = :productId
              AND c.id_sucursal = :branch
              AND c.estado = 'ABIERTO'
            """, nativeQuery = true)
    long articuloEnConteoAbierto(@Param("branch") Long branch,@Param("productId") Long productId);
}
