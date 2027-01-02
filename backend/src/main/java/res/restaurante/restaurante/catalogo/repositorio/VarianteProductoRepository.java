package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.VarianteProducto;
public interface VarianteProductoRepository extends JpaRepository<VarianteProducto, Long> {

    @Query(value = """
            SELECT * FROM variantes_producto
            WHERE id_producto = :idProducto
              AND activa = TRUE
            ORDER BY id_variante_producto ASC
            """, nativeQuery = true)
    List<VarianteProducto> findAllByIdProductoAndActivaTrueOrderByIdVarianteProductoAsc(
            @Param("idProducto") Long idProducto);

    @Query(value = "SELECT * FROM variantes_producto WHERE id_producto = :idProducto ORDER BY nombre ASC", nativeQuery = true)
    List<VarianteProducto> findAllByIdProductoOrderByNombreAsc(@Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT * FROM variantes_producto
            WHERE id_variante_producto = :id
              AND id_producto = :idProducto
            """, nativeQuery = true)
    Optional<VarianteProducto> findByIdVarianteProductoAndIdProducto(
            @Param("id") Long id,
            @Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM variantes_producto
            WHERE id_producto = :idProducto
              AND UPPER(nombre) = UPPER(:nombre))
            """, nativeQuery = true)
    boolean existsByIdProductoAndNombreIgnoreCase(
            @Param("idProducto") Long idProducto,
            @Param("nombre") String nombre);
}
