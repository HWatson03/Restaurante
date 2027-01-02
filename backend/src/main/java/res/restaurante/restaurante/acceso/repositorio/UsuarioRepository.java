package res.restaurante.restaurante.acceso.repositorio;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.acceso.entidad.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Query(value = "SELECT * FROM usuarios WHERE nombre_usuario = :nombreUsuario", nativeQuery = true)
    Optional<Usuario> findByNombreUsuario(@Param("nombreUsuario") String nombreUsuario);


    @Query(value = "SELECT EXISTS (SELECT 1 FROM usuarios WHERE nombre_usuario = :nombreUsuario)", nativeQuery = true)
    boolean existsByNombreUsuario(@Param("nombreUsuario") String nombreUsuario);

    @Query(value = "SELECT u.* FROM usuarios u WHERE u.activo=:activo ORDER BY u.id_usuario",
            countQuery = "SELECT count(*) FROM usuarios u WHERE u.activo=:activo", nativeQuery = true)
    Page<Usuario> listarPorEstado(@Param("activo") boolean activo, Pageable pageable);

    @Query(value = "SELECT DISTINCT u.* FROM usuarios u JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa WHERE a.id_sucursal=:idSucursal AND u.activo=:activo ORDER BY u.id_usuario",
            countQuery = "SELECT count(DISTINCT u.id_usuario) FROM usuarios u JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa WHERE a.id_sucursal=:idSucursal AND u.activo=:activo",
            nativeQuery = true)
    Page<Usuario> listarPorSucursalYEstado(@Param("idSucursal") Long idSucursal, @Param("activo") boolean activo, Pageable pageable);
}
