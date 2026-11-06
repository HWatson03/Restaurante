package res.restaurante.restaurante.reportes;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.text.Normalizer;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;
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
    public Resultado importar(JwtUser actor,Long sucursal,MultipartFile archivo){
        if(archivo==null||archivo.isEmpty()||archivo.getSize()>10_000_000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Adjunta un Excel de hasta 10 MB");
        List<String> errores=new ArrayList<>();
        try(Workbook wb=WorkbookFactory.create(archivo.getInputStream())){
            Map<String,List<String>> productos=new LinkedHashMap<>();Map<String,List<String>> variantes=new LinkedHashMap<>();
            Map<String,List<String>> recetasFila=new LinkedHashMap<>();Map<String,List<String>> stocks=new LinkedHashMap<>();
            leer(wb,"Menu",List.of("tipo","nombre","descripcion","idCategoriaMenu","idUnidadBase"),productos,errores);
            leer(wb,"Variantes",List.of("tipoProducto","producto","variante","canal","precio"),variantes,errores);
            leer(wb,"Recetas",List.of("tipoProducto","producto","variante","insumo","cantidad","instrucciones"),recetasFila,errores);
            leer(wb,"StockInicial",List.of("tipoProducto","producto","cantidad","fechaVencimiento","codigoLote","referencia"),stocks,errores);
            Set<String> productosEnExcel=new HashSet<>();for(var row:productos.values()){
                String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1);String key=tipoNombre(type,name);
                if(!Set.of("PLATO","INSUMO","PRODUCTO","EXTRA","COMBO").contains(type))errores.add("Menu: tipo inválido para "+name);
                if(name.isBlank())errores.add("Menu: nombre vacío");if(!productosEnExcel.add(key))errores.add("Menu: nombre duplicado normalizado por tipo: "+name);
                try{catalogo.validarProductoImportacion(sucursal,type,name);}catch(RuntimeException e){errores.add("Menu: "+e.getMessage());}
            }
            validarRefs(variantes,productosEnExcel,errores,"Variantes");validarRefs(recetasFila,productosEnExcel,errores,"Recetas");
            Set<String> nombresStock=new HashSet<>();for(var row:stocks.values()){String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1),key=tipoNombre(type,name);if(!Set.of("INSUMO","PRODUCTO").contains(type))errores.add("StockInicial: el tipo debe ser INSUMO o PRODUCTO: "+name);if(!nombresStock.add(key))errores.add("StockInicial: producto duplicado: "+name);if(!productosEnExcel.contains(key))errores.add("StockInicial: producto y tipo inexistentes en Menu: "+name);try{if(new BigDecimal(val(row,2)).signum()<=0)throw new IllegalArgumentException();}catch(Exception e){errores.add("StockInicial: cantidad inválida para "+name);}}
            if(!errores.isEmpty())return new Resultado(false,0,0,0,errores);
            Map<String,Long> productIds=new HashMap<>();for(var row:productos.values()){String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1);Long category=longNull(val(row,3)),unit=longNull(val(row,4));var p=catalogo.importarProducto(actor,sucursal,new CatalogoDto.ProductoSolicitud(sucursal,category,unit,name,val(row,2),type,false,false));productIds.put(tipoNombre(type,name),p.idProducto());}
            Map<String,Long> variantIds=new HashMap<>();for(var row:variantes.values()){String type=val(row,0).toUpperCase(Locale.ROOT),product=val(row,1),variant=val(row,2);Long id=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));var v=catalogo.importarVariante(actor,sucursal,id,variant);variantIds.put(tipoNombre(type,product)+"|"+norm(variant),v.idVarianteProducto());String channel=val(row,3).toUpperCase(Locale.ROOT);if(!val(row,4).isBlank())catalogo.importarPrecio(actor,sucursal,id,v.idVarianteProducto(),channel,new BigDecimal(val(row,4)));}
            Map<String,List<List<String>>> gruposReceta=new LinkedHashMap<>();for(var row:recetasFila.values()){String key=tipoNombre(val(row,0),val(row,1))+"|"+norm(val(row,2));gruposReceta.computeIfAbsent(key,k->new ArrayList<>()).add(row);}
            for(var group:gruposReceta.values()){List<String> first=group.get(0);String type=val(first,0).toUpperCase(Locale.ROOT),product=val(first,1),variant=val(first,2);Long productId=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));Long variantId=variant.isBlank()?null:variantIds.getOrDefault(tipoNombre(type,product)+"|"+norm(variant),catalogo.buscarVarianteImportacion(productId,variant));List<CatalogoDto.ComponenteSolicitud> components=new ArrayList<>();for(List<String> row:group){Long ingredientId=catalogo.buscarProductoImportacion(sucursal,"INSUMO",val(row,3));if(ingredientId==null)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Insumo no encontrado: "+val(row,3));components.add(new CatalogoDto.ComponenteSolicitud(ingredientId,new BigDecimal(val(row,4))));}recetas.crearVersion(actor,sucursal,productId,new CatalogoDto.RecetaSolicitud(variantId,val(first,5),components));}
            for(var row:stocks.values()){String type=val(row,0).toUpperCase(Locale.ROOT),product=val(row,1);Long productId=productIds.getOrDefault(tipoNombre(type,product),catalogo.buscarProductoImportacion(sucursal,type,product));LocalDate expiry=val(row,3).isBlank()?null:LocalDate.parse(val(row,3));inventario.registrarEntrada(actor,sucursal,productId,new InventarioDto.LoteSolicitud(new BigDecimal(val(row,2)),expiry,val(row,4),val(row,5),UUID.randomUUID().toString()),true);}
            return new Resultado(true,productos.size(),variantes.size(),stocks.size(),List.of());
        }catch(ResponseStatusException e){throw e;}catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"No se pudo procesar el Excel; no se aplicaron cambios",e);}
    }
    private static void leer(Workbook wb,String sheet,List<String> headers,Map<String,List<String>> target,List<String> errors){Sheet s=wb.getSheet(sheet);if(s==null){errors.add("Falta hoja "+sheet);return;}DataFormatter fmt=new DataFormatter(Locale.ROOT);Row h=s.getRow(0);if(h==null){errors.add("Hoja vacía: "+sheet);return;}for(int i=0;i<headers.size();i++)if(!headers.get(i).equalsIgnoreCase(fmt.formatCellValue(h.getCell(i)).trim()))errors.add(sheet+": encabezado esperado "+headers.get(i)+" en columna "+(i+1));for(int r=1;r<=s.getLastRowNum();r++){Row row=s.getRow(r);if(row==null)continue;List<String> vals=new ArrayList<>();for(int c=0;c<headers.size();c++)vals.add(fmt.formatCellValue(row.getCell(c)).trim());if(vals.stream().allMatch(String::isBlank))continue;target.put(sheet+"!"+(r+1),vals);}}
    private static void validarRefs(Map<String,List<String>> rows,Set<String> productKeys,List<String> errors,String sheet){for(var row:rows.values()){String type=val(row,0).toUpperCase(Locale.ROOT);if(!productKeys.contains(tipoNombre(type,val(row,1))))errors.add(sheet+": producto no declarado en Menu: "+val(row,1));}}
    private static String val(List<String> row,int i){return i<row.size()?row.get(i):"";}private static String norm(String s){return (s==null?"":s.trim()).toLowerCase(Locale.ROOT);}private static String tipoNombre(String t,String n){return t.trim().toUpperCase(Locale.ROOT)+"|"+norm(n);}private static Long longNull(String s){return s.isBlank()?null:Long.valueOf(s);}
    public record Resultado(boolean aplicado,int productos,int variantes,int stocks,List<String> errores){}
}
