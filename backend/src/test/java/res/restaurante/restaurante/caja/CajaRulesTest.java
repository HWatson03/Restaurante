package res.restaurante.restaurante.caja;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CajaRulesTest {
    @Test void diferenciaCierrePuedeSerPositivaOCero(){
        assertEquals(0,new BigDecimal("-2.00").compareTo(CajaService.calcularDiferencia(new BigDecimal("10.00"),new BigDecimal("8.00"))));
        assertEquals(0,BigDecimal.ZERO.compareTo(CajaService.calcularDiferencia(new BigDecimal("10.00"),new BigDecimal("10.00"))));
        assertEquals(0,new BigDecimal("2.00").compareTo(CajaService.calcularDiferencia(new BigDecimal("10.00"),new BigDecimal("12.00"))));
    }
    @Test void montoDebeUsarHastaDosDecimales(){
        assertThrows(ResponseStatusException.class,()->CajaService.validarDinero(new BigDecimal("1.001"),true));
        assertThrows(ResponseStatusException.class,()->CajaService.validarDinero(new BigDecimal("0.00"),true));
    }
}
