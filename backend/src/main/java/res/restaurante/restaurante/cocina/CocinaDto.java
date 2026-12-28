package res.restaurante.restaurante.cocina;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public final class CocinaDto {
    private CocinaDto(){}
    public record Pieza(Long idProducto,String tamano,BigDecimal cantidad,Long idPedidoLinea){
        public Pieza(Long producto,String tamano,BigDecimal cantidad){this(producto,tamano,cantidad,null);}
    }
    public record Operacion(Long idTanda,Long idPieza,Long idDespacho,Long idVarianteProducto,
            Long idProducto,String nombre,BigDecimal cantidad,BigDecimal esperado,String motivo,
            Integer minutos,String canal,Boolean paraLlevar,List<Pieza> piezas){}
    public record Estado(List<Long> articulos,List<Map<String,Object>> existencias,List<Map<String,Object>> pendientes,
            List<Map<String,Object>> composicion,List<Map<String,Object>> plantillas,
            List<Map<String,Object>> movimientos,List<Map<String,Object>> consumos){}
    public record Resultado(Long idOperacion,Long idDespacho){}
}
