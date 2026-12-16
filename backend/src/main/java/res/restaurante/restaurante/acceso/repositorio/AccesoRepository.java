package res.restaurante.restaurante.acceso.repositorio;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import res.restaurante.restaurante.acceso.entidad.Usuario;

/** Consultas nativas de acceso. Los servicios contienen reglas; este repositorio contiene SQL. */
public interface AccesoRepository extends Repository<Usuario, Long> {
    @Query(value="SELECT EXISTS (SELECT 1 FROM asignaciones_usuario_sucursal a JOIN roles r ON r.id_rol=a.id_rol WHERE a.id_usuario=:idUsuario AND a.activa AND r.nombre='Jefe del sistema')", nativeQuery=true)
    boolean esJefeSistema(@Param("idUsuario") Long idUsuario);
    @Query(value="SELECT EXISTS (SELECT 1 FROM roles WHERE id_rol=:idRol AND nombre='Jefe del sistema')", nativeQuery=true)
    boolean esRolJefe(@Param("idRol") Long idRol);
    @Query(value="""
      SELECT EXISTS (SELECT 1 FROM asignaciones_usuario_sucursal a
        JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa
        JOIN roles r ON r.id_rol=a.id_rol AND r.activo
        WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa)
      """, nativeQuery=true)
    boolean asignadoActivoEnSucursal(@Param("idUsuario") Long idUsuario, @Param("idSucursal") Long idSucursal);
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471113)", nativeQuery=true)
    Integer bloquearCambiosAdministradores();
    @Query(value="SELECT count(*) FROM usuarios", nativeQuery=true) long contarUsuarios();
    @Query(value="SELECT id_rol FROM roles WHERE nombre=:nombre AND activo", nativeQuery=true) Long buscarIdRolActivo(@Param("nombre") String nombre);
    @Query(value="""
            SELECT a.id_sucursal FROM asignaciones_usuario_sucursal a
            JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa
            JOIN roles r ON r.id_rol=a.id_rol AND r.activo
            WHERE a.id_usuario=:idUsuario AND a.activa AND a.es_sucursal_operativa
            """, nativeQuery=true) List<Long> buscarSucursalOperativa(@Param("idUsuario") Long idUsuario);
    @Query(value="""
      SELECT count(*)=1 FROM usuarios u JOIN sesiones_usuario s ON s.id_usuario=u.id_usuario
      WHERE u.id_usuario=:idUsuario AND u.activo AND s.id_sesion_usuario=:idSesion
        AND s.fecha_revocacion IS NULL AND s.fecha_expiracion>now()
        AND s.fecha_ultima_actividad>now()-interval '30 minutes' AND u.version_seguridad=:version
      """, nativeQuery=true) boolean sesionVigente(@Param("idUsuario") Long idUsuario,
          @Param("idSesion") UUID idSesion, @Param("version") long version);
    @Modifying @Query(value="""
      UPDATE sesiones_usuario s SET fecha_ultima_actividad=now(),fecha_actualizacion=now(),id_actualizado_por=u.id_usuario FROM usuarios u
      WHERE s.id_usuario=u.id_usuario AND u.activo AND s.id_sesion_usuario=:idSesion
        AND s.id_usuario=:idUsuario AND s.fecha_revocacion IS NULL AND s.fecha_expiracion>now()
        AND s.fecha_ultima_actividad>now()-interval '30 minutes' AND u.version_seguridad=:version
      """, nativeQuery=true) int marcarActividad(@Param("idSesion") UUID idSesion,
          @Param("idUsuario") Long idUsuario, @Param("version") long version);
    @Query(value="""
      SELECT a.id_sucursal FROM asignaciones_usuario_sucursal a JOIN sucursales s ON s.id_sucursal=a.id_sucursal
      JOIN usuarios u ON u.id_usuario=a.id_usuario WHERE a.id_usuario=:idUsuario AND a.activa
      AND a.es_sucursal_operativa AND s.activa AND u.activo ORDER BY a.id_sucursal
      """, nativeQuery=true) List<Long> sucursalesOperativas(@Param("idUsuario") Long idUsuario);
    @Query(value="""
      SELECT rp.permiso_codigo FROM asignaciones_usuario_sucursal a
      JOIN usuarios u ON u.id_usuario=a.id_usuario AND u.activo
      JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa
      JOIN rol_permisos rp ON rp.id_rol=a.id_rol
      WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa
        AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e
          WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
          AND e.permiso_codigo=rp.permiso_codigo AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL)
      UNION
      SELECT e.permiso_codigo FROM asignaciones_usuario_sucursal a
      JOIN usuarios u ON u.id_usuario=a.id_usuario AND u.activo
      JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa
      JOIN excepciones_permiso e ON e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
        AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL
      WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa
      """, nativeQuery=true) List<String> permisosEfectivos(@Param("idUsuario") Long idUsuario,
          @Param("idSucursal") Long idSucursal);
    @Query(value="SELECT codigo FROM permisos ORDER BY modulo,nombre", nativeQuery=true) List<String> catalogoPermisos();
    @Query(value="SELECT id_sucursal FROM asignaciones_usuario_sucursal WHERE id_usuario=:idUsuario AND activa ORDER BY id_sucursal", nativeQuery=true)
    List<Long> sucursalesActivasDeUsuario(@Param("idUsuario") Long idUsuario);
    @Query(value="SELECT a.id_sucursal,s.nombre,a.id_rol,r.nombre,a.es_sucursal_operativa,a.activa FROM asignaciones_usuario_sucursal a LEFT JOIN sucursales s ON s.id_sucursal=a.id_sucursal LEFT JOIN roles r ON r.id_rol=a.id_rol WHERE a.id_usuario=:idUsuario ORDER BY a.id_sucursal", nativeQuery=true)
    List<Object[]> asignacionesDeUsuario(@Param("idUsuario") Long idUsuario);
    @Query(value="SELECT a.id_sucursal,s.nombre,a.id_rol,r.nombre,a.es_sucursal_operativa,a.activa FROM asignaciones_usuario_sucursal a LEFT JOIN sucursales s ON s.id_sucursal=a.id_sucursal LEFT JOIN roles r ON r.id_rol=a.id_rol WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal", nativeQuery=true)
    List<Object[]> asignacionesDeUsuarioEnSucursal(@Param("idUsuario") Long idUsuario,@Param("idSucursal") Long idSucursal);
    @Query(value="""
      SELECT count(DISTINCT u.id_usuario) FROM usuarios u
      JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa
      JOIN roles r ON r.id_rol=a.id_rol AND r.activo
      WHERE u.activo AND (
        EXISTS (SELECT 1 FROM rol_permisos rp WHERE rp.id_rol=r.id_rol AND rp.permiso_codigo='roles.administrar'
          AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
            AND e.permiso_codigo='roles.administrar' AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL))
        OR EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
          AND e.permiso_codigo='roles.administrar' AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL))
      """, nativeQuery=true) long contarAdministradoresEfectivos();
    @Query(value="""
      SELECT count(DISTINCT u.id_usuario) FROM usuarios u
      JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa
      JOIN roles r ON r.id_rol=a.id_rol AND r.activo
      WHERE u.activo AND a.id_asignacion_usuario_sucursal<>:idAsignacion AND (
        EXISTS (SELECT 1 FROM rol_permisos rp WHERE rp.id_rol=r.id_rol AND rp.permiso_codigo='roles.administrar'
          AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
            AND e.permiso_codigo='roles.administrar' AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL))
        OR EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
          AND e.permiso_codigo='roles.administrar' AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL))
      """, nativeQuery=true) long contarAdministradoresExceptoAsignacion(@Param("idAsignacion") Long idAsignacion);
    @Query(value="""
      SELECT count(DISTINCT u.id_usuario) FROM usuarios u
      JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa
      JOIN roles r ON r.id_rol=a.id_rol AND r.activo
      WHERE u.activo AND a.id_rol<>:idRol AND (
        EXISTS (SELECT 1 FROM rol_permisos rp WHERE rp.id_rol=r.id_rol AND rp.permiso_codigo='roles.administrar'
          AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
            AND e.permiso_codigo='roles.administrar' AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL))
        OR EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
          AND e.permiso_codigo='roles.administrar' AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL))
      """, nativeQuery=true) long contarAdministradoresFueraDeRol(@Param("idRol") Long idRol);
    @Query(value="""
      SELECT count(DISTINCT u.id_usuario) FROM usuarios u
      JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa
      JOIN roles r ON r.id_rol=a.id_rol AND r.activo
      WHERE u.activo AND a.id_rol=:idRol AND (
        EXISTS (SELECT 1 FROM rol_permisos rp WHERE rp.id_rol=r.id_rol AND rp.permiso_codigo='roles.administrar'
          AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
            AND e.permiso_codigo='roles.administrar' AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL))
        OR EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
          AND e.permiso_codigo='roles.administrar' AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL))
      """, nativeQuery=true) long contarAdministradoresEnRol(@Param("idRol") Long idRol);
    @Query(value="""
      SELECT EXISTS(SELECT 1 FROM usuarios u
        JOIN asignaciones_usuario_sucursal a ON a.id_usuario=u.id_usuario AND a.activa
        JOIN roles r ON r.id_rol=a.id_rol AND r.activo
        WHERE u.id_usuario=:idUsuario AND (
          EXISTS (SELECT 1 FROM rol_permisos rp WHERE rp.id_rol=r.id_rol AND rp.permiso_codigo='roles.administrar'
            AND NOT EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
              AND e.permiso_codigo='roles.administrar' AND e.efecto='DENEGAR' AND e.fecha_revocacion IS NULL))
          OR EXISTS (SELECT 1 FROM excepciones_permiso e WHERE e.id_asignacion_usuario_sucursal=a.id_asignacion_usuario_sucursal
            AND e.permiso_codigo='roles.administrar' AND e.efecto='PERMITIR' AND e.fecha_revocacion IS NULL)))
      """, nativeQuery=true) boolean esAdministradorEfectivo(@Param("idUsuario") Long idUsuario);
    @Query(value="SELECT permiso_codigo FROM rol_permisos WHERE id_rol=:idRol ORDER BY permiso_codigo", nativeQuery=true)
    List<String> permisosDelRol(@Param("idRol") Long idRol);
    @Query(value="SELECT a.id_asignacion_usuario_sucursal,a.id_rol,r.nombre,r.activo FROM asignaciones_usuario_sucursal a LEFT JOIN roles r ON r.id_rol=a.id_rol JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa JOIN usuarios u ON u.id_usuario=a.id_usuario AND u.activo WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa", nativeQuery=true)
    List<Object[]> detalleAsignacion(@Param("idUsuario") Long idUsuario,@Param("idSucursal") Long idSucursal);
    @Query(value="SELECT permiso_codigo,efecto FROM excepciones_permiso WHERE id_asignacion_usuario_sucursal=:idAsignacion AND fecha_revocacion IS NULL ORDER BY permiso_codigo", nativeQuery=true)
    List<Object[]> excepcionesVigentes(@Param("idAsignacion") Long idAsignacion);
    @Query(value="SELECT modulo,nombre,codigo,descripcion FROM permisos ORDER BY modulo,nombre", nativeQuery=true)
    List<Object[]> catalogoPermisosCompleto();
    @Modifying @Query(value="""
      INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa,activa,id_creado_por)
      VALUES (:idUsuario,:idSucursal,:idRol,:operativa,true,:actor)
      """, nativeQuery=true) int crearAsignacion(@Param("idUsuario") Long idUsuario,
          @Param("idSucursal") Long idSucursal, @Param("idRol") Long idRol, @Param("operativa") boolean operativa,
          @Param("actor") Long actor);
    @Modifying @Query(value="UPDATE asignaciones_usuario_sucursal SET id_rol=:idRol,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario AND id_sucursal=:idSucursal AND activa", nativeQuery=true)
    int cambiarRolAsignacion(@Param("idUsuario") Long idUsuario,@Param("idSucursal") Long idSucursal,
          @Param("idRol") Long idRol,@Param("actor") Long actor);
    @Modifying @Query(value="UPDATE asignaciones_usuario_sucursal SET activa=false,es_sucursal_operativa=false,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario AND id_sucursal=:idSucursal AND activa", nativeQuery=true)
    int desactivarAsignacion(@Param("idUsuario") Long idUsuario,@Param("idSucursal") Long idSucursal,@Param("actor") Long actor);
    @Modifying @Query(value="INSERT INTO rol_permisos(id_rol,permiso_codigo) VALUES (:idRol,:codigo)", nativeQuery=true)
    int agregarPermisoRol(@Param("idRol") Long idRol, @Param("codigo") String codigo);
    @Modifying @Query(value="DELETE FROM rol_permisos WHERE id_rol=:idRol", nativeQuery=true)
    int borrarPermisosRol(@Param("idRol") Long idRol);
    @Query(value="SELECT id_asignacion_usuario_sucursal FROM asignaciones_usuario_sucursal WHERE id_usuario=:idUsuario AND id_sucursal=:idSucursal AND activa", nativeQuery=true)
    List<Long> buscarAsignacion(@Param("idUsuario") Long idUsuario, @Param("idSucursal") Long idSucursal);
    @Modifying @Query(value="UPDATE excepciones_permiso SET fecha_revocacion=now() WHERE id_asignacion_usuario_sucursal=:idAsignacion AND permiso_codigo=:permiso AND fecha_revocacion IS NULL", nativeQuery=true)
    int revocarExcepcion(@Param("idAsignacion") Long idAsignacion, @Param("permiso") String permiso);
    @Modifying @Query(value="UPDATE excepciones_permiso SET fecha_revocacion=now() WHERE id_asignacion_usuario_sucursal=:idAsignacion AND fecha_revocacion IS NULL", nativeQuery=true)
    int revocarExcepcionesAsignacion(@Param("idAsignacion") Long idAsignacion);
    @Modifying @Query(value="INSERT INTO excepciones_permiso(id_asignacion_usuario_sucursal,permiso_codigo,efecto,id_actor) VALUES (:idAsignacion,:permiso,:efecto,:actor)", nativeQuery=true)
    int crearExcepcion(@Param("idAsignacion") Long idAsignacion, @Param("permiso") String permiso,
                       @Param("efecto") String efecto, @Param("actor") Long actor);
    @Modifying @Query(value="UPDATE usuarios SET version_seguridad=version_seguridad+1,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario", nativeQuery=true)
    int incrementarVersion(@Param("idUsuario") Long idUsuario,@Param("actor") Long actor);
    @Modifying @Query(value="UPDATE sesiones_usuario SET fecha_revocacion=now(),fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario AND fecha_revocacion IS NULL", nativeQuery=true)
    int revocarSesionesUsuario(@Param("idUsuario") Long idUsuario,@Param("actor") Long actor);
    @Query(value="SELECT count(*) FROM asignaciones_usuario_sucursal a JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa", nativeQuery=true)
    long contarAsignacionSucursalActiva(@Param("idUsuario") Long idUsuario, @Param("idSucursal") Long idSucursal);
    @Query(value="SELECT EXISTS (SELECT 1 FROM asignaciones_usuario_sucursal a JOIN usuarios u ON u.id_usuario=a.id_usuario AND u.activo JOIN sucursales s ON s.id_sucursal=a.id_sucursal AND s.activa WHERE a.id_usuario=:idUsuario AND a.id_sucursal=:idSucursal AND a.activa)",nativeQuery=true)
    boolean usuarioAsignadoActivo(@Param("idUsuario") Long idUsuario,@Param("idSucursal") Long idSucursal);
    @Modifying @Query(value="UPDATE asignaciones_usuario_sucursal SET es_sucursal_operativa=false,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario AND activa AND es_sucursal_operativa", nativeQuery=true)
    int quitarSucursalOperativa(@Param("idUsuario") Long idUsuario,@Param("actor") Long actor);
    @Modifying @Query(value="UPDATE asignaciones_usuario_sucursal SET es_sucursal_operativa=true,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE id_usuario=:idUsuario AND id_sucursal=:idSucursal AND activa", nativeQuery=true)
    int establecerSucursalOperativa(@Param("idUsuario") Long idUsuario, @Param("idSucursal") Long idSucursal,@Param("actor") Long actor);
    @Modifying @Query(value="""
      UPDATE usuarios u SET version_seguridad=version_seguridad+1,fecha_actualizacion=now(),id_actualizado_por=:actor WHERE EXISTS
      (SELECT 1 FROM asignaciones_usuario_sucursal a WHERE a.id_usuario=u.id_usuario AND a.id_rol=:idRol AND a.activa)
      """, nativeQuery=true) int incrementarVersionUsuariosRol(@Param("idRol") Long idRol,@Param("actor") Long actor);
    @Modifying @Query(value="""
      UPDATE sesiones_usuario s SET fecha_revocacion=now(),fecha_actualizacion=now(),id_actualizado_por=:actor WHERE s.fecha_revocacion IS NULL AND EXISTS
      (SELECT 1 FROM asignaciones_usuario_sucursal a WHERE a.id_usuario=s.id_usuario AND a.id_rol=:idRol AND a.activa)
      """, nativeQuery=true) int revocarSesionesRol(@Param("idRol") Long idRol,@Param("actor") Long actor);
    @Modifying @Query(value="INSERT INTO eventos_seguridad(id_actor,id_usuario_objetivo,id_sucursal,accion,detalle) VALUES (:actor,:objetivo,:sucursal,:accion,cast(:detalle as jsonb))", nativeQuery=true)
    int registrarEvento(@Param("actor") Long actor, @Param("objetivo") Long objetivo,
                        @Param("sucursal") Long sucursal, @Param("accion") String accion,
                        @Param("detalle") String detalle);
    @Modifying @Query(value="UPDATE sesiones_usuario SET fecha_revocacion=now(),fecha_actualizacion=now(),id_actualizado_por=:idUsuario WHERE id_sesion_usuario=:idSesion AND id_usuario=:idUsuario AND fecha_revocacion IS NULL", nativeQuery=true)
    int revocarSesion(@Param("idSesion") UUID idSesion, @Param("idUsuario") Long idUsuario);
    @Modifying @Query(value="""
      UPDATE sesiones_usuario s SET fecha_revocacion=now(),fecha_actualizacion=now(),id_actualizado_por=u.id_usuario FROM usuarios u
      WHERE s.id_usuario=u.id_usuario AND u.activo AND u.version_seguridad=:version
       AND s.id_sesion_usuario=:idSesion AND s.token_refresh_hash=:hash
       AND s.fecha_revocacion IS NULL AND s.fecha_expiracion>now()
      """, nativeQuery=true) int consumirRefresh(@Param("version") long version,
          @Param("idSesion") UUID idSesion, @Param("hash") String hash);
    @Modifying @Query(value="""
      INSERT INTO sesiones_usuario(id_sesion_usuario,id_usuario,token_refresh_hash,fecha_creacion,fecha_ultima_actividad,fecha_expiracion)
      VALUES (:idSesion,:idUsuario,:hash,:creacion,:actividad,:expiracion)
      """, nativeQuery=true) int crearSesion(@Param("idSesion") UUID idSesion,
          @Param("idUsuario") Long idUsuario, @Param("hash") String hash,
          @Param("creacion") java.time.Instant creacion, @Param("actividad") java.time.Instant actividad,
          @Param("expiracion") java.time.Instant expiracion);
}
