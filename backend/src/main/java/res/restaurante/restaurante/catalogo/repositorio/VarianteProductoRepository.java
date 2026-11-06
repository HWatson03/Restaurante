package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.VarianteProducto;
public interface VarianteProductoRepository extends JpaRepository<VarianteProducto, Long> {
    List<VarianteProducto> findAllByIdProductoAndActivaTrueOrderByIdVarianteProductoAsc(Long idProducto);
    List<VarianteProducto> findAllByIdProductoOrderByNombreAsc(Long idProducto);
    Optional<VarianteProducto> findByIdVarianteProductoAndIdProducto(Long id, Long idProducto);
    boolean existsByIdProductoAndNombreIgnoreCase(Long idProducto, String nombre);
}
