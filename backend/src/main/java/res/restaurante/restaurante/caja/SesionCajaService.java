package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.entidad.*;
import res.restaurante.restaurante.caja.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.caja.CajaDto.*;

@Service
@RequiredArgsConstructor
class SesionCajaService {
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final SesionCajaRepository sesiones;

    SesionCaja cajaAbierta(Long branch,Long id){SesionCaja s=sesiones.bloquearPorId(id,branch).orElseThrow(()->noEncontrado("Sesión inexistente"));if(!s.getEstado().equals("ABIERTA"))conflicto("La caja está cerrada");return s;}

    SesionCaja caja(Long branch,Long id){return sesiones.findByIdSesionCajaAndIdSucursal(id,branch).orElseThrow(()->noEncontrado("Sesión inexistente"));}

    void responsable(JwtUser actor,SesionCaja s){if(!s.getIdResponsable().equals(actor.userId()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"La caja está a cargo de otro cajero");}

    void autorizar(JwtUser actor,Long branch,String permission){if(branch==null||branch<=0)invalido("Sucursal inválida");sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));if(!permite(actor,branch,permission))prohibido();}

    void autorizarAlguno(JwtUser actor,Long branch,String... permissions){if(branch==null||branch<=0)invalido("Sucursal inválida");sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));var efectivos=acceso.permisos(actor.userId(),branch);for(String p:permissions)if(efectivos.contains(p))return;prohibido();}

    boolean permite(JwtUser actor,Long branch,String permission){return acceso.permisos(actor.userId(),branch).contains(permission);}

    void dinero(BigDecimal amount,boolean positive){CajaService.validarDinero(amount,positive);}

    String clave(String key){if(key==null||key.isBlank()||key.length()>res.restaurante.restaurante.config.api.IdempotenciaApi.MAX_LONGITUD)invalido("Idempotency-Key inválida");return key.trim();}

    String texto(String text,int max){if(text==null||text.isBlank()||text.trim().length()>max)invalido("Texto obligatorio inválido");return text.trim();}

    void prohibido(){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");}

    void invalido(String message){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}

    void conflicto(String message){throw new ResponseStatusException(HttpStatus.CONFLICT,message);}

    ResponseStatusException conflictoCaja(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}

    ResponseStatusException noEncontrado(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
}
