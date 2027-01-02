package res.restaurante.restaurante.inventario.repositorio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.ReservaInventario;

public interface ReservaInventarioRepository extends JpaRepository<ReservaInventario,Long> {

    @Query(value = """
            SELECT * FROM reservas_inventario
            WHERE id_sucursal = :branch
              AND clave_idempotencia = :key
            """, nativeQuery = true)
    Optional<ReservaInventario> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM reservas_inventario
            WHERE id_reserva_inventario = :id
              AND id_sucursal = :branch
            """, nativeQuery = true)
    Optional<ReservaInventario> findByIdReservaInventarioAndIdSucursal(
            @Param("id") Long id,
            @Param("branch") Long branch);

    @Query(value = """
            SELECT * FROM reservas_inventario
            WHERE id_reserva_inventario = :id
              AND id_sucursal = :branch
              AND id_producto = :product
            """, nativeQuery = true)
    Optional<ReservaInventario> findByIdReservaInventarioAndIdSucursalAndIdProducto(
            @Param("id") Long id,
            @Param("branch") Long branch,
            @Param("product") Long product);
    @Query(value = """
            SELECT coalesce(sum(r.cantidad),0)
            FROM reservas_inventario r
            WHERE r.id_sucursal = :branch
              AND r.id_producto = :product
              AND r.estado = 'ACTIVA'
              AND r.fecha_expiracion > :now
            """, nativeQuery = true)
    BigDecimal cantidadActiva(@Param("branch") Long branch,@Param("product") Long product,@Param("now") Instant now);

    @Query(value = """
            SELECT * FROM reservas_inventario
            WHERE id_sucursal = :branch
              AND id_producto = :product
              AND estado = :state
              AND fecha_expiracion <= :now
            """, nativeQuery = true)
    List<ReservaInventario> findAllByIdSucursalAndIdProductoAndEstadoAndFechaExpiracionLessThanEqual(
            @Param("branch") Long branch,
            @Param("product") Long product,
            @Param("state") String state,
            @Param("now") Instant now);
}
