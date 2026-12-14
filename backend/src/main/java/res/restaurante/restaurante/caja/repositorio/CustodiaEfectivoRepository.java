package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import res.restaurante.restaurante.caja.entidad.CustodiaEfectivo;
public interface CustodiaEfectivoRepository extends JpaRepository<CustodiaEfectivo,Long> {
    List<CustodiaEfectivo> findAllByIdSesionCajaOrderByFechaCreacionDesc(Long session);
    @Query("select case when count(c)>0 then true else false end from CustodiaEfectivo c where c.estado='PENDIENTE' and c.saldoPendiente>0 and c.idSesionCajaSiguiente is null and c.idSesionCaja in (select s.idSesionCaja from SesionCaja s where s.idSucursal=:branch)")
    boolean existePendienteEnSucursal(@Param("branch") Long branch);
    @Query("select c from CustodiaEfectivo c where c.estado='PENDIENTE' and c.saldoPendiente>0 and c.idSesionCajaSiguiente is null and c.idSesionCaja in (select s.idSesionCaja from SesionCaja s where s.idSucursal=:branch) order by c.fechaCreacion desc")
    List<CustodiaEfectivo> pendientesEnSucursal(@Param("branch") Long branch);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from CustodiaEfectivo c where c.idCustodiaEfectivo=:id and c.idSesionCaja=:session") Optional<CustodiaEfectivo> bloquear(@Param("id") Long id,@Param("session") Long session);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from CustodiaEfectivo c where c.idSesionCaja=:session and c.estado='PENDIENTE' and c.saldoPendiente>0") Optional<CustodiaEfectivo> bloquearPendiente(@Param("session") Long session);
    Optional<CustodiaEfectivo> findByIdCustodiaEfectivoAndIdSesionCaja(Long id,Long session);
}
