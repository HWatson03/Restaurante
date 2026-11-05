package res.restaurante.restaurante.acceso.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import res.restaurante.restaurante.acceso.entidad.Sucursal;

public interface SucursalRepository extends JpaRepository<Sucursal, Long> {
    List<Sucursal> findAllByActivaTrueOrderByNombreAsc();
    Optional<Sucursal> findByIdSucursalAndActivaTrue(Long idSucursal);
    boolean existsByNombreIgnoreCase(String nombre);
}
