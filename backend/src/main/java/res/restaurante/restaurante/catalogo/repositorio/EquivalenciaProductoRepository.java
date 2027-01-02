package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.EquivalenciaProducto;
public interface EquivalenciaProductoRepository extends JpaRepository<EquivalenciaProducto, Long> {

    @Query(value = """
            SELECT * FROM equivalencias_producto
            WHERE id_producto = :idProducto
              AND activa = TRUE
            ORDER BY id_equivalencia_producto ASC
            """, nativeQuery = true)
    List<EquivalenciaProducto> findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(
            @Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT * FROM equivalencias_producto
            WHERE id_equivalencia_producto = :id
              AND id_producto = :idProducto
            """, nativeQuery = true)
    Optional<EquivalenciaProducto> findByIdEquivalenciaProductoAndIdProducto(
            @Param("id") Long id,
            @Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM equivalencias_producto
            WHERE id_unidad_presentacion = :idUnidadPresentacion
              AND activa = TRUE)
            """, nativeQuery = true)
    boolean existsByIdUnidadPresentacionAndActivaTrue(@Param("idUnidadPresentacion") Long idUnidadPresentacion);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM equivalencias_producto
            WHERE id_producto = :idProducto
              AND activa = TRUE)
            """, nativeQuery = true)
    boolean existsByIdProductoAndActivaTrue(@Param("idProducto") Long idProducto);
}
