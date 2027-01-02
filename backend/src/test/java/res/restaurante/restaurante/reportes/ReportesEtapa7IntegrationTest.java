package res.restaurante.restaurante.reportes;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import res.restaurante.restaurante.caja.CajaService;
import res.restaurante.restaurante.catalogo.CatalogoDto;
import res.restaurante.restaurante.catalogo.CatalogoService;
import res.restaurante.restaurante.catalogo.RecetaService;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.ventas.VentaDto;
import res.restaurante.restaurante.ventas.VentaService;
import static res.restaurante.restaurante.ventas.VentaDto.*;
import static res.restaurante.restaurante.reportes.ReportesDto.*;

@SpringBootTest
@Transactional
class ReportesEtapa7IntegrationTest {
    @Autowired JdbcTemplate jdbc; @Autowired CatalogoService catalogo; @Autowired RecetaService recetas;
    @Autowired InventarioService inventario; @Autowired CajaService caja; @Autowired VentaService ventas;
    @Autowired ReportesService reportes; @Autowired ReportesController controller; @Autowired ImportacionExcelService importador;
    @AfterEach void clearSecurity(){SecurityContextHolder.clearContext();}

    @Test
    void reconciliaVentaDevolucionConsumoYCierreYGeneraExportaciones() throws Exception {
        Fixture f=fixture();
        catalogo.crearProducto(f.actor(),new CatalogoDto.ProductoSolicitud(f.branch(),null,null,"Nombre compartido",null,"PLATO",false,false));
        catalogo.crearProducto(f.actor(),new CatalogoDto.ProductoSolicitud(f.branch(),null,null,"Nombre compartido",null,"EXTRA",false,false));
        assertThrows(org.springframework.web.server.ResponseStatusException.class,()->catalogo.crearProducto(f.actor(),new CatalogoDto.ProductoSolicitud(f.branch(),null,null,"nombre compartido",null,"PLATO",false,false)));
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),new InventarioDto.LoteSolicitud(new BigDecimal("20.000"),null,null,"Carga inicial","stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),new BigDecimal("30.00"),null,null);
        var order=ventas.crear(f.actor(),f.branch(),new PedidoSolicitud("SALON",List.of(new LineaSolicitud(f.product(),f.variant(),BigDecimal.ONE))),"pedido-"+f.suffix());
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("10.00"),false,null))),"venta-"+f.suffix());
        ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"PREPARADO")),"Devolución de prueba"),"refund-"+f.suffix());
        caja.cerrar(f.actor(),f.branch(),session.idSesion(),new BigDecimal("30.00"),null);
        Filtro filter=new Filtro(f.branch(),LocalDate.now(),LocalDate.now(),session.idSesion(),f.actor().userId());

        VentaDia sales=reportes.ventas(f.actor(),filter).filas().getFirst();
        assertEquals(0,new BigDecimal("10.00").compareTo(sales.ventasBrutas()));
        assertEquals(0,new BigDecimal("10.00").compareTo(sales.devoluciones()));
        assertEquals(0,new BigDecimal("0.00").compareTo(sales.ventasNetas()));
        assertEquals(0,new BigDecimal("10.00").compareTo(sales.pagosEfectivo()));
        assertEquals(0,new BigDecimal("10.00").compareTo(sales.reembolsosEfectivo()));
        assertEquals(0,new BigDecimal("15.000").compareTo(reportes.existencia(f.actor(),filter,f.ingredient()).filas().getFirst().saldoFinal()));
        assertEquals("Plato "+f.suffix(),reportes.consumoPorPlato(f.actor(),filter).filas().getFirst().plato());
        assertEquals(0,new BigDecimal("10.00").compareTo(reportes.cajas(f.actor(),filter).filas().getFirst().devoluciones()));

        Authentication auth=new UsernamePasswordAuthenticationToken(f.actor(),null,List.of());
        SecurityContextHolder.getContext().setAuthentication(auth);
        var pdf=controller.pdf("ventas",f.branch(),LocalDate.now(),LocalDate.now(),session.idSesion(),f.actor().userId());
        assertEquals("application/pdf",pdf.getHeaders().getContentType().toString());
        assertTrue(new String(pdf.getBody(),0,4).startsWith("%PDF"));
        var xlsx=controller.xlsx("ventas",f.branch(),LocalDate.now(),LocalDate.now(),session.idSesion(),f.actor().userId());
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",xlsx.getHeaders().getContentType().toString());
        assertEquals('P',xlsx.getBody()[0]);assertEquals('K',xlsx.getBody()[1]);
        var template=controller.plantillaImportacion();assertEquals('P',template.getBody()[0]);assertEquals('K',template.getBody()[1]);

        byte[] invalid=excelDuplicado();
        int before=jdbc.queryForObject("SELECT count(*) FROM productos_catalogo WHERE id_sucursal=?",Integer.class,f.branch());
        var result=importador.importar(f.actor(),f.branch(),archivo(invalid));
        assertFalse(result.aplicado());
        assertEquals(before,jdbc.queryForObject("SELECT count(*) FROM productos_catalogo WHERE id_sucursal=?",Integer.class,f.branch()));

        var unit=catalogo.crearUnidad(f.actor(),f.branch(),new CatalogoDto.UnidadSolicitud("Mililitro","ml","VOLUMEN",3));
        var valid=importador.importar(f.actor(),f.branch(),archivo(excelValido(unit.idUnidadMedida(),f.suffix())));
        assertTrue(valid.aplicado(),valid.errores().toString());
        Long importedIngredient=jdbc.queryForObject("SELECT id_producto FROM productos_catalogo WHERE id_sucursal=? AND nombre=? AND tipo='INSUMO'",Long.class,f.branch(),"Jarabe "+f.suffix());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM movimientos_inventario WHERE id_sucursal=? AND id_producto=? AND tipo='STOCK_INICIAL'",Integer.class,f.branch(),importedIngredient));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM recetas_versiones r JOIN productos_catalogo p ON p.id_producto=r.id_producto WHERE p.id_sucursal=? AND p.nombre=?",Integer.class,f.branch(),"Bebida "+f.suffix()));

        LocalDate historicalDay=LocalDate.now().minusYears(2);
        jdbc.update("UPDATE ventas SET fecha_operativa=? WHERE id_venta=?",historicalDay,sale.idVenta());
        jdbc.queryForObject("SELECT archivar_historial_antiguo()",Long.class);
        assertTrue(jdbc.queryForObject("SELECT archivado FROM ventas WHERE id_venta=?",Boolean.class,sale.idVenta()));
        assertEquals(1,reportes.ventas(f.actor(),new Filtro(f.branch(),historicalDay,historicalDay,null,null)).filas().size());
        String suffix=UUID.randomUUID().toString();
        Long cashierPerson=jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",Long.class,"Cajera prueba");
        Long cashier=jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",Long.class,"cashier-report-"+suffix,cashierPerson,"hash-no-utilizable");
        Long cashierRole=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Cajera'",Long.class);jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)",cashier,f.branch(),cashierRole);JwtUser limited=new JwtUser(cashier,"cashier-test","session","session-id",f.branch(),0);assertEquals(403,assertThrows(org.springframework.web.server.ResponseStatusException.class,()->reportes.ventas(limited,new Filtro(f.branch(),historicalDay,historicalDay,null,null))).getStatusCode().value());
    }

    private byte[] excelDuplicado() throws Exception {try(XSSFWorkbook w=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()){String[][] defs={{"Menu","PLATO","nombre","descripcion","idCategoriaMenu","idUnidadBase"},{"Variantes","tipoProducto","producto","variante","canal","precio"},{"Recetas","tipoProducto","producto","variante","insumo","cantidad","instrucciones"},{"StockInicial","tipoProducto","producto","cantidad","fechaVencimiento","codigoLote","referencia"}};for(String[] def:defs){var s=w.createSheet(def[0]);var h=s.createRow(0);for(int i=1;i<def.length;i++)h.createCell(i-1).setCellValue(def[i]);}var s=w.getSheet("Menu");for(int r=1;r<=2;r++){var row=s.createRow(r);row.createCell(0).setCellValue("PLATO");row.createCell(1).setCellValue("Duplicado");}w.write(out);return out.toByteArray();}}
    private byte[] excelValido(Long unit,String suffix) throws Exception {try(XSSFWorkbook w=new XSSFWorkbook();ByteArrayOutputStream out=new ByteArrayOutputStream()){String[][] headers={{"Menu","tipo","nombre","descripcion","idCategoriaMenu","idUnidadBase"},{"Variantes","tipoProducto","producto","variante","canal","precio"},{"Recetas","tipoProducto","producto","variante","insumo","cantidad","instrucciones"},{"StockInicial","tipoProducto","producto","cantidad","fechaVencimiento","codigoLote","referencia"}};for(String[] def:headers){var h=w.createSheet(def[0]).createRow(0);for(int i=1;i<def.length;i++)h.createCell(i-1).setCellValue(def[i]);}var menu=w.getSheet("Menu");var ingredient=menu.createRow(1);ingredient.createCell(0).setCellValue("INSUMO");ingredient.createCell(1).setCellValue("Jarabe "+suffix);ingredient.createCell(4).setCellValue(unit);var product=menu.createRow(2);product.createCell(0).setCellValue("PLATO");product.createCell(1).setCellValue("Bebida "+suffix);var variant=w.getSheet("Variantes").createRow(1);variant.createCell(0).setCellValue("PLATO");variant.createCell(1).setCellValue("Bebida "+suffix);variant.createCell(2).setCellValue("Vaso");variant.createCell(3).setCellValue("SALON");variant.createCell(4).setCellValue(12.5);var recipe=w.getSheet("Recetas").createRow(1);recipe.createCell(0).setCellValue("PLATO");recipe.createCell(1).setCellValue("Bebida "+suffix);recipe.createCell(2).setCellValue("Vaso");recipe.createCell(3).setCellValue("Jarabe "+suffix);recipe.createCell(4).setCellValue(5);recipe.createCell(5).setCellValue("Preparación de prueba");var stock=w.getSheet("StockInicial").createRow(1);stock.createCell(0).setCellValue("INSUMO");stock.createCell(1).setCellValue("Jarabe "+suffix);stock.createCell(2).setCellValue(20);stock.createCell(5).setCellValue("Carga fase 7");w.write(out);return out.toByteArray();}}
    private Fixture fixture(){String suffix=UUID.randomUUID().toString();Long persona=jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",Long.class,"Prueba reportes");Long user=jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",Long.class,"reportes-"+suffix,persona,"hash-no-utilizable");Long branch=jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",Long.class,"Sucursal reportes "+suffix);Long role=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Administrador'",Long.class);jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)",user,branch,role);JwtUser actor=new JwtUser(user,"reportes-test","session","session-id",branch,0);SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,List.of()));var unit=catalogo.crearUnidad(actor,branch,new CatalogoDto.UnidadSolicitud("Gramo","g","MASA",3));Long ingredient=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo) VALUES (?,?,?,'INSUMO') RETURNING id_producto",Long.class,branch,unit.idUnidadMedida(),"Harina "+suffix);Long product=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,nombre,tipo,permite_devolucion) VALUES (?,?,'PLATO',true) RETURNING id_producto",Long.class,branch,"Plato "+suffix);Long variant=jdbc.queryForObject("INSERT INTO variantes_producto(id_producto,nombre) VALUES (?, 'Regular') RETURNING id_variante_producto",Long.class,product);catalogo.cambiarPrecio(actor,branch,product,variant,new CatalogoDto.PrecioSolicitud("SALON",new BigDecimal("10.00")));recetas.crearVersion(actor,branch,product,new CatalogoDto.RecetaSolicitud(variant,"Receta prueba",List.of(new CatalogoDto.ComponenteSolicitud(ingredient,new BigDecimal("5.000")))));return new Fixture(actor,branch,product,variant,ingredient,suffix);}
    private record Fixture(JwtUser actor,Long branch,Long product,Long variant,Long ingredient,String suffix){}

    private static ArchivoEntrada archivo(byte[] contenido) {
        return new ArchivoEntrada(contenido.length, new ByteArrayResource(contenido));
    }
}
