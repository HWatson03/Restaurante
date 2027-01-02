package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.Gasto;
public interface GastoRepository extends JpaRepository<Gasto,Long> {

    @Query(value = "SELECT * FROM gastos WHERE id_sesion_caja = :session AND clave_idempotencia = :key", nativeQuery = true)
    Optional<Gasto> findByIdSesionCajaAndClaveIdempotencia(@Param("session") Long session, @Param("key") String key);

    @Query(value = "SELECT * FROM gastos WHERE id_gasto = :id AND id_sucursal = :branch", nativeQuery = true)
    Optional<Gasto> findByIdGastoAndIdSucursal(@Param("id") Long id, @Param("branch") Long branch);

    @Query(value = """
            SELECT * FROM gastos
            WHERE id_gasto_revertido IS NOT DISTINCT FROM CAST(:idGastoRevertido AS bigint)
            """, nativeQuery = true)
    Optional<Gasto> findByIdGastoRevertido(@Param("idGastoRevertido") Long idGastoRevertido);
    @Query(value = """
            SELECT g.*
            FROM gastos g
            WHERE g.id_gasto = :id
              AND g.id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<Gasto> bloquear(@Param("id") Long id,@Param("branch") Long branch);

    @Query(value = "SELECT * FROM gastos WHERE id_sucursal = :branch ORDER BY fecha_creacion DESC", nativeQuery = true)
    List<Gasto> findAllByIdSucursalOrderByFechaCreacionDesc(@Param("branch") Long branch);
}
