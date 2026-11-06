package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
public interface ProductoCatalogoRepository extends JpaRepository<ProductoCatalogo, Long> {
    List<ProductoCatalogo> findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(Long idSucursal);
    Page<ProductoCatalogo> findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(Long idSucursal, Pageable pageable);
    Optional<ProductoCatalogo> findByIdProductoAndIdSucursal(Long id, Long idSucursal);
    boolean existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(Long idSucursal, String tipo, String nombre);
    boolean existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(Long idUnidadBase, Long idSucursal);
}
