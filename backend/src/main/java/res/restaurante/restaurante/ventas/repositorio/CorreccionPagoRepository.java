package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.CorreccionPago;

public interface CorreccionPagoRepository extends JpaRepository<CorreccionPago,Long> {

    @Query(value = """
            SELECT * FROM correcciones_pago
            WHERE id_venta = :venta
            ORDER BY id_correccion_pago DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<CorreccionPago> findFirstByIdVentaOrderByIdCorreccionPagoDesc(@Param("venta") Long venta);

    @Query(value = """
            SELECT * FROM correcciones_pago
            WHERE id_sucursal = :sucursal
              AND clave_idempotencia = :clave
            """, nativeQuery = true)
    Optional<CorreccionPago> findByIdSucursalAndClaveIdempotencia(
            @Param("sucursal") Long sucursal,
            @Param("clave") String clave);
}
