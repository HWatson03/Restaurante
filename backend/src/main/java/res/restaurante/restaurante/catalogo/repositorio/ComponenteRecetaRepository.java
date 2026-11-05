package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.ComponenteReceta;
public interface ComponenteRecetaRepository extends JpaRepository<ComponenteReceta, Long> {
    List<ComponenteReceta> findAllByIdRecetaVersionOrderByOrdenAsc(Long idRecetaVersion);
    boolean existsByIdUnidadMedida(Long idUnidadMedida);
    boolean existsByIdProductoInsumo(Long idProductoInsumo);
}
