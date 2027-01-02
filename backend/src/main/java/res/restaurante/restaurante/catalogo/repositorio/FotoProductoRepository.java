package res.restaurante.restaurante.catalogo.repositorio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.FotoProducto;
public interface FotoProductoRepository extends JpaRepository<FotoProducto, Long> {

    @Query(value = """
            SELECT * FROM fotos_producto
            WHERE id_producto = :idProducto
              AND vigente = TRUE
            LIMIT 1
            """, nativeQuery = true)
    Optional<FotoProducto> findFirstByIdProductoAndVigenteTrue(@Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT * FROM fotos_producto
            WHERE id_foto_producto = :id
              AND id_producto = :idProducto
              AND vigente = TRUE
            """, nativeQuery = true)
    Optional<FotoProducto> findByIdFotoProductoAndIdProductoAndVigenteTrue(
            @Param("id") Long id,
            @Param("idProducto") Long idProducto);
}
