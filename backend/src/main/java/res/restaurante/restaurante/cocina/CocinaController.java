package res.restaurante.restaurante.cocina;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.cocina.CocinaDto.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/cocina/sucursales/{idSucursal}")
public class CocinaController {
    private final CocinaService cocina;

    @GetMapping
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'cocina.consultar')")
    public Estado estado(@PathVariable Long idSucursal) {
        return cocina.estado(CurrentUser.actual(), idSucursal);
    }

    @GetMapping(value = "/eventos", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'cocina.consultar')")
    public SseEmitter eventos(@PathVariable Long idSucursal) {
        return cocina.suscribirEventos(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/{accion}")
    @PreAuthorize("@permisoAutorizacion.tieneAccionCocina(#idSucursal, #accion)")
    public Resultado registrar(
            @PathVariable Long idSucursal,
            @PathVariable String accion,
            @RequestHeader("Idempotency-Key") String clave,
            @RequestBody Operacion solicitud) {
        return cocina.registrar(CurrentUser.actual(), idSucursal, accion, solicitud, clave);
    }
}
