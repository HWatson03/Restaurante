package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.RecetaVersion;
public interface RecetaVersionRepository extends JpaRepository<RecetaVersion, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471116)", nativeQuery=true)
    Integer bloquearCreacionVersiones();
    @Query(value = """
            SELECT coalesce(max(r.numero_version),0)
            FROM recetas_versiones r
            WHERE r.id_producto = :idProducto
              AND r.id_variante_producto IS NOT DISTINCT FROM CAST(:idVariante AS bigint)
            """, nativeQuery = true)
    int obtenerUltimaVersion(@Param("idProducto") Long idProducto, @Param("idVariante") Long idVariante);

    @Query(value = """
            SELECT * FROM recetas_versiones
            WHERE id_producto = :idProducto
              AND id_variante_producto IS NOT DISTINCT FROM CAST(:idVariante AS bigint)
            ORDER BY numero_version DESC
            """, nativeQuery = true)
    List<RecetaVersion> findAllByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(
            @Param("idProducto") Long idProducto,
            @Param("idVariante") Long idVariante);

    @Query(value = """
            SELECT * FROM recetas_versiones
            WHERE id_producto = :idProducto
              AND id_variante_producto IS NOT DISTINCT FROM CAST(:idVariante AS bigint)
            ORDER BY numero_version DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<RecetaVersion> findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(
            @Param("idProducto") Long idProducto,
            @Param("idVariante") Long idVariante);

    @Query(value = """
            SELECT * FROM recetas_versiones
            WHERE id_receta_version = :id
              AND id_producto = :idProducto
            """, nativeQuery = true)
    Optional<RecetaVersion> findByIdRecetaVersionAndIdProducto(
            @Param("id") Long id,
            @Param("idProducto") Long idProducto);
}
