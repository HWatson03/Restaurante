package res.restaurante.restaurante.acceso;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Persona;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.PersonaRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;

@Service
@RequiredArgsConstructor
class AdministradorInicialService {
    private final UsuarioRepository usuarios;
    private final PersonaRepository personas;
    private final SucursalRepository sucursales;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder passwordEncoder;
    private final SesionUsuarioService sesionUsuarioService;

    boolean permiteAdministradorInicial() {
        return datosAcceso.contarUsuarios() == 0;
    }

    AutenticacionService.TokenRespuesta crearAdministradorInicial(String nombreUsuario, PersonaDatos datosPersona,
                                                     String password, String nombreSucursal) {
        datosAcceso.bloquearCambiosAdministradores();
        if (datosAcceso.contarUsuarios() > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "La instalación ya tiene usuarios");
        Sucursal sucursal = sucursales.save(new Sucursal(nombreSucursal.trim()));
        CredencialesService.validarLongitudBCrypt(password);
        Persona persona = obtenerOCrearPersona(datosPersona);
        Usuario admin = usuarios.save(new Usuario(nombreUsuario.trim(), persona, passwordEncoder.encode(password), false));
        // El primer usuario de la instalación es el jefe del sistema (rol único e irrevocable).
        Long rolId = datosAcceso.buscarIdRolActivo(AutenticacionService.ROL_JEFE_SISTEMA);
        if (rolId == null) throw new IllegalStateException("No existe el rol " + AutenticacionService.ROL_JEFE_SISTEMA);
        datosAcceso.crearAsignacion(admin.getIdUsuario(), sucursal.getIdSucursal(), rolId, true, admin.getIdUsuario());
        datosAcceso.registrarEvento(admin.getIdUsuario(), admin.getIdUsuario(), sucursal.getIdSucursal(), "ADMIN_INICIAL_CREADO", "{}");
        return sesionUsuarioService.emitir(admin, sucursal.getIdSucursal(), null);
    }

    Persona obtenerOCrearPersona(PersonaDatos datos) {
        return personas.findByCiIgnoreCase(datos.ci().trim()).orElseGet(() -> personas.save(new Persona(
                datos.ci(), datos.nombres(), datos.paterno(), datos.materno(), datos.email(), datos.telefono(),
                datos.direccion(), datos.fecNacimiento(), datos.tipoSexo())));
    }
}
