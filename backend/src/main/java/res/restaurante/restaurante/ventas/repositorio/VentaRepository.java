package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.Venta;

public interface VentaRepository extends JpaRepository<Venta,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('venta-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);

    @Query(value = "SELECT * FROM ventas WHERE id_sucursal = :branch AND clave_idempotencia = :key", nativeQuery = true)
    Optional<Venta> findByIdSucursalAndClaveIdempotencia(@Param("branch") Long branch, @Param("key") String key);

    @Query(value = "SELECT * FROM ventas WHERE id_pedido = :order", nativeQuery = true)
    Optional<Venta> findByIdPedido(@Param("order") Long order);

    @Query(value = """
            SELECT * FROM ventas
            WHERE id_sucursal = :branch
              AND id_sesion_caja = :session
            ORDER BY fecha_cobro DESC
            """, nativeQuery = true)
    java.util.List<Venta> findByIdSucursalAndIdSesionCajaOrderByFechaCobroDesc(
            @Param("branch") Long branch,
            @Param("session") Long session);
    @Query(value = """
            SELECT v.*
            FROM ventas v
            WHERE v.id_venta = :sale
              AND v.id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<Venta> bloquear(@Param("sale") Long sale,@Param("branch") Long branch);
}
