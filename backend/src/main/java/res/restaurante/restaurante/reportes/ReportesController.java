package res.restaurante.restaurante.reportes;

import java.time.LocalDate;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import res.restaurante.restaurante.config.api.ArchivoEntrada;
import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.reportes.ReportesDto.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/reportes")
public class ReportesController {
    private static final String MIME_XLSX =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReportesService reportes;
    private final ExportacionReporteService exportacion;
    private final ImportacionExcelService importador;

    @GetMapping("/ventas")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<VentaDia> ventas(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.ventas(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/pagos")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<PagoMetodo> pagos(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.pagos(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/cajas")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<CajaVista> cajas(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.cajas(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/gastos")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<GastoVista> gastos(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.gastos(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/consumos")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<ConsumoVista> consumos(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.consumos(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/consumos-por-plato")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<ConsumoRecetaVista> consumoPorPlato(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        return reportes.consumoPorPlato(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable));
    }

    @GetMapping("/existencias")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.consultar')")
    public Informe<Existencia> existencias(
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idProducto) {
        return reportes.existencia(CurrentUser.actual(), new Filtro(idSucursal, desde, hasta, null, null), idProducto);
    }

    @GetMapping("/ventas/consolidado")
    @PreAuthorize("@permisoAutorizacion.tieneEnSucursales(#idSucursales, 'reportes.consolidar')")
    public ConsolidadoVentas consolidado(
            @RequestParam List<Long> idSucursales,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reportes.consolidarVentas(CurrentUser.actual(), idSucursales, desde, hasta);
    }

    @GetMapping(value = "/{tipo}/exportar", params = "formato=pdf")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.exportar')")
    public ResponseEntity<byte[]> pdf(
            @PathVariable String tipo,
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        byte[] contenido = exportacion.exportar(
                CurrentUser.actual(), tipo, new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable), false);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reporte-" + tipo + ".pdf\"")
                .body(contenido);
    }

    @GetMapping(value = "/{tipo}/exportar", params = "formato=xlsx")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'reportes.exportar')")
    public ResponseEntity<byte[]> xlsx(
            @PathVariable String tipo,
            @RequestParam Long idSucursal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) Long idSesionCaja,
            @RequestParam(required = false) Long idResponsable) {
        byte[] contenido = exportacion.exportar(
                CurrentUser.actual(), tipo, new Filtro(idSucursal, desde, hasta, idSesionCaja, idResponsable), true);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(MIME_XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reporte-" + tipo + ".xlsx\"")
                .body(contenido);
    }

    @PostMapping(value = "/importar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permisoAutorizacion.tieneAlgunoEnOGlobal(#idSucursal, 'menu.editar', 'inventario.entradas')")
    public ImportacionExcelService.Resultado importar(
            @RequestParam Long idSucursal,
            @RequestPart("archivo") MultipartFile archivo) {
        return importador.importar(CurrentUser.actual(), idSucursal, new ArchivoEntrada(archivo.getSize(), archivo));
    }

    @GetMapping("/plantilla-importacion")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> plantillaImportacion() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(MIME_XLSX))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"plantilla-importacion-yaps.xlsx\"")
                .body(exportacion.generarPlantillaImportacion());
    }
}
