package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.CategoriaGasto;
public interface CategoriaGastoRepository extends JpaRepository<CategoriaGasto,Long> {

    @Query(value = """
            SELECT * FROM categorias_gasto
            WHERE id_categoria_gasto = :id
              AND id_sucursal = :branch
              AND activa = TRUE
            """, nativeQuery = true)
    Optional<CategoriaGasto> findByIdCategoriaGastoAndIdSucursalAndActivaTrue(
            @Param("id") Long id,
            @Param("branch") Long branch);

    @Query(value = "SELECT * FROM categorias_gasto WHERE id_sucursal = :branch ORDER BY nombre ASC", nativeQuery = true)
    List<CategoriaGasto> findAllByIdSucursalOrderByNombreAsc(@Param("branch") Long branch);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM categorias_gasto
            WHERE id_sucursal = :branch
              AND UPPER(nombre) = UPPER(:name))
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCase(@Param("branch") Long branch, @Param("name") String name);
}
