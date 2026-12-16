package res.restaurante.restaurante.acceso;

import java.util.Set;
import java.util.List;
import java.util.Collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Persona;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.PersonaRepository;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
public class AdministracionAccesoService {
    /** Reglas del jefe del sistema: el rol y su asignación son irrevocables (también lo impone la migración V13). */
    private void exigirRolNoJefe(Long idRol) {
        if (datosAcceso.esRolJefe(idRol))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El rol jefe del sistema es irrevocable y no se asigna ni se modifica");
    }
    private void exigirNoJefe(Long idUsuario) {
        if (datosAcceso.esJefeSistema(idUsuario))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta del jefe del sistema no se puede modificar");
    }
    private static void exigirSinPermisoSuplantar(Set<String> codigos) {
        if (codigos.contains("usuarios.suplantar"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El permiso usuarios.suplantar es exclusivo del jefe del sistema");
    }

    private static final Set<String> PERMISOS_ADMINISTRACION_GLOBAL = Set.of(
            "usuarios.consultar", "usuarios.administrar", "roles.administrar",
            "permisos.asignar", "sucursales.administrar");
    private final UsuarioRepository usuarios;
    private final PersonaRepository personas;
    private final SucursalRepository sucursales;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder encoder;
    private final AccesoService acceso;

    public AdministracionAccesoService(UsuarioRepository usuarios, PersonaRepository personas,
                                       SucursalRepository sucursales,
                                       RolRepository roles, AccesoRepository datosAcceso, PasswordEncoder encoder,
                                       AccesoService acceso) {
        this.usuarios = usuarios;
        this.personas = personas;
        this.sucursales = sucursales;
        this.roles = roles;
        this.datosAcceso = datosAcceso;
        this.encoder = encoder;
        this.acceso = acceso;
    }

    @Transactional
    public Usuario crearUsuario(JwtUser actor, String nombreUsuario, Long idPersona, PersonaDatos datosPersona,
                                String passwordTemporal,
                                Long idSucursal, Long idRol) {
        exigirEnSucursal(actor, idSucursal, "usuarios.administrar");
        if (usuarios.existsByNombreUsuario(nombreUsuario.trim()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nombre de usuario ya existe");
        Sucursal sucursal = sucursales.findById(idSucursal).filter(Sucursal::isActiva)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal inexistente o inactiva"));
        validarLongitudBCrypt(passwordTemporal);
        Rol rol = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        exigirRolNoJefe(rol.getIdRol());
        exigirGlobalParaAsignarAdministrador(actor, rol.getIdRol());
        if ((idPersona == null) == (datosPersona == null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Indique idPersona para vincular una persona existente o persona para crearla");
        Persona persona = idPersona != null
                ? personas.findById(idPersona).orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Persona inexistente"))
                : personas.findByCiIgnoreCase(datosPersona.ci().trim()).orElseGet(() -> personas.save(new Persona(
                        datosPersona.ci(), datosPersona.nombres(), datosPersona.paterno(), datosPersona.materno(),
                        datosPersona.email(), datosPersona.telefono(), datosPersona.direccion(),
                        datosPersona.fecNacimiento(), datosPersona.tipoSexo())));
        Usuario usuario = usuarios.save(new Usuario(nombreUsuario.trim(), persona, encoder.encode(passwordTemporal), true));
        datosAcceso.crearAsignacion(usuario.getIdUsuario(), sucursal.getIdSucursal(), rol.getIdRol(), true, actor.userId());
        evento(actor.userId(), usuario.getIdUsuario(), idSucursal, "USUARIO_CREADO", "{\"rolId\":" + idRol + "}");
        return usuario;
    }

    @Transactional
    public Rol crearRol(JwtUser actor, String nombre, String descripcion, Set<String> codigos) {
        exigir(actor, "roles.administrar");
        exigirSinPermisoSuplantar(codigos);
        Set<String> catalogo = acceso.catalogoPermisos();
        if (!catalogo.containsAll(codigos))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol contiene permisos desconocidos");
        Rol rol = roles.saveAndFlush(new Rol(nombre.trim(), descripcion));
        codigos.forEach(codigo -> datosAcceso.agregarPermisoRol(rol.getIdRol(), codigo));
        evento(actor.userId(), null, null, "ROL_CREADO", "{\"rolId\":" + rol.getIdRol() + "}");
        return rol;
    }

    @Transactional
    public void reemplazarPermisosRol(JwtUser actor, Long idRol, Set<String> codigos) {
        exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        exigirSinPermisoSuplantar(codigos);
        Rol rol = roles.findById(idRol).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!acceso.catalogoPermisos().containsAll(codigos))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso desconocido");
        datosAcceso.bloquearCambiosAdministradores();
        List<String> anteriores = datosAcceso.permisosDelRol(idRol);
        if (anteriores.contains("roles.administrar") && !codigos.contains("roles.administrar")
                && datosAcceso.contarAdministradoresEnRol(idRol) > 0 && datosAcceso.contarAdministradoresFueraDeRol(idRol) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.borrarPermisosRol(idRol);
        codigos.forEach(codigo -> datosAcceso.agregarPermisoRol(idRol, codigo));
        revocarSesionesRol(idRol, actor.userId());
        evento(actor.userId(), null, null, "PERMISOS_ROL_CAMBIADOS", "{\"rolId\":" + rol.getIdRol()
                + ",\"anteriores\":" + jsonArray(anteriores) + ",\"nuevos\":" + jsonArray(codigos) + "}");
    }

    @Transactional
    public void cambiarExcepcion(JwtUser actor, Long idUsuario, Long idSucursal, String permiso, String efecto) {
        exigirEnSucursal(actor, idSucursal, "permisos.asignar");
        if (!Set.of("PERMITIR", "DENEGAR", "HEREDAR").contains(efecto))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Efecto inválido");
        if (!acceso.catalogoPermisos().contains(permiso))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso desconocido");
        if ("roles.administrar".equals(permiso) && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede cambiar el permiso de administración global");
        Long assignment = datosAcceso.buscarAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        if ("roles.administrar".equals(permiso) && "DENEGAR".equals(efecto))
            datosAcceso.bloquearCambiosAdministradores();
        if ("roles.administrar".equals(permiso) && "DENEGAR".equals(efecto)
                && datosAcceso.esAdministradorEfectivo(idUsuario) && datosAcceso.contarAdministradoresExceptoAsignacion(assignment) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.revocarExcepcion(assignment, permiso);
        if (!"HEREDAR".equals(efecto)) datosAcceso.crearExcepcion(assignment, permiso, efecto, actor.userId());
        datosAcceso.incrementarVersion(idUsuario, actor.userId());
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, idSucursal, "EXCEPCION_PERMISO_CAMBIADA", "{\"permiso\":\"" + permiso + "\",\"efecto\":\"" + efecto + "\"}");
    }

    @Transactional
    public void asignarSucursalOperativa(JwtUser actor, Long idUsuario, Long idSucursal) {
        exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.contarAsignacionSucursalActiva(idUsuario, idSucursal) != 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no tiene esa sucursal asignada");
        Long sucursalAnterior = datosAcceso.buscarSucursalOperativa(idUsuario).stream().findFirst().orElse(null);
        datosAcceso.quitarSucursalOperativa(idUsuario, actor.userId());
        datosAcceso.establecerSucursalOperativa(idUsuario, idSucursal, actor.userId());
        datosAcceso.incrementarVersion(idUsuario, actor.userId());
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_OPERATIVA_CAMBIADA",
                "{\"anterior\":" + sucursalAnterior + ",\"nueva\":" + idSucursal + "}");
    }

    @Transactional(readOnly = true)
    public Page<Usuario> listarUsuarios(JwtUser actor, int pagina, int tamano, boolean activo) {
        exigir(actor, "usuarios.consultar");
        validarPaginacion(pagina, tamano);
        if (administradorGlobal(actor)) return usuarios.listarPorEstado(activo, PageRequest.of(pagina, tamano));
        return usuarios.listarPorSucursalYEstado(actor.branchId(), activo, PageRequest.of(pagina, tamano));
    }

    @Transactional(readOnly = true)
    public List<Rol> listarRoles(JwtUser actor) {
        exigir(actor, "roles.administrar");
        return roles.findAllByActivoTrueOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public List<Sucursal> listarSucursales(JwtUser actor) {
        exigir(actor, "sucursales.administrar");
        if (!administradorGlobal(actor)) return sucursales.findByIdSucursalAndActivaTrue(actor.branchId())
                .map(List::of).orElseGet(List::of);
        return sucursales.findAllByActivaTrueOrderByNombreAsc();
    }

    @Transactional(readOnly = true)
    public List<AccesoController.AsignacionSucursalVista> asignacionesDeUsuario(JwtUser actor, Long idUsuario) {
        exigir(actor, "sucursales.administrar");
        usuarios.findById(idUsuario).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<Object[]> asignaciones = administradorGlobal(actor) ? datosAcceso.asignacionesDeUsuario(idUsuario)
                : datosAcceso.asignacionesDeUsuarioEnSucursal(idUsuario, actor.branchId());
        return asignaciones.stream().map(fila ->
                new AccesoController.AsignacionSucursalVista(((Number) fila[0]).longValue(), (String) fila[1],
                        ((Number) fila[2]).longValue(), (String) fila[3], (Boolean) fila[4], (Boolean) fila[5])).toList();
    }

    @Transactional(readOnly = true)
    public List<String> permisosRol(Long idRol) {
        return datosAcceso.permisosDelRol(idRol);
    }

    @Transactional(readOnly = true)
    public List<AccesoController.PermisoVista> catalogoPermisos(JwtUser actor) {
        exigir(actor, "roles.administrar");
        return datosAcceso.catalogoPermisosCompleto().stream().map(fila -> new AccesoController.PermisoVista(
                (String) fila[0], (String) fila[1], (String) fila[2], (String) fila[3])).toList();
    }

    @Transactional(readOnly = true)
    public AccesoController.DetallePermisosUsuario detallePermisosUsuario(JwtUser actor, Long idUsuario, Long idSucursal) {
        exigirEnSucursal(actor, idSucursal, "usuarios.consultar");
        Object[] asignacion = datosAcceso.detalleAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        Long idAsignacion = ((Number) asignacion[0]).longValue();
        Long idRol = ((Number) asignacion[1]).longValue();
        String nombreRol = (String) asignacion[2];
        boolean rolActivo = Boolean.TRUE.equals(asignacion[3]);
        Set<String> delRol = rolActivo ? Set.copyOf(datosAcceso.permisosDelRol(idRol)) : Set.of();
        java.util.Map<String, String> excepciones = datosAcceso.excepcionesVigentes(idAsignacion).stream()
                .collect(java.util.stream.Collectors.toMap(fila -> (String) fila[0], fila -> (String) fila[1]));
        Set<String> efectivos = acceso.permisos(idUsuario, idSucursal);
        List<AccesoController.PermisoEfectivoVista> detalles = datosAcceso.catalogoPermisosCompleto().stream().map(fila -> {
            String codigo = (String) fila[2];
            String efecto = excepciones.get(codigo);
            boolean permisoRol = delRol.contains(codigo);
            boolean efectivo = efectivos.contains(codigo);
            String origen = "PERMITIR".equals(efecto) || "DENEGAR".equals(efecto) ? "EXCEPCION"
                    : permisoRol ? "ROL" : "NINGUNO";
            return new AccesoController.PermisoEfectivoVista((String) fila[0], (String) fila[1], codigo,
                    (String) fila[3], permisoRol, efecto, efectivo, origen);
        }).toList();
        return new AccesoController.DetallePermisosUsuario(idUsuario, idSucursal, idRol, nombreRol, detalles);
    }

    @Transactional
    public void editarRol(JwtUser actor, Long idRol, String nombre, String descripcion) {
        exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        Rol rol = roles.findById(idRol).filter(Rol::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String nombreAnterior = rol.getNombre();
        String descripcionAnterior = rol.getDescripcion();
        rol.actualizar(nombre.trim(), descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        roles.save(rol);
        evento(actor.userId(), null, null, "ROL_EDITADO", "{\"rolId\":" + idRol
                + ",\"nombreAnterior\":" + jsonString(nombreAnterior) + ",\"nombreNuevo\":" + jsonString(rol.getNombre())
                + ",\"descripcionAnterior\":" + jsonNullable(descripcionAnterior) + ",\"descripcionNueva\":"
                + jsonNullable(rol.getDescripcion()) + "}");
    }

    @Transactional
    public void desactivarRol(JwtUser actor, Long idRol) {
        exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        datosAcceso.bloquearCambiosAdministradores();
        Rol rol = roles.findById(idRol).filter(Rol::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (rol.isProtegido()) throw new ResponseStatusException(HttpStatus.CONFLICT, "El rol está protegido");
        if (datosAcceso.contarAdministradoresEnRol(idRol) > 0 && datosAcceso.contarAdministradoresFueraDeRol(idRol) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede desactivar el rol del último administrador activo");
        rol.setActivo(false);
        roles.save(rol);
        revocarSesionesRol(idRol, actor.userId());
        evento(actor.userId(), null, null, "ROL_DESACTIVADO", "{\"rolId\":" + idRol + "}");
    }

    @Transactional
    public void cambiarEstadoUsuario(JwtUser actor, Long idUsuario, boolean activo) {
        if (!activo) exigirNoJefe(idUsuario);
        Usuario usuario = usuarios.findById(idUsuario).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede activar o desactivar administradores");
        exigirEnTodasLasSucursales(actor, idUsuario, "usuarios.administrar");
        if (!activo) datosAcceso.bloquearCambiosAdministradores();
        if (usuario.isActivo() == activo) return;
        if (!activo && datosAcceso.esAdministradorEfectivo(idUsuario) && datosAcceso.contarAdministradoresEfectivos() <= 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede desactivar el último administrador activo");
        usuario.setActivo(activo);
        usuarios.save(usuario);
        if (!activo) datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, null, activo ? "USUARIO_ACTIVADO" : "USUARIO_DESACTIVADO",
                "{\"activoAnterior\":" + !activo + ",\"activoNuevo\":" + activo + "}");
    }

    @Transactional
    public void restablecerPassword(JwtUser actor, Long idUsuario, String temporal) {
        Usuario usuario = usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede restablecer la contraseña de otro administrador");
        exigirEnTodasLasSucursales(actor, idUsuario, "usuarios.administrar");
        validarLongitudBCrypt(temporal);
        usuario.restablecerPassword(encoder.encode(temporal));
        usuarios.save(usuario);
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, null, "PASSWORD_RESTABLECIDO", "{}");
    }

    @Transactional
    public void agregarSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        exigirRolNoJefe(idRol);
        exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        usuarios.findById(idUsuario).filter(Usuario::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Sucursal sucursal = sucursales.findById(idSucursal).filter(Sucursal::isActiva)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal inexistente o inactiva"));
        Rol rol = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        exigirGlobalParaAsignarAdministrador(actor, rol.getIdRol());
        if (datosAcceso.contarAsignacionSucursalActiva(idUsuario, idSucursal) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya tiene asignada esa sucursal");
        datosAcceso.crearAsignacion(idUsuario, sucursal.getIdSucursal(), rol.getIdRol(), false, actor.userId());
        invalidarAccesoUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_ASIGNADA", "{\"rolId\":" + idRol + "}");
    }

    @Transactional
    public void cambiarRolSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        exigirNoJefe(idUsuario);
        exigirRolNoJefe(idRol);
        exigirEnSucursal(actor, idSucursal, "usuarios.administrar");
        exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        datosAcceso.bloquearCambiosAdministradores();
        Rol nuevo = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        exigirGlobalParaAsignarAdministrador(actor, nuevo.getIdRol());
        Object[] asignacionDetalle = datosAcceso.detalleAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        Long asignacion = ((Number) asignacionDetalle[0]).longValue();
        Long rolAnterior = ((Number) asignacionDetalle[1]).longValue();
        Set<String> permisosAnteriores = Set.copyOf(datosAcceso.permisosEfectivos(idUsuario, idSucursal));
        boolean conservaAdminEnEstaSucursal = datosAcceso.permisosDelRol(idRol).contains("roles.administrar");
        if (permisosAnteriores.contains("roles.administrar") && !conservaAdminEnEstaSucursal
                && datosAcceso.contarAdministradoresExceptoAsignacion(asignacion) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.cambiarRolAsignacion(idUsuario, idSucursal, nuevo.getIdRol(), actor.userId());
        invalidarAccesoUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, idSucursal, "ROL_SUCURSAL_CAMBIADO", "{\"rolAnterior\":" + rolAnterior
                + ",\"rolNuevo\":" + nuevo.getIdRol() + "}");
    }

    @Transactional
    public void quitarSucursal(JwtUser actor, Long idUsuario, Long idSucursal) {
        exigirNoJefe(idUsuario);
        exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        datosAcceso.bloquearCambiosAdministradores();
        Long asignacion = datosAcceso.buscarAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        if (datosAcceso.permisosEfectivos(idUsuario, idSucursal).contains("roles.administrar")
                && datosAcceso.contarAdministradoresExceptoAsignacion(asignacion) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar la única asignación del último administrador activo");
        datosAcceso.revocarExcepcionesAsignacion(asignacion);
        datosAcceso.desactivarAsignacion(idUsuario, idSucursal, actor.userId());
        invalidarAccesoUsuario(idUsuario, actor.userId());
        evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_QUITADA", "{\"asignacionId\":" + asignacion + "}");
    }

    @Transactional
    public Sucursal crearSucursal(JwtUser actor, String nombre) {
        exigir(actor, "roles.administrar");
        String limpio = nombre.trim();
        if (sucursales.existsByNombreIgnoreCase(limpio))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una sucursal con ese nombre");
        Sucursal nueva = sucursales.save(new Sucursal(limpio));
        evento(actor.userId(), null, nueva.getIdSucursal(), "SUCURSAL_CREADA", "{}");
        return nueva;
    }

    private void invalidarAccesoUsuario(Long idUsuario, Long actor) {
        datosAcceso.incrementarVersion(idUsuario, actor);
        datosAcceso.revocarSesionesUsuario(idUsuario, actor);
    }

    private static void validarPaginacion(int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paginación inválida (tamaño entre 1 y 100)");
    }

    private void revocarSesionesRol(Long idRol, Long actor) {
        datosAcceso.incrementarVersionUsuariosRol(idRol, actor);
        datosAcceso.revocarSesionesRol(idRol, actor);
    }

    private void exigir(JwtUser actor, String permiso) {
        if (PERMISOS_ADMINISTRACION_GLOBAL.contains(permiso) && administradorGlobal(actor)) return;
        if (!acceso.permisos(actor.userId(), actor.branchId()).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente");
    }

    private void exigirEnSucursal(JwtUser actor, Long idSucursal, String permiso) {
        if (administradorGlobal(actor)) return;
        if (idSucursal == null || !acceso.permisos(actor.userId(), idSucursal).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente en la sucursal indicada");
    }

    private void exigirEnTodasLasSucursales(JwtUser actor, Long idUsuario, String permiso) {
        if (administradorGlobal(actor)) return;
        exigir(actor, permiso);
        List<Long> asignadas = datosAcceso.sucursalesActivasDeUsuario(idUsuario);
        if (asignadas.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario sin sucursales activas asignadas");
        if (asignadas.stream().anyMatch(idSucursal -> !acceso.permisos(actor.userId(), idSucursal).contains(permiso)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere permiso en todas las sucursales asignadas al usuario");
    }

    private boolean administradorGlobal(JwtUser actor) {
        return acceso.permisos(actor.userId(), actor.branchId()).contains("roles.administrar");
    }

    private void exigirGlobalParaAsignarAdministrador(JwtUser actor, Long idRol) {
        if (datosAcceso.permisosDelRol(idRol).contains("roles.administrar") && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede asignar el rol de administración global");
    }

    private void exigirGlobalSiUsuarioAdministrador(JwtUser actor, Long idUsuario) {
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede modificar la asignación de otro administrador global");
    }

    private void evento(Long actor, Long objetivo, Long sucursal, String accion, String detalle) {
        datosAcceso.registrarEvento(actor, objetivo, sucursal, accion, detalle);
    }

    private static String jsonArray(Collection<String> values) {
        return values.stream().sorted().map(AdministracionAccesoService::jsonString)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static String jsonNullable(String value) {
        return value == null ? "null" : jsonString(value);
    }

    private static void validarLongitudBCrypt(String password) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña no puede superar 72 bytes UTF-8");
    }

    private static String jsonString(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (ch < 0x20) json.append(String.format("\\u%04x", (int) ch));
                    else json.append(ch);
                }
            }
        }
        return json.append('"').toString();
    }
}
