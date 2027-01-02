package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
public interface ProductoCatalogoRepository extends JpaRepository<ProductoCatalogo, Long> {

    @Query(value = """
            SELECT * FROM productos_catalogo
            WHERE id_sucursal = :idSucursal
              AND archivado = FALSE
            ORDER BY nombre ASC
            """, nativeQuery = true)
    List<ProductoCatalogo> findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(
            @Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT * FROM productos_catalogo
            WHERE id_sucursal = :idSucursal
              AND archivado = FALSE
            ORDER BY nombre ASC
            """,
            countQuery = """
            SELECT COUNT(*) FROM productos_catalogo
            WHERE id_sucursal = :idSucursal
              AND archivado = FALSE
            """, nativeQuery = true)
    Page<ProductoCatalogo> findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(
            @Param("idSucursal") Long idSucursal,
            Pageable pageable);

    @Query(value = """
            SELECT * FROM productos_catalogo
            WHERE id_producto = :id
              AND id_sucursal = :idSucursal
            """, nativeQuery = true)
    Optional<ProductoCatalogo> findByIdProductoAndIdSucursal(
            @Param("id") Long id,
            @Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM productos_catalogo
            WHERE id_sucursal = :idSucursal
              AND tipo = :tipo
              AND UPPER(nombre) = UPPER(:nombre)
              AND archivado = FALSE)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(
            @Param("idSucursal") Long idSucursal,
            @Param("tipo") String tipo,
            @Param("nombre") String nombre);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM productos_catalogo
            WHERE id_unidad_base IS NOT DISTINCT FROM CAST(:idUnidadBase AS bigint)
              AND id_sucursal = :idSucursal
              AND activo = TRUE
              AND archivado = FALSE)
            """, nativeQuery = true)
    boolean existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(
            @Param("idUnidadBase") Long idUnidadBase,
            @Param("idSucursal") Long idSucursal);
}
