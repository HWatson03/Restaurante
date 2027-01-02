package res.restaurante.restaurante.acceso.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import res.restaurante.restaurante.acceso.entidad.Sucursal;

public interface SucursalRepository extends JpaRepository<Sucursal, Long> {

    @Query(value = "SELECT * FROM sucursales WHERE activa = TRUE ORDER BY nombre ASC", nativeQuery = true)
    List<Sucursal> findAllByActivaTrueOrderByNombreAsc();

    @Query(value = "SELECT * FROM sucursales WHERE id_sucursal = :idSucursal AND activa = TRUE", nativeQuery = true)
    Optional<Sucursal> findByIdSucursalAndActivaTrue(@Param("idSucursal") Long idSucursal);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM sucursales WHERE UPPER(nombre) = UPPER(:nombre))", nativeQuery = true)
    boolean existsByNombreIgnoreCase(@Param("nombre") String nombre);
}
