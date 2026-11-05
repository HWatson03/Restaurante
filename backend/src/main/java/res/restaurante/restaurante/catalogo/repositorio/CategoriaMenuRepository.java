package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.CategoriaMenu;
public interface CategoriaMenuRepository extends JpaRepository<CategoriaMenu, Long> {
    List<CategoriaMenu> findAllByIdSucursalAndActivaTrueOrderByNombreAsc(Long idSucursal);
    Optional<CategoriaMenu> findByIdCategoriaMenuAndIdSucursal(Long id, Long idSucursal);
    boolean existsByIdSucursalAndNombreIgnoreCase(Long idSucursal, String nombre);
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(Long idSucursal, String nombre);
}
