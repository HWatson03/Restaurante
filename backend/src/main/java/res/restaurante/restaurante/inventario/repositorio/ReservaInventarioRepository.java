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
    @Query("select coalesce(sum(r.cantidad),0) from ReservaInventario r where r.idSucursal=:branch and r.idProducto=:product and r.estado='ACTIVA' and r.fechaExpiracion>:now")
    BigDecimal cantidadActiva(@Param("branch") Long branch,@Param("product") Long product,@Param("now") Instant now);
    List<ReservaInventario> findAllByIdSucursalAndIdProductoAndEstadoAndFechaExpiracionLessThanEqual(Long branch,Long product,String state,Instant now);
}
