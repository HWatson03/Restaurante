package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {

    @Query(value = """
            SELECT * FROM unidades_medida
            WHERE id_sucursal = :idSucursal
              AND activa = TRUE
            ORDER BY nombre ASC
            """, nativeQuery = true)
    List<UnidadMedida> findAllByIdSucursalAndActivaTrueOrderByNombreAsc(@Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT * FROM unidades_medida
            WHERE id_unidad_medida = :id
              AND id_sucursal = :idSucursal
            """, nativeQuery = true)
    Optional<UnidadMedida> findByIdUnidadMedidaAndIdSucursal(
            @Param("id") Long id,
            @Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM unidades_medida
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre))
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCase(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM unidades_medida
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre)
              AND activa = TRUE)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM unidades_medida
            WHERE id_sucursal = :idSucursal
              AND UPPER(simbolo) = UPPER(:simbolo)
              AND activa = TRUE)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(
            @Param("idSucursal") Long idSucursal,
            @Param("simbolo") String simbolo);
}
