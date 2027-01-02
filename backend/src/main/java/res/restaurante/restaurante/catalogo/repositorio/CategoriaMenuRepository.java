package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.CategoriaMenu;
public interface CategoriaMenuRepository extends JpaRepository<CategoriaMenu, Long> {

    @Query(value = """
            SELECT * FROM categorias_menu
            WHERE id_sucursal = :idSucursal
              AND activa = TRUE
            ORDER BY nombre ASC
            """, nativeQuery = true)
    List<CategoriaMenu> findAllByIdSucursalAndActivaTrueOrderByNombreAsc(@Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT * FROM categorias_menu
            WHERE id_categoria_menu = :id
              AND id_sucursal = :idSucursal
            """, nativeQuery = true)
    Optional<CategoriaMenu> findByIdCategoriaMenuAndIdSucursal(
            @Param("id") Long id,
            @Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM categorias_menu
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre))
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCase(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM categorias_menu
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre)
              AND activa = TRUE)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);
}
