package res.restaurante.restaurante.acceso.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

import res.restaurante.restaurante.acceso.entidad.Rol;

public interface RolRepository extends JpaRepository<Rol, Long> {
    List<Rol> findAllByActivoTrueOrderByNombreAsc();
}
