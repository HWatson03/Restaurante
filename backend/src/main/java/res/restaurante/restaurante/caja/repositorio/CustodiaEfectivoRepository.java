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
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select c from CustodiaEfectivo c where c.idCustodiaEfectivo=:id and c.idSesionCaja=:session") Optional<CustodiaEfectivo> bloquear(@Param("id") Long id,@Param("session") Long session);
    Optional<CustodiaEfectivo> findByIdCustodiaEfectivoAndIdSesionCaja(Long id,Long session);
}
