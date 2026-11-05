package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
public interface SesionCajaRepository extends JpaRepository<SesionCaja,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja:',:branch,':',:owner),471130))",nativeQuery=true)
    Integer bloquearResponsable(@Param("branch") Long branch,@Param("owner") Long owner);
    Optional<SesionCaja> findByIdSesionCajaAndIdSucursal(Long id,Long branch);
    Optional<SesionCaja> findByIdSucursalAndIdResponsableAndEstado(Long branch,Long owner,String state);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja-sesion:',:id),471131))",nativeQuery=true)
    Integer bloquearOperacion(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from SesionCaja s where s.idSesionCaja=:id and s.idSucursal=:branch")
    Optional<SesionCaja> bloquearPorId(@Param("id") Long id,@Param("branch") Long branch);
    List<SesionCaja> findAllByIdSucursalOrderByFechaAperturaDesc(Long branch);
}
