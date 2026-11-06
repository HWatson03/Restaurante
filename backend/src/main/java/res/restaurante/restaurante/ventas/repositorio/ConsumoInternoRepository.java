package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.ConsumoInterno;

public interface ConsumoInternoRepository extends JpaRepository<ConsumoInterno,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('consumo-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);
    Optional<ConsumoInterno> findByIdSucursalAndClaveIdempotencia(Long idSucursal,String claveIdempotencia);
    Optional<ConsumoInterno> findByIdConsumoInternoAndIdSucursal(Long idConsumoInterno,Long idSucursal);
}
