package res.restaurante.restaurante.cocina;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import res.restaurante.restaurante.config.security.CurrentUser;
import static res.restaurante.restaurante.cocina.CocinaDto.*;

@RestController
@RequestMapping("/api/v1/cocina/sucursales/{idSucursal}")
public class CocinaController {
    private final CocinaService cocina;
    public CocinaController(CocinaService cocina){this.cocina=cocina;}

    @GetMapping
    public Estado estado(Authentication auth,@PathVariable Long idSucursal){
        return cocina.estado(CurrentUser.requerir(auth),idSucursal);
    }

    @PostMapping("/{accion}")
    public Resultado registrar(Authentication auth,@PathVariable Long idSucursal,@PathVariable String accion,
            @RequestHeader("Idempotency-Key") String clave,@RequestBody Operacion solicitud){
        return cocina.registrar(CurrentUser.requerir(auth),idSucursal,accion,solicitud,clave);
    }
}
