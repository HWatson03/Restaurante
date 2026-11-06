package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.PedidoOperacion;

public interface PedidoOperacionRepository extends JpaRepository<PedidoOperacion,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-op-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);
    Optional<PedidoOperacion> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<PedidoOperacion> findByIdSucursalAndClaveIdempotenciaAndIdPedido(Long branch,String key,Long order);
}
