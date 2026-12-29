package res.restaurante.restaurante.reportes;

import java.io.InputStream;
import java.util.*;
import org.apache.poi.ss.usermodel.*;

final class LectorExcel {
    private LectorExcel() {}

    record Hojas(Map<String,List<String>> productos, Map<String,List<String>> variantes,
                 Map<String,List<String>> recetas, Map<String,List<String>> stocks) {}

    static Hojas leer(InputStream entrada, List<String> errores) throws java.io.IOException {
        try (Workbook wb = WorkbookFactory.create(entrada)) {
            Map<String,List<String>> productos=new LinkedHashMap<>();Map<String,List<String>> variantes=new LinkedHashMap<>();
            Map<String,List<String>> recetasFila=new LinkedHashMap<>();Map<String,List<String>> stocks=new LinkedHashMap<>();
            leer(wb,"Menu",List.of("tipo","nombre","descripcion","idCategoriaMenu","idUnidadBase"),productos,errores);
            leer(wb,"Variantes",List.of("tipoProducto","producto","variante","canal","precio"),variantes,errores);
            leer(wb,"Recetas",List.of("tipoProducto","producto","variante","insumo","cantidad","instrucciones"),recetasFila,errores);
            leer(wb,"StockInicial",List.of("tipoProducto","producto","cantidad","fechaVencimiento","codigoLote","referencia"),stocks,errores);
            return new Hojas(productos, variantes, recetasFila, stocks);
        }
    }

    private static void leer(Workbook wb, String hoja, List<String> encabezados,
                             Map<String,List<String>> filas, List<String> errores) {
        Sheet sheet = wb.getSheet(hoja);
        if (sheet == null) {
            errores.add("Falta hoja "+hoja);
            return;
        }
        DataFormatter formato = new DataFormatter(Locale.ROOT);
        Row cabecera = sheet.getRow(0);
        if (cabecera == null) {
            errores.add("Hoja vacía: "+hoja);
            return;
        }
        for (int i=0; i<encabezados.size(); i++) {
            if (!encabezados.get(i).equalsIgnoreCase(formato.formatCellValue(cabecera.getCell(i)).trim()))
                errores.add(hoja+": encabezado esperado "+encabezados.get(i)+" en columna "+(i+1));
        }
        for (int i=1; i<=sheet.getLastRowNum(); i++) {
            Row fila = sheet.getRow(i);
            if (fila == null) continue;
            List<String> valores = new ArrayList<>();
            for (int c=0; c<encabezados.size(); c++)
                valores.add(formato.formatCellValue(fila.getCell(c)).trim());
            if (!valores.stream().allMatch(String::isBlank)) filas.put(hoja+"!"+(i+1), valores);
        }
    }
}
