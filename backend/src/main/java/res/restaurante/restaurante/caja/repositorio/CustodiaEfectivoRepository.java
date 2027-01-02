package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.CustodiaEfectivo;
public interface CustodiaEfectivoRepository extends JpaRepository<CustodiaEfectivo,Long> {

    @Query(value = """
            SELECT * FROM custodias_efectivo
            WHERE id_sesion_caja = :session
            ORDER BY fecha_creacion DESC
            """, nativeQuery = true)
    List<CustodiaEfectivo> findAllByIdSesionCajaOrderByFechaCreacionDesc(@Param("session") Long session);
    @Query(value = """
            SELECT count(*) > 0
            FROM custodias_efectivo c
            WHERE c.estado = 'PENDIENTE'
              AND c.saldo_pendiente > 0
              AND c.id_sesion_caja_siguiente IS NULL
              AND c.id_sesion_caja IN (
                SELECT s.id_sesion_caja
                FROM sesiones_caja s
                WHERE s.id_sucursal = :branch
              )
            """, nativeQuery = true)
    boolean existePendienteEnSucursal(@Param("branch") Long branch);
    @Query(value = """
            SELECT c.*
            FROM custodias_efectivo c
            WHERE c.estado = 'PENDIENTE'
              AND c.saldo_pendiente > 0
              AND c.id_sesion_caja_siguiente IS NULL
              AND c.id_sesion_caja IN (
                SELECT s.id_sesion_caja
                FROM sesiones_caja s
                WHERE s.id_sucursal = :branch
              )
            ORDER BY c.fecha_creacion DESC
            """, nativeQuery = true)
    List<CustodiaEfectivo> pendientesEnSucursal(@Param("branch") Long branch);
    @Query(value = """
            SELECT c.*
            FROM custodias_efectivo c
            WHERE c.id_custodia_efectivo = :id
              AND c.id_sesion_caja = :session
            FOR UPDATE
            """, nativeQuery = true)
    Optional<CustodiaEfectivo> bloquear(@Param("id") Long id,@Param("session") Long session);
    @Query(value = """
            SELECT c.*
            FROM custodias_efectivo c
            WHERE c.id_sesion_caja = :session
              AND c.estado = 'PENDIENTE'
              AND c.saldo_pendiente > 0
            FOR UPDATE
            """, nativeQuery = true)
    Optional<CustodiaEfectivo> bloquearPendiente(@Param("session") Long session);

    @Query(value = """
            SELECT * FROM custodias_efectivo
            WHERE id_custodia_efectivo = :id
              AND id_sesion_caja = :session
            """, nativeQuery = true)
    Optional<CustodiaEfectivo> findByIdCustodiaEfectivoAndIdSesionCaja(
            @Param("id") Long id,
            @Param("session") Long session);
}
