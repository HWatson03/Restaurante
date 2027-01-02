package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
public interface SesionCajaRepository extends JpaRepository<SesionCaja,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja-sucursal:',:branch),471130))",nativeQuery=true)
    Integer bloquearSucursal(@Param("branch") Long branch);

    @Query(value = "SELECT * FROM sesiones_caja WHERE id_sesion_caja = :id AND id_sucursal = :branch", nativeQuery = true)
    Optional<SesionCaja> findByIdSesionCajaAndIdSucursal(@Param("id") Long id, @Param("branch") Long branch);

    @Query(value = """
            SELECT * FROM sesiones_caja
            WHERE id_sucursal = :branch
              AND id_responsable = :owner
              AND estado = :state
            """, nativeQuery = true)
    Optional<SesionCaja> findByIdSucursalAndIdResponsableAndEstado(
            @Param("branch") Long branch,
            @Param("owner") Long owner,
            @Param("state") String state);

    @Query(value = "SELECT * FROM sesiones_caja WHERE id_sucursal = :branch AND estado = :state LIMIT 1", nativeQuery = true)
    Optional<SesionCaja> findFirstByIdSucursalAndEstado(@Param("branch") Long branch, @Param("state") String state);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM sesiones_caja
            WHERE id_sucursal = :branch
              AND estado = :state)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndEstado(@Param("branch") Long branch, @Param("state") String state);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('caja-sesion:',:id),471131))",nativeQuery=true)
    Integer bloquearOperacion(@Param("id") Long id);
    @Query(value = """
            SELECT s.*
            FROM sesiones_caja s
            WHERE s.id_sesion_caja = :id
              AND s.id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<SesionCaja> bloquearPorId(@Param("id") Long id,@Param("branch") Long branch);
    @org.springframework.data.jpa.repository.Modifying
    @Query(value="UPDATE despachos_cocina SET cancelado=now() WHERE id_sesion_caja=:session AND id_sucursal=:branch AND id_venta IS NULL AND id_consumo_interno IS NULL AND cancelado IS NULL AND entregado IS NULL",nativeQuery=true)
    int liberarPendientes(@Param("session") Long session,@Param("branch") Long branch);

    @Query(value = "SELECT * FROM sesiones_caja WHERE id_sucursal = :branch ORDER BY fecha_apertura DESC", nativeQuery = true)
    List<SesionCaja> findAllByIdSucursalOrderByFechaAperturaDesc(@Param("branch") Long branch);
}
