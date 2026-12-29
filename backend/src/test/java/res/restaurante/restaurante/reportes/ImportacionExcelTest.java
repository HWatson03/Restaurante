package res.restaurante.restaurante.reportes;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import res.restaurante.restaurante.catalogo.CatalogoService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ImportacionExcelTest {
    @Test
    void conservaLaFilaDeOrigenYReportaHojasFaltantes() throws Exception {
        var errores = new ArrayList<String>();
        var bytes = new ByteArrayOutputStream();
        try (var libro = new XSSFWorkbook()) {
            var menu = libro.createSheet("Menu");
            var encabezado = menu.createRow(0);
            var columnas = List.of("tipo", "nombre", "descripcion", "idCategoriaMenu", "idUnidadBase");
            for (int i = 0; i < columnas.size(); i++) encabezado.createCell(i).setCellValue(columnas.get(i));
            var fila = menu.createRow(2);
            fila.createCell(0).setCellValue("INSUMO");
            fila.createCell(1).setCellValue(" Arroz ");
            libro.write(bytes);
        }
        var hojas = LectorExcel.leer(new ByteArrayInputStream(bytes.toByteArray()), errores);
        assertEquals(List.of("INSUMO", "Arroz", "", "", ""), hojas.productos().get("Menu!3"));
        assertEquals(List.of("Falta hoja Variantes", "Falta hoja Recetas", "Falta hoja StockInicial"), errores);
    }

    @Test
    void detectaDuplicadosNormalizadosYReferenciasSinProducto() {
        var catalogo = mock(CatalogoService.class);
        var errores = new ArrayList<String>();
        var hojas = new LectorExcel.Hojas(
                Map.of("Menu!2", List.of("INSUMO", "Arroz"), "Menu!3", List.of("insumo", "arroz")),
                Map.of("Variantes!2", List.of("PLATO", "Sopa")), Map.of(), Map.of());
        ValidadorImportacion.validar(hojas, catalogo, 7L, errores);
        assertEquals(2, errores.size());
        assertTrue(errores.getFirst().contains("duplicado"));
        assertTrue(errores.getLast().contains("Sopa"));
        verify(catalogo).validarProductoImportacion(7L, "INSUMO", "Arroz");
        verify(catalogo).validarProductoImportacion(7L, "INSUMO", "arroz");
        verifyNoMoreInteractions(catalogo);
    }
}
