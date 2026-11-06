package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.PedidoBorrador;

public interface PedidoBorradorRepository extends JpaRepository<PedidoBorrador,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);
    Optional<PedidoBorrador> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<PedidoBorrador> findByIdPedidoAndIdSucursal(Long id,Long branch);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('pedido-oper:',:branch,':',:id),471140))",nativeQuery=true)
    Integer bloquearOperacion(@Param("id") Long id,@Param("branch") Long branch);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PedidoBorrador p where p.idPedido=:id and p.idSucursal=:branch")
    Optional<PedidoBorrador> bloquear(@Param("id") Long id,@Param("branch") Long branch);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('venta-orden:',CAST(:branch AS text),':',CAST(:day AS text)),471140))",nativeQuery=true)
    Integer bloquearNumeroOrden(@Param("branch") Long branch,@Param("day") java.time.LocalDate day);
    @Query("select coalesce(max(v.numeroOrden),0) from Venta v where v.idSucursal=:branch and v.fechaOperativa=:day")
    int ultimaOrden(@Param("branch") Long branch,@Param("day") java.time.LocalDate day);
}
