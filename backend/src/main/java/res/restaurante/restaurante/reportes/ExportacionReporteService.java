package res.restaurante.restaurante.reportes;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.*;

import lombok.RequiredArgsConstructor;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.engine.design.*;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.export.*;
import net.sf.jasperreports.pdf.JRPdfExporter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.reportes.ReportesDto.*;

/** Genera archivos PDF/XLSX de reportes operativos (JasperReports) y la plantilla de importación Excel. */
@Service
@RequiredArgsConstructor
public class ExportacionReporteService {
    private final ReportesService reportes;

    public byte[] exportar(JwtUser actor, String tipo, Filtro filtro, boolean xlsx) {
        reportes.validarExportacion(actor, filtro);
        List<?> data = switch (tipo) {
            case "ventas" -> reportes.ventas(actor, filtro).filas();
            case "pagos" -> reportes.pagos(actor, filtro).filas();
            case "cajas" -> reportes.cajas(actor, filtro).filas();
            case "gastos" -> reportes.gastos(actor, filtro).filas();
            case "consumos" -> reportes.consumos(actor, filtro).filas();
            case "consumos-por-plato" -> reportes.consumoPorPlato(actor, filtro).filas();
            case "existencias" -> reportes.existencia(actor, filtro, null).filas();
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipo de reporte inexistente");
        };

        try {
            JasperDesign jasper = plantilla(tipo, filtro, actor, data);
            List<Map<String, ?>> rows = filas(data, jasper.getFields().length);
            JasperPrint print = JasperFillManager.fillReport(
                    JasperCompileManager.compileReport(jasper),
                    new HashMap<>(),
                    new JRMapCollectionDataSource(rows));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (xlsx) {
                JRXlsxExporter exporter = new JRXlsxExporter();
                exporter.setExporterInput(new SimpleExporterInput(print));
                exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
                exporter.exportReport();
            } else {
                JRPdfExporter exporter = new JRPdfExporter();
                exporter.setExporterInput(new SimpleExporterInput(print));
                exporter.setExporterOutput(new SimpleOutputStreamExporterOutput(out));
                exporter.exportReport();
            }
            return out.toByteArray();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo generar el reporte", e);
        }
    }

    public byte[] generarPlantillaImportacion() {
        String[][] defs = {
                {"Menu", "tipo", "nombre", "descripcion", "idCategoriaMenu", "idUnidadBase"},
                {"Variantes", "tipoProducto", "producto", "variante", "canal", "precio"},
                {"Recetas", "tipoProducto", "producto", "variante", "insumo", "cantidad", "instrucciones"},
                {"StockInicial", "tipoProducto", "producto", "cantidad", "fechaVencimiento", "codigoLote", "referencia"}
        };
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (String[] def : defs) {
                var sheet = workbook.createSheet(def[0]);
                Row header = sheet.createRow(0);
                for (int i = 1; i < def.length; i++) {
                    header.createCell(i - 1).setCellValue(def[i]);
                    sheet.setColumnWidth(i - 1, Math.min(10000, Math.max(4000, def[i].length() * 400)));
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo generar la plantilla", e);
        }
    }

    private static List<Map<String, ?>> filas(List<?> records, int columns) {
        List<Map<String, ?>> out = new ArrayList<>();
        for (Object record : records) {
            Map<String, Object> row = new LinkedHashMap<>();
            RecordComponent[] components = record.getClass().getRecordComponents();
            for (int i = 0; i < components.length; i++) {
                try {
                    row.put("c" + i, String.valueOf(components[i].getAccessor().invoke(record)));
                } catch (ReflectiveOperationException e) {
                    row.put("c" + i, "");
                }
            }
            out.add(row);
        }
        if (out.isEmpty()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 0; i < columns; i++) {
                row.put("c" + i, i == 0 ? "Sin resultados" : "");
            }
            out.add(row);
        }
        return out;
    }

    private static JasperDesign plantilla(String type, Filtro filter, JwtUser actor, List<?> rows) throws JRException {
        JasperDesign j = new JasperDesign();
        j.setName("ReporteOperativo");
        j.setPageWidth(842);
        j.setPageHeight(595);
        j.setColumnWidth(782);
        j.setLeftMargin(30);
        j.setRightMargin(30);
        j.setTopMargin(30);
        j.setBottomMargin(30);

        int count = rows.isEmpty() ? 1 : rows.getFirst().getClass().getRecordComponents().length;
        int width = Math.max(36, 782 / count);
        String[] names = rows.isEmpty()
                ? new String[]{"resultado"}
                : Arrays.stream(rows.getFirst().getClass().getRecordComponents())
                        .map(RecordComponent::getName)
                        .toArray(String[]::new);

        for (int i = 0; i < count; i++) {
            JRDesignField f = new JRDesignField();
            f.setName("c" + i);
            f.setValueClass(String.class);
            j.addField(f);
        }

        JRDesignBand title = new JRDesignBand();
        title.setHeight(36);
        JRDesignStaticText titleText = new JRDesignStaticText();
        titleText.setX(0);
        titleText.setY(0);
        titleText.setWidth(780);
        titleText.setHeight(18);
        titleText.setText("Reporte " + type + " | Sucursal " + filter.idSucursal()
                + " | " + filter.desde() + " a " + filter.hasta()
                + " | Generado " + Instant.now() + " | Autor " + actor.userId());
        title.addElement(titleText);
        j.setTitle(title);

        JRDesignBand header = new JRDesignBand();
        header.setHeight(28);
        JRDesignBand detail = new JRDesignBand();
        detail.setHeight(24);
        for (int i = 0; i < count; i++) {
            int x = i * width;
            JRDesignStaticText h = new JRDesignStaticText();
            h.setX(x);
            h.setY(0);
            h.setWidth(width - 2);
            h.setHeight(26);
            h.setText(names[i]);
            header.addElement(h);

            JRDesignTextField t = new JRDesignTextField();
            t.setX(x);
            t.setY(0);
            t.setWidth(width - 2);
            t.setHeight(22);
            t.setFontSize(8f);
            t.setExpression(new JRDesignExpression("$F{c" + i + "}"));
            detail.addElement(t);
        }
        j.setColumnHeader(header);
        ((JRDesignSection) j.getDetailSection()).addBand(detail);
        return j;
    }
}
