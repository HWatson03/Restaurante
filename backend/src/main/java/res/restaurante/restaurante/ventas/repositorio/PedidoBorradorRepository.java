package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.PedidoBorrador;

public interface PedidoBorradorRepository extends JpaRepository<PedidoBorrador,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);

    @Query(value = """
            SELECT * FROM pedidos_borrador
            WHERE id_sucursal = :branch
              AND clave_idempotencia = :key
            """, nativeQuery = true)
    Optional<PedidoBorrador> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = "SELECT * FROM pedidos_borrador WHERE id_pedido = :id AND id_sucursal = :branch", nativeQuery = true)
    Optional<PedidoBorrador> findByIdPedidoAndIdSucursal(@Param("id") Long id, @Param("branch") Long branch);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-oper:',:branch,':',:id),471140))",nativeQuery=true)
    Integer bloquearOperacion(@Param("id") Long id,@Param("branch") Long branch);
    @Query(value = """
            SELECT p.*
            FROM pedidos_borrador p
            WHERE p.id_pedido = :id
              AND p.id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<PedidoBorrador> bloquear(@Param("id") Long id,@Param("branch") Long branch);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('venta-orden:',CAST(:branch AS text),':',CAST(:day AS text)),471140))",nativeQuery=true)
    Integer bloquearNumeroOrden(@Param("branch") Long branch,@Param("day") java.time.LocalDate day);
    @Query(value = """
            SELECT coalesce(max(v.numero_orden),0)
            FROM ventas v
            WHERE v.id_sucursal = :branch
              AND v.fecha_operativa = :day
            """, nativeQuery = true)
    int ultimaOrden(@Param("branch") Long branch,@Param("day") java.time.LocalDate day);
}
