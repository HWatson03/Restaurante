package res.restaurante.restaurante.caja;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ComprobanteGastoServiceTest {
    @Test
    void rechazaCantidadSuperiorATresAntesDeProcesarImagenes(){
        ResponseStatusException exception=assertThrows(ResponseStatusException.class,()->ComprobanteGastoService.validarCantidadArchivos(4));
        assertEquals(400,exception.getStatusCode().value());
    }
}
