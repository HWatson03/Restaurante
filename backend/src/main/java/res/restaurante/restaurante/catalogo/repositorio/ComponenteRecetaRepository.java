package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.ComponenteReceta;
public interface ComponenteRecetaRepository extends JpaRepository<ComponenteReceta, Long> {

    @Query(value = """
            SELECT * FROM componentes_receta
            WHERE id_receta_version = :idRecetaVersion
            ORDER BY orden ASC
            """, nativeQuery = true)
    List<ComponenteReceta> findAllByIdRecetaVersionOrderByOrdenAsc(@Param("idRecetaVersion") Long idRecetaVersion);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM componentes_receta
            WHERE id_unidad_medida = :idUnidadMedida)
            """, nativeQuery = true)
    boolean existsByIdUnidadMedida(@Param("idUnidadMedida") Long idUnidadMedida);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM componentes_receta
            WHERE id_producto_insumo = :idProductoInsumo)
            """, nativeQuery = true)
    boolean existsByIdProductoInsumo(@Param("idProductoInsumo") Long idProductoInsumo);
}
