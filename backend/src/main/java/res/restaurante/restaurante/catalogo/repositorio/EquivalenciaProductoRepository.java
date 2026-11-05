package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.EquivalenciaProducto;
public interface EquivalenciaProductoRepository extends JpaRepository<EquivalenciaProducto, Long> {
    List<EquivalenciaProducto> findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(Long idProducto);
    Optional<EquivalenciaProducto> findByIdEquivalenciaProductoAndIdProducto(Long id, Long idProducto);
    boolean existsByIdUnidadPresentacionAndActivaTrue(Long idUnidadPresentacion);
    boolean existsByIdProductoAndActivaTrue(Long idProducto);
}
