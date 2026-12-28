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
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja-sucursal:',:branch),471130))",nativeQuery=true)
    Integer bloquearSucursal(@Param("branch") Long branch);
    Optional<SesionCaja> findByIdSesionCajaAndIdSucursal(Long id,Long branch);
    Optional<SesionCaja> findByIdSucursalAndIdResponsableAndEstado(Long branch,Long owner,String state);
    Optional<SesionCaja> findFirstByIdSucursalAndEstado(Long branch,String state);
    boolean existsByIdSucursalAndEstado(Long branch,String state);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja-sesion:',:id),471131))",nativeQuery=true)
    Integer bloquearOperacion(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from SesionCaja s where s.idSesionCaja=:id and s.idSucursal=:branch")
    Optional<SesionCaja> bloquearPorId(@Param("id") Long id,@Param("branch") Long branch);
    @org.springframework.data.jpa.repository.Modifying
    @Query(value="UPDATE despachos_cocina SET cancelado=now() WHERE id_sesion_caja=:session AND id_sucursal=:branch AND id_venta IS NULL AND id_consumo_interno IS NULL AND cancelado IS NULL AND entregado IS NULL",nativeQuery=true)
    int liberarPendientes(@Param("session") Long session,@Param("branch") Long branch);
    List<SesionCaja> findAllByIdSucursalOrderByFechaAperturaDesc(Long branch);
}
