package res.restaurante.restaurante.catalogo.repositorio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.FotoProducto;
public interface FotoProductoRepository extends JpaRepository<FotoProducto, Long> {
    Optional<FotoProducto> findFirstByIdProductoAndVigenteTrue(Long idProducto);
    Optional<FotoProducto> findByIdFotoProductoAndIdProductoAndVigenteTrue(Long id, Long idProducto);
}
