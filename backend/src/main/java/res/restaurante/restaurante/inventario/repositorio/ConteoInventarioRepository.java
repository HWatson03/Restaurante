package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.ConteoInventario;

public interface ConteoInventarioRepository extends JpaRepository<ConteoInventario,Long> {
    @org.springframework.data.jpa.repository.Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat('conteo:',:branch,':',:key),471121))",nativeQuery=true)
    Integer bloquearIdempotencia(@org.springframework.data.repository.query.Param("branch") Long branch,@org.springframework.data.repository.query.Param("key") String key);

    @Query(value = """
            SELECT * FROM conteos_inventario
            WHERE id_sucursal = :branch
              AND estado = :state
            LIMIT 1
            """, nativeQuery = true)
    Optional<ConteoInventario> findFirstByIdSucursalAndEstado(
            @Param("branch") Long branch,
            @Param("state") String state);

    @Query(value = """
            SELECT * FROM conteos_inventario
            WHERE id_sucursal = :branch
              AND clave_idempotencia IS NOT DISTINCT FROM CAST(:key AS text)
            """, nativeQuery = true)
    Optional<ConteoInventario> findByIdSucursalAndClaveIdempotencia(
            @Param("branch") Long branch,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM conteos_inventario
            WHERE id_conteo_inventario = :id
              AND id_sucursal = :branch
            FOR UPDATE
            """, nativeQuery = true)
    Optional<ConteoInventario> findByIdConteoInventarioAndIdSucursal(
            @Param("id") Long id,
            @Param("branch") Long branch);

    @Query(value = """
            SELECT * FROM conteos_inventario
            WHERE id_sucursal = :branch
            ORDER BY fecha_inicio DESC
            """, nativeQuery = true)
    List<ConteoInventario> findAllByIdSucursalOrderByFechaInicioDesc(@Param("branch") Long branch);
}
