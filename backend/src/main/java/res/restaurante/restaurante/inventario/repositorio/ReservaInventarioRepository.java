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
    Optional<ReservaInventario> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<ReservaInventario> findByIdReservaInventarioAndIdSucursal(Long id,Long branch);
    Optional<ReservaInventario> findByIdReservaInventarioAndIdSucursalAndIdProducto(Long id,Long branch,Long product);
    @Query(value = """
            SELECT coalesce(sum(r.cantidad),0)
            FROM reservas_inventario r
            WHERE r.id_sucursal = :branch
              AND r.id_producto = :product
              AND r.estado = 'ACTIVA'
              AND r.fecha_expiracion > :now
            """, nativeQuery = true)
    BigDecimal cantidadActiva(@Param("branch") Long branch,@Param("product") Long product,@Param("now") Instant now);
    List<ReservaInventario> findAllByIdSucursalAndIdProductoAndEstadoAndFechaExpiracionLessThanEqual(Long branch,Long product,String state,Instant now);
}
