package res.restaurante.restaurante.reportes;

import java.math.BigDecimal;
import java.util.*;

import res.restaurante.restaurante.catalogo.CatalogoService;

final class ValidadorImportacion {
    private ValidadorImportacion() {}

    static void validar(LectorExcel.Hojas hojas, CatalogoService catalogo, Long sucursal, List<String> errores) {
        var productos = hojas.productos();
        var variantes = hojas.variantes();
        var recetasFila = hojas.recetas();
        var stocks = hojas.stocks();
        Set<String> productosEnExcel=new HashSet<>();for(var row:productos.values()){
            String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1);String key=tipoNombre(type,name);
            if(!Set.of("PLATO","INSUMO","PRODUCTO","EXTRA","COMBO").contains(type))errores.add("Menu: tipo inválido para "+name);
            if(name.isBlank())errores.add("Menu: nombre vacío");if(!productosEnExcel.add(key))errores.add("Menu: nombre duplicado normalizado por tipo: "+name);
            try{catalogo.validarProductoImportacion(sucursal,type,name);}catch(RuntimeException e){errores.add("Menu: "+e.getMessage());}
        }
        validarRefs(variantes,productosEnExcel,errores,"Variantes");validarRefs(recetasFila,productosEnExcel,errores,"Recetas");
        Set<String> nombresStock=new HashSet<>();for(var row:stocks.values()){String type=val(row,0).toUpperCase(Locale.ROOT),name=val(row,1),key=tipoNombre(type,name);if(!Set.of("INSUMO","PRODUCTO").contains(type))errores.add("StockInicial: el tipo debe ser INSUMO o PRODUCTO: "+name);if(!nombresStock.add(key))errores.add("StockInicial: producto duplicado: "+name);if(!productosEnExcel.contains(key))errores.add("StockInicial: producto y tipo inexistentes en Menu: "+name);try{if(new BigDecimal(val(row,2)).signum()<=0)throw new IllegalArgumentException();}catch(Exception e){errores.add("StockInicial: cantidad inválida para "+name);}}
    }

    private static void validarRefs(Map<String,List<String>> rows,Set<String> productKeys,List<String> errors,String sheet){for(var row:rows.values()){String type=val(row,0).toUpperCase(Locale.ROOT);if(!productKeys.contains(tipoNombre(type,val(row,1))))errors.add(sheet+": producto no declarado en Menu: "+val(row,1));}}
    static String val(List<String> row,int i){return i<row.size()?row.get(i):"";}
    static String norm(String s){return (s==null?"":s.trim()).toLowerCase(Locale.ROOT);}
    static String tipoNombre(String t,String n){return t.trim().toUpperCase(Locale.ROOT)+"|"+norm(n);}
}
