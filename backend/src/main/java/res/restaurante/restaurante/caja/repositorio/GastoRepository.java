package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.Gasto;
public interface GastoRepository extends JpaRepository<Gasto,Long> {
    Optional<Gasto> findByIdSesionCajaAndClaveIdempotencia(Long session,String key);
    Optional<Gasto> findByIdGastoAndIdSucursal(Long id,Long branch);
    Optional<Gasto> findByIdGastoRevertido(Long idGastoRevertido);
    @Query(value = """
            SELECT g.*
            FROM gastos g
            WHERE g.id_gasto = :id
              AND g.id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<Gasto> bloquear(@Param("id") Long id,@Param("branch") Long branch);
    List<Gasto> findAllByIdSucursalOrderByFechaCreacionDesc(Long branch);
}
