package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import res.restaurante.restaurante.inventario.entidad.ConteoInventario;

public interface ConteoInventarioRepository extends JpaRepository<ConteoInventario,Long> {
    @org.springframework.data.jpa.repository.Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('conteo:',:branch,':',:key),471121))",nativeQuery=true)
    Integer bloquearIdempotencia(@org.springframework.data.repository.query.Param("branch") Long branch,@org.springframework.data.repository.query.Param("key") String key);
    Optional<ConteoInventario> findFirstByIdSucursalAndEstado(Long branch,String state);
    Optional<ConteoInventario> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ConteoInventario> findByIdConteoInventarioAndIdSucursal(Long id,Long branch);
    List<ConteoInventario> findAllByIdSucursalOrderByFechaInicioDesc(Long branch);
}
