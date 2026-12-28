package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import res.restaurante.restaurante.ventas.entidad.Venta;

public interface VentaRepository extends JpaRepository<Venta,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('venta-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);
    Optional<Venta> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<Venta> findByIdPedido(Long order);
    java.util.List<Venta> findByIdSucursalAndIdSesionCajaOrderByFechaCobroDesc(Long branch,Long session);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select v from Venta v where v.idVenta=:sale and v.idSucursal=:branch")
    Optional<Venta> bloquear(@Param("sale") Long sale,@Param("branch") Long branch);
}
