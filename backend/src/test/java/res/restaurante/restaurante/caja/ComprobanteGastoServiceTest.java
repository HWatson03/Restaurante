package res.restaurante.restaurante.caja;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ComprobanteGastoServiceTest {
    @Test
    void rechazaCantidadSuperiorATresAntesDeProcesarImagenes(){
        ResponseStatusException exception=assertThrows(ResponseStatusException.class,()->ComprobanteGastoService.validarCantidadArchivos(4));
        assertEquals(400,exception.getStatusCode().value());
    }

    @Test
    void convierteImagenAWebpEnElRuntimeActual() throws Exception {
        BufferedImage image=new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB);
        byte[] encoded=ProcesadorImagenComprobante.codificarWebp(image);
        assertTrue(encoded.length>12);
        assertEquals("RIFF",new String(encoded,0,4,java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals("WEBP",new String(encoded,8,4,java.nio.charset.StandardCharsets.US_ASCII));
    }
}
