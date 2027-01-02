package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.MovimientoInventario;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario,Long> {
    @Query(value="SELECT id_movimiento_inventario FROM movimientos_inventario WHERE id_consumo_interno=:consumo ORDER BY id_movimiento_inventario",nativeQuery=true)
    List<Long> findIdsByIdConsumoInterno(@Param("consumo") Long consumo);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND clave_idempotencia IS NOT DISTINCT FROM CAST(:key AS text)
            """, nativeQuery = true)
    Optional<MovimientoInventario> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_movimiento_inventario = :id
              AND id_sucursal = :branch
            """, nativeQuery = true)
    Optional<MovimientoInventario> findByIdMovimientoInventarioAndIdSucursal(
            @Param("id") Long id,
            @Param("branch") Long branch);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND clave_idempotencia IS NOT DISTINCT FROM CAST(:key AS text)
            ORDER BY id_movimiento_inventario ASC
            """, nativeQuery = true)
    List<MovimientoInventario> findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
              AND clave_idempotencia IS NOT DISTINCT FROM CAST(:key AS text)
            ORDER BY id_movimiento_inventario ASC
            """, nativeQuery = true)
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(
            @Param("branch") Long branch,
            @Param("product") Long product,
            @Param("key") String key);

    @Query(value = """
            SELECT COUNT(*) FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
            """, nativeQuery = true)
    long countByIdSucursalAndIdProducto(@Param("branch") Long branch, @Param("product") Long product);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
              AND tipo = :type)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndIdProductoAndTipo(
            @Param("branch") Long branch,
            @Param("product") Long product,
            @Param("type") String type);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
            ORDER BY fecha_creacion DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
            """, nativeQuery = true)
    Page<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(
            @Param("branch") Long branch,
            @Param("product") Long product,
            Pageable pageable);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
            ORDER BY fecha_creacion DESC
            """, nativeQuery = true)
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(
            @Param("branch") Long branch,
            @Param("product") Long product);

    @Query(value = """
            SELECT * FROM movimientos_inventario
            WHERE id_venta IS NOT DISTINCT FROM CAST(:sale AS bigint)
              AND id_producto = :product
              AND tipo = :type
            ORDER BY id_movimiento_inventario ASC
            """, nativeQuery = true)
    List<MovimientoInventario> findAllByIdVentaAndIdProductoAndTipoOrderByIdMovimientoInventarioAsc(
            @Param("sale") Long sale,
            @Param("product") Long product,
            @Param("type") String type);
}
