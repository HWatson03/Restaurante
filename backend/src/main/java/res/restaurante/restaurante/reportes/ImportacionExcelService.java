package res.restaurante.restaurante.reportes;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static res.restaurante.restaurante.reportes.ValidadorImportacion.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import res.restaurante.restaurante.catalogo.CatalogoDto;
import res.restaurante.restaurante.catalogo.CatalogoService;
import res.restaurante.restaurante.catalogo.RecetaService;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;

@Service
public class ImportacionExcelService {
    private final CatalogoService catalogo; private final RecetaService recetas; private final InventarioService inventario;
    public ImportacionExcelService(CatalogoService catalogo,RecetaService recetas,InventarioService inventario){this.catalogo=catalogo;this.recetas=recetas;this.inventario=inventario;}

    @Transactional
    public Resultado importar(JwtUser actor,Long sucursal,ArchivoEntrada archivo){
        if(archivo==null||archivo.tamano() <= 0||archivo.tamano()>10_000_000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Adjunta un Excel de hasta 10 MB");
        List<String> errores=new ArrayList<>();
        try (InputStream entrada = archivo.abrir()) {
            var hojas = LectorExcel.leer(entrada, errores);
            ValidadorImportacion.validar(hojas, catalogo, sucursal, errores);
            var productos = hojas.productos();
            var variantes = hojas.variantes();
            var recetasFila = hojas.recetas();
            var stocks = hojas.stocks();
            if(!errores.isEmpty())return new Resultado(false,0,0,0,errores);
            Map<String,Long> productIds=new HashMap<>();for(var row:productos.values()){String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1);Long category=longNull(val(row,3)),unit=longNull(val(row,4));var p=catalogo.importarProducto(actor,sucursal,new CatalogoDto.ProductoSolicitud(sucursal,category,unit,name,val(row,2),type,false,false));productIds.put(tipoNombre(type,name),p.idProducto());}
            Map<String,Long> variantIds=new HashMap<>();for(var row:variantes.values()){String type=val(row,0).toUpperCase(Locale.ROOT),product=val(row,1),variant=val(row,2);Long id=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));var v=catalogo.importarVariante(actor,sucursal,id,variant);variantIds.put(tipoNombre(type,product)+"|"+norm(variant),v.idVarianteProducto());String channel=val(row,3).toUpperCase(Locale.ROOT);if(!val(row,4).isBlank())catalogo.importarPrecio(actor,sucursal,id,v.idVarianteProducto(),channel,new BigDecimal(val(row,4)));}
            Map<String,List<List<String>>> gruposReceta=new LinkedHashMap<>();for(var row:recetasFila.values()){String key=tipoNombre(val(row,0),val(row,1))+"|"+norm(val(row,2));gruposReceta.computeIfAbsent(key,k->new ArrayList<>()).add(row);}
            for(var group:gruposReceta.values()){List<String> first=group.get(0);String type=val(first,0).toUpperCase(Locale.ROOT),product=val(first,1),variant=val(first,2);Long productId=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));Long variantId=variant.isBlank()?null:variantIds.getOrDefault(tipoNombre(type,product)+"|"+norm(variant),catalogo.buscarVarianteImportacion(productId,variant));List<CatalogoDto.ComponenteSolicitud> components=new ArrayList<>();for(List<String> row:group){Long ingredientId=catalogo.buscarProductoImportacion(sucursal,"INSUMO",val(row,3));if(ingredientId==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Insumo no encontrado: "+val(row,3));components.add(new CatalogoDto.ComponenteSolicitud(ingredientId,new BigDecimal(val(row,4))));}recetas.crearVersion(actor,sucursal,productId,new CatalogoDto.RecetaSolicitud(variantId,val(first,5),components));}
            for(var row:stocks.values()){String type=val(row,0).toUpperCase(Locale.ROOT),product=val(row,1);Long productId=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));LocalDate expiry=val(row,3).isBlank()?null:LocalDate.parse(val(row,3));inventario.registrarEntrada(actor,sucursal,productId,new InventarioDto.LoteSolicitud(new BigDecimal(val(row,2)),expiry,val(row,4),val(row,5),UUID.randomUUID().toString()),true);}
            return new Resultado(true,productos.size(),variantes.size(),stocks.size(),List.of());
        }catch(ResponseStatusException e){throw e;}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"No se pudo procesar el Excel; no se aplicaron cambios",e);}
    }
    private static Long longNull(String s){return s.isBlank()?null:Long.valueOf(s);}
    public record Resultado(boolean aplicado,int productos,int variantes,int stocks,List<String> errores){}
}
