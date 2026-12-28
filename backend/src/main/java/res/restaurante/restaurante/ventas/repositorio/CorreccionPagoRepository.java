package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.ventas.entidad.CorreccionPago;

public interface CorreccionPagoRepository extends JpaRepository<CorreccionPago,Long> {
    Optional<CorreccionPago> findFirstByIdVentaOrderByIdCorreccionPagoDesc(Long venta);
    Optional<CorreccionPago> findByIdSucursalAndClaveIdempotencia(Long sucursal,String clave);
}
