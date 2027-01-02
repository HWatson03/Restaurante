package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.PedidoOperacion;

public interface PedidoOperacionRepository extends JpaRepository<PedidoOperacion,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-op-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);

    @Query(value = """
            SELECT * FROM pedido_operaciones
            WHERE id_sucursal = :branch
              AND clave_idempotencia = :key
            """, nativeQuery = true)
    Optional<PedidoOperacion> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM pedido_operaciones
            WHERE id_sucursal = :branch
              AND clave_idempotencia = :key
              AND id_pedido = :order
            """, nativeQuery = true)
    Optional<PedidoOperacion> findByIdSucursalAndClaveIdempotenciaAndIdPedido(
            @Param("branch") Long branch,
            @Param("key") String key,
            @Param("order") Long order);
}
