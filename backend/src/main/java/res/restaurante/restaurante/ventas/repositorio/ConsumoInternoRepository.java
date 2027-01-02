package res.restaurante.restaurante.ventas.repositorio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.ConsumoInterno;

public interface ConsumoInternoRepository extends JpaRepository<ConsumoInterno,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('consumo-idem:',:branch,':',:key),471140))",nativeQuery=true)
    Integer bloquearIdempotencia(@Param("branch") Long branch,@Param("key") String key);

    @Query(value = """
            SELECT * FROM consumos_internos
            WHERE id_sucursal = :idSucursal
              AND clave_idempotencia = :claveIdempotencia
            """, nativeQuery = true)
    Optional<ConsumoInterno> findByIdSucursalAndClaveIdempotencia(
            @Param("idSucursal") Long idSucursal,
            @Param("claveIdempotencia") String claveIdempotencia);

    @Query(value = """
            SELECT * FROM consumos_internos
            WHERE id_consumo_interno = :idConsumoInterno
              AND id_sucursal = :idSucursal
            """, nativeQuery = true)
    Optional<ConsumoInterno> findByIdConsumoInternoAndIdSucursal(
            @Param("idConsumoInterno") Long idConsumoInterno,
            @Param("idSucursal") Long idSucursal);
}
