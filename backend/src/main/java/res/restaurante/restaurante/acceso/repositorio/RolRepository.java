package res.restaurante.restaurante.acceso.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import res.restaurante.restaurante.acceso.entidad.Rol;

public interface RolRepository extends JpaRepository<Rol, Long> {
    @Query(value = "SELECT * FROM roles WHERE activo = true ORDER BY nombre ASC", nativeQuery = true)
    List<Rol> findAllByActivoTrueOrderByNombreAsc();

    @Query(value = "SELECT EXISTS(SELECT 1 FROM roles WHERE LOWER(nombre) = LOWER(:nombre))", nativeQuery = true)
    boolean existsByNombreIgnoreCase(@Param("nombre") String nombre);

    @Query(value = "SELECT EXISTS(SELECT 1 FROM roles WHERE LOWER(nombre) = LOWER(:nombre) AND id_rol <> :idRol)", nativeQuery = true)
    boolean existsByNombreIgnoreCaseAndIdRolNot(@Param("nombre") String nombre, @Param("idRol") Long idRol);
}
