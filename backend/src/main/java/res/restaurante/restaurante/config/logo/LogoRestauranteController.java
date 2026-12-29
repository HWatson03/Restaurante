package res.restaurante.restaurante.config.logo;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/restaurante/logo")
public class LogoRestauranteController {
    private final LogoRestauranteService servicio;
    public LogoRestauranteController(LogoRestauranteService servicio) { this.servicio = servicio; }

    @GetMapping
    public ResponseEntity<byte[]> obtener() {
        var logo = servicio.obtener();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(logo.tipoContenido()))
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff").body(logo.bytes());
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permisoAutorizacion.tiene('restaurante.logo.administrar')")
    public ResponseEntity<Void> guardar(@RequestPart("archivo") MultipartFile archivo,
            @RequestHeader("Idempotency-Key") String clave) {
        servicio.guardar(new ArchivoEntrada(archivo.getSize(), archivo), clave);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    @PreAuthorize("@permisoAutorizacion.tiene('restaurante.logo.administrar')")
    public ResponseEntity<Void> eliminar(@RequestHeader("Idempotency-Key") String clave) {
        servicio.eliminar(clave);
        return ResponseEntity.noContent().build();
    }
}
