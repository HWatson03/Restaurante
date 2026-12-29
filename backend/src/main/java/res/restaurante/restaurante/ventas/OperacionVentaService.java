package res.restaurante.restaurante.ventas;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class OperacionVentaService {
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final SesionCajaRepository sesiones;

    SesionCaja sesionAbierta(JwtUser actor,Long branch,Long expected){
        SesionCaja session;
        if(expected==null){SesionCaja found=sesiones.findFirstByIdSucursalAndEstado(branch,"ABIERTA").orElseThrow(()->conflictoCaja("No hay caja abierta en la sucursal"));
            sesiones.bloquearOperacion(found.getIdSesionCaja());session=sesiones.bloquearPorId(found.getIdSesionCaja(),branch).orElseThrow(()->noEncontrado("La caja vinculada al pedido no existe"));}
        else{sesiones.bloquearOperacion(expected);session=sesiones.bloquearPorId(expected,branch).orElseThrow(()->noEncontrado("La caja vinculada al pedido no existe"));}
        if(!session.getEstado().equals("ABIERTA"))conflicto("La caja vinculada al pedido está cerrada");
        if(!session.getIdResponsable().equals(actor.userId())&&!acceso.permisos(actor.userId(),branch).contains("caja.cerrar_ajena"))prohibido();
        return session;
    }

    void autorizar(JwtUser actor,Long branch,String permission){
        if(branch==null||branch<=0)invalido("Sucursal inválida");sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));
        if(!acceso.permisos(actor.userId(),branch).contains(permission))prohibido();
    }

    String clave(String value){if(value==null||value.isBlank()||value.trim().length()>res.restaurante.restaurante.config.api.IdempotenciaApi.MAX_LONGITUD)invalido("Idempotency-Key inválida");return value.trim();}

    String textoOpcional(String value,int max){if(value==null||value.isBlank())return null;if(value.trim().length()>max)invalido("Referencia demasiado larga");return value.trim();}

    String huella(String value){try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));return java.util.HexFormat.of().formatHex(hash);}catch(Exception e){throw new IllegalStateException(e);}}

    void prohibido(){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");}

    void invalido(String message){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}

    void conflicto(String message){throw new ResponseStatusException(HttpStatus.CONFLICT,message);}

    ResponseStatusException conflictoCaja(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}

    ResponseStatusException conflictoReserva(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}

    ResponseStatusException noEncontrado(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
}
