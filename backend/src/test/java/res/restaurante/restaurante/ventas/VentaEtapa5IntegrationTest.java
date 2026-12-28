package res.restaurante.restaurante.ventas;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import res.restaurante.restaurante.cocina.CocinaService;
import res.restaurante.restaurante.cocina.CocinaDto.Operacion;
import res.restaurante.restaurante.cocina.CocinaDto.Pieza;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import static res.restaurante.restaurante.ventas.VentaDto.*;
import res.restaurante.restaurante.caja.CajaService;
import res.restaurante.restaurante.catalogo.CatalogoDto;
import res.restaurante.restaurante.catalogo.CatalogoService;
import res.restaurante.restaurante.catalogo.RecetaService;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;

@SpringBootTest
class VentaEtapa5IntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired VentaService ventas;
    @Autowired CatalogoService catalogo;
    @Autowired RecetaService recetas;
    @Autowired InventarioService inventario;
    @Autowired CajaService caja;
    @Autowired CocinaService cocina;

    @AfterEach void clearSecurity(){SecurityContextHolder.clearContext();}

    private Long insumoPieza(Fixture f,Long unidad,String nombre){
        return jdbc.queryForObject("""
            INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo)
            VALUES (?,?,?,'INSUMO') RETURNING id_producto
            """,Long.class,f.branch(),unidad,nombre);
    }

    @Test
    void despieceReservaCobroEntregaYSobrantes(){
        Fixture f=fixture();
        var unidad=catalogo.crearUnidad(f.actor(),f.branch(),new CatalogoDto.UnidadSolicitud("Pieza","pz","UNIDAD",0));
        Long pollo=insumoPieza(f,unidad.idUnidadMedida(),"Pollo entero");
        Long ala=insumoPieza(f,unidad.idUnidadMedida(),"Ala");
        Long milanesa=insumoPieza(f,unidad.idUnidadMedida(),"Milanesa");
        inventario.registrarEntrada(f.actor(),f.branch(),pollo,lote("1","ingreso-pollo"),false);
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("50","ingreso-harina"),false);
        var session=caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var dos=BigDecimal.valueOf(2);
        var despiece=new Operacion(null,null,null,null,pollo,null,BigDecimal.ONE,null,null,null,null,null,
                List.of(new Pieza(ala,"",dos),new Pieza(milanesa,"",BigDecimal.ONE)));
        var hecho=cocina.registrar(f.actor(),f.branch(),"despiece",despiece,"desp");
        assertEquals(hecho,cocina.registrar(f.actor(),f.branch(),"despiece",despiece,"desp"));
        assertEquals(0,inventario.saldo(f.actor(),f.branch(),pollo).saldoFisico().signum());
        assertEquals(0,BigDecimal.ONE.compareTo(inventario.saldo(f.actor(),f.branch(),milanesa).saldoFisico()));
        cocina.registrar(f.actor(),f.branch(),"composicion",new Operacion(null,null,null,f.variant(),null,null,
                null,null,null,null,null,null,List.of(new Pieza(ala,"Grande",BigDecimal.ONE))),"compo");
        cocina.registrar(f.actor(),f.branch(),"tanda",new Operacion(null,null,null,null,null,null,null,null,null,
                null,null,null,List.of(new Pieza(ala,"",dos))),"tanda");
        var estado=cocina.estado(f.actor(),f.branch());
        Long tanda=(Long)estado.existencias().getFirst().get("id_tanda");
        var r=new Operacion(null,null,null,null,null,"López",null,null,null,null,"SALON",true,
                List.of(new Pieza(ala,"",BigDecimal.ONE)));
        var reserva=cocina.registrar(f.actor(),f.branch(),"reserva",r,"reserva");
        cocina.registrar(f.actor(),f.branch(),"reserva",r,"reserva2");
        assertThrows(ResponseStatusException.class,()->cocina.registrar(f.actor(),f.branch(),"reserva",r,"exceso"));
        var pedido=crearPedido(f,"pedido",BigDecimal.ONE);
        var pagos=List.of(new PagoSolicitud("EFECTIVO",BigDecimal.TEN,false,null));
        assertThrows(ResponseStatusException.class,()->ventas.cobrar(f.actor(),f.branch(),pedido.idPedido(),
                new CobroSolicitud(pagos,null,"López",true,reserva.idDespacho(),false),"sin-confirmar"));
        var venta=ventas.cobrar(f.actor(),f.branch(),pedido.idPedido(),
                new CobroSolicitud(pagos,null,"López",true,reserva.idDespacho(),true),"confirmada");
        assertEquals("López",ventas.venta(f.actor(),f.branch(),venta.idVenta()).nombreReferencia());
        assertEquals(0,inventario.saldo(f.actor(),f.branch(),ala).saldoFisico().signum());
        assertEquals(0,new BigDecimal("45").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).saldoFisico()));
        Long pagado=jdbc.queryForObject("SELECT id_despacho FROM despachos_cocina WHERE id_venta=?",Long.class,venta.idVenta());
        var entrega=new Operacion(null,null,pagado,null,null,null,null,null,null,null,null,null,null);
        assertThrows(ResponseStatusException.class,()->cocina.registrar(f.actor(),f.branch(),"entregar",entrega,"entrega"));
        cocina.registrar(f.actor(),f.branch(),"lista",new Operacion(tanda,null,null,null,null,null,null,null,null,null,null,null,null),"lista");
        cocina.registrar(f.actor(),f.branch(),"entregar",entrega,"entrega");
        caja.cerrar(f.actor(),f.branch(),session.idSesion(),BigDecimal.TEN,null);
        var fin=cocina.estado(f.actor(),f.branch());
        assertTrue(fin.pendientes().isEmpty());
        assertEquals(Boolean.TRUE,fin.existencias().getFirst().get("revisar"));
        assertEquals(0,BigDecimal.ONE.compareTo((BigDecimal)fin.existencias().getFirst().get("libres")));
    }

    @Test
    void pedidoDelDuenoSinCobroNoDuplicaConsumo(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("100","harina"),false);
        var cajaActual=caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var platos=List.of(new ConsumoSolicitud("DUENO","Dueño",f.product(),f.variant(),new BigDecimal("15"),"Almuerzo"));
        var consumos=ventas.consumoPedido(f.actor(),f.branch(),platos,"pedido-dueno");
        assertEquals(consumos.getFirst().idConsumoInterno(),
                ventas.consumoPedido(f.actor(),f.branch(),platos,"pedido-dueno").getFirst().idConsumoInterno());
        assertEquals(0,new BigDecimal("25").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).saldoFisico()));
        assertEquals(0,caja.obtener(f.actor(),f.branch(),cajaActual.idSesion()).efectivoEsperado().signum());
        assertTrue(ventas.turno(f.actor(),f.branch()).isEmpty());
    }

    @Test
    void dosReservasNoCompartenLaUltimaPieza() throws Exception {
        Fixture f=fixture();
        Long unidad=catalogo.crearUnidad(f.actor(),f.branch(),new CatalogoDto.UnidadSolicitud("Pieza","pz","UNIDAD",0)).idUnidadMedida();
        Long ala=insumoPieza(f,unidad,"Ala");
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var piezas=List.of(new Pieza(ala,"",BigDecimal.ONE));
        cocina.registrar(f.actor(),f.branch(),"ingreso",new Operacion(null,null,null,null,null,null,null,null,
                "Ingreso del dueño",null,null,null,piezas),"ingreso");
        var r=new Operacion(null,null,null,null,null,null,null,null,null,null,"SALON",false,piezas);
        CountDownLatch inicio=new CountDownLatch(1);
        Callable<Integer> reservar=()->{
            inicio.await();
            try{
                cocina.registrar(f.actor(),f.branch(),"reserva",r,UUID.randomUUID().toString());
                return 1;
            }catch(ResponseStatusException e){
                assertEquals(409,e.getStatusCode().value());
                return 0;
            }
        };
        try(var pool=Executors.newFixedThreadPool(2)){
            var primera=pool.submit(reservar);
            var segunda=pool.submit(reservar);
            inicio.countDown();
            assertEquals(1,primera.get()+segunda.get());
        }
    }

    @Test
    void cambioCorreccionesYReintentosRespetanElTurno(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("100.000","stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),new BigDecimal("10.00"),null,null);
        var order=crearPedido(f,"pedido-"+f.suffix(),new BigDecimal("2.000"));
        var pagos=List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("5.00"),false,null),
                new PagoSolicitud("QR",new BigDecimal("15.00"),true,null));
        String clave="pago-"+f.suffix();
        assertThrows(ResponseStatusException.class,()->ventas.cobrar(f.actor(),f.branch(),order.idPedido(),
                new CobroSolicitud(pagos,new BigDecimal("4.99")),clave));
        var venta=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(pagos,new BigDecimal("50")),clave);
        assertEquals(new BigDecimal("45.00"),venta.cambio());
        assertThrows(ResponseStatusException.class,()->ventas.cobrar(f.actor(),f.branch(),order.idPedido(),
                new CobroSolicitud(pagos,new BigDecimal("51")),clave));
        var qr=new CorreccionSolicitud("QR",null,true,"Transferencia verificada",venta.revisionPago());
        String claveQr="qr-"+f.suffix();
        var corregida=ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),qr,claveQr);
        assertNull(corregida.cambio());
        assertEquals(corregida.revisionPago(),ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),qr,claveQr).revisionPago());
        assertEquals(new BigDecimal("10.00"),caja.resumen(f.actor(),f.branch(),session.idSesion()).efectivoEsperado());
        var efectivo=new CorreccionSolicitud("EFECTIVO",new BigDecimal("100"),false,"Error de registro",corregida.revisionPago());
        assertThrows(ResponseStatusException.class,()->ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),efectivo,claveQr));
        var finalizada=ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),efectivo,"ef-"+f.suffix());
        assertEquals(new BigDecimal("80.00"),ventas.venta(f.actor(),f.branch(),venta.idVenta()).cambio());
        assertThrows(ResponseStatusException.class,()->ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),qr,"vieja-"+f.suffix()));
        assertEquals(new BigDecimal("30.00"),caja.resumen(f.actor(),f.branch(),session.idSesion()).efectivoEsperado());
        assertEquals(1,ventas.turno(f.actor(),f.branch()).size());
        assertEquals(2,jdbc.queryForObject("SELECT count(*) FROM pagos_venta WHERE id_venta=?",Integer.class,venta.idVenta()));
        assertEquals(0,new BigDecimal("90").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).saldoFisico()));
        caja.cerrar(f.actor(),f.branch(),session.idSesion(),new BigDecimal("30.00"),null);
        assertThrows(ResponseStatusException.class,()->ventas.corregirPago(f.actor(),f.branch(),venta.idVenta(),
                new CorreccionSolicitud("QR",null,true,"Turno cerrado",finalizada.revisionPago()),"cerrada-"+f.suffix()));
    }

    @Test
    void cobroMixtoConservaRecetaConsumeReservaYRegistraSoloEfectivoEnCaja(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("100.000","stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),new BigDecimal("10.00"),null,null);
        var order=crearPedido(f,"pedido-"+f.suffix(),new BigDecimal("2.000"));
        var paid=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(
                new PagoSolicitud("EFECTIVO",new BigDecimal("5.00"),false,null),
                new PagoSolicitud("QR",new BigDecimal("15.00"),true,"qr-test"))),"cobro-"+f.suffix());
        var retry=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(
                new PagoSolicitud("QR",new BigDecimal("15.00"),true,"qr-test"),
                new PagoSolicitud("EFECTIVO",new BigDecimal("5.00"),false,null))),"cobro-"+f.suffix());
        assertEquals(paid.idVenta(),retry.idVenta());
        assertEquals(0,new BigDecimal("90.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).saldoFisico()));
        assertEquals(0,new BigDecimal("15.00").compareTo(caja.obtener(f.actor(),f.branch(),session.idSesion()).efectivoEsperado()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM ventas WHERE id_sucursal=?",Integer.class,f.branch()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM movimientos_caja WHERE id_venta=? AND monto=5.00",Integer.class,paid.idVenta()));
    }

    @Test
    void dobleCreacionConMismaClaveNoDuplicaNiPedidoNiReserva(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("20.000","stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var first=crearPedido(f,"idem-pedido-"+f.suffix(),new BigDecimal("1.000"));
        var replay=crearPedido(f,"idem-pedido-"+f.suffix(),new BigDecimal("1.000"));
        assertEquals(first.idPedido(),replay.idPedido());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM pedidos_borrador WHERE id_sucursal=?",Integer.class,f.branch()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM pedido_reservas WHERE id_pedido=?",Integer.class,first.idPedido()));
    }

    @Test
    void cobrosConcurrentesConLaMismaClaveDevuelvenUnaVenta() throws Exception {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("20.000","stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var order=crearPedido(f,"pedido-conc-"+f.suffix(),BigDecimal.ONE);
        var request=new CobroSolicitud(List.of(new PagoSolicitud("QR",new BigDecimal("10.00"),true,"qr-conc")));
        CountDownLatch start=new CountDownLatch(1);
        try(ExecutorService workers=Executors.newFixedThreadPool(2)){
            Future<VentaDto.Venta> first=workers.submit(()->cobrarConcurrente(start,f,order.idPedido(),request,"pago-conc-"+f.suffix()));
            Future<VentaDto.Venta> second=workers.submit(()->cobrarConcurrente(start,f,order.idPedido(),request,"pago-conc-"+f.suffix()));
            start.countDown();
            assertEquals(first.get().idVenta(),second.get().idVenta());
        }
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM ventas WHERE id_pedido=?",Integer.class,order.idPedido()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM movimientos_caja WHERE tipo='VENTA' AND id_sesion_caja=?",Integer.class,
                jdbc.queryForObject("SELECT id_sesion_caja FROM pedidos_borrador WHERE id_pedido=?",Long.class,order.idPedido())));
    }

    @Test
    void edicionConservaElPrecioYLaVersionDeRecetaCapturadosAlCrear(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("50.000","stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var original=crearPedido(f,"pedido-snapshot-"+f.suffix(),BigDecimal.ONE);
        Long originalRecipe=original.lineas().getFirst().idRecetaVersion();
        catalogo.cambiarPrecio(f.actor(),f.branch(),f.product(),f.variant(),new CatalogoDto.PrecioSolicitud("SALON",new BigDecimal("25.00")));
        recetas.crearVersion(f.actor(),f.branch(),f.product(),new CatalogoDto.RecetaSolicitud(f.variant(),"Nueva receta",List.of(
                new CatalogoDto.ComponenteSolicitud(f.ingredient(),new BigDecimal("12.000")))));
        var edited=ventas.editar(f.actor(),f.branch(),original.idPedido(),new PedidoSolicitud(null,List.of(
                new LineaSolicitud(f.product(),f.variant(),BigDecimal.ONE))),"edit-snapshot-"+f.suffix());
        assertEquals(0,new BigDecimal("10.00").compareTo(edited.lineas().getFirst().precioUnitario()));
        assertEquals(originalRecipe,edited.lineas().getFirst().idRecetaVersion());
        assertEquals(0,new BigDecimal("5.000").compareTo(edited.reservas().getFirst().cantidad()));
    }

    @Test
    void consumoInternoNoGeneraVentaYQuedaVinculadoAlMovimiento(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("20.000","stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var request=new ConsumoSolicitud("CORTESIA","Invitado",f.product(),f.variant(),BigDecimal.ONE,"Atención al cliente");
        var first=ventas.consumoInterno(f.actor(),f.branch(),request,"consumo-"+f.suffix());
        var replay=ventas.consumoInterno(f.actor(),f.branch(),request,"consumo-"+f.suffix());
        assertEquals(first.idConsumoInterno(),replay.idConsumoInterno());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM ventas WHERE id_sucursal=?",Integer.class,f.branch()));
        assertEquals(1,first.movimientosInventario().size());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM movimientos_inventario WHERE id_consumo_interno=?",Integer.class,first.idConsumoInterno()));
    }

    @Test
    void stockInsuficienteImpideCrearPedidoYDejaSinReservaParcial(){
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("1.000","stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        assertThrows(ResponseStatusException.class,()->crearPedido(f,"fallo-"+f.suffix(),new BigDecimal("2.000")));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM pedidos_borrador WHERE id_sucursal=?",Integer.class,f.branch()));
        assertEquals(0,new BigDecimal("1.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).disponible()));
    }

    @Test
    void devolucionDeProductoCerradoReponeElMismoLoteYReembolsaUnaSolaVez(){
        Fixture f=directFixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("10.000","producto-inicial-"+f.suffix()),true);
        Long originalLot=jdbc.queryForObject("SELECT id_lote_inventario FROM lotes_inventario WHERE id_sucursal=? AND id_producto=?",Long.class,f.branch(),f.product());
        var session=caja.abrir(f.actor(),f.branch(),new BigDecimal("10.00"),null,null);
        var order=crearPedido(f,"pedido-directo-"+f.suffix(),new BigDecimal("2.000"));
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(
                new PagoSolicitud("EFECTIVO",new BigDecimal("20.00"),false,null))),"cobro-directo-"+f.suffix());
        assertEquals(0,new BigDecimal("8.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
        var request=new DevolucionSolicitud(List.of(new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"CERRADO")),"La botella llegó cerrada");
        var refund=ventas.devolver(f.actor(),f.branch(),sale.idVenta(),request,"devolucion-directa-"+f.suffix());
        var replay=ventas.devolver(f.actor(),f.branch(),sale.idVenta(),request,"devolucion-directa-"+f.suffix());
        assertEquals(refund.idDevolucion(),replay.idDevolucion());
        assertTrue(refund.lineas().getFirst().repuestoStock());
        assertEquals(0,new BigDecimal("9.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM movimientos_inventario WHERE id_devolucion=? AND tipo='REPOSICION' AND id_lote_inventario=?",Integer.class,refund.idDevolucion(),originalLot));
        assertEquals(0,new BigDecimal("20.00").compareTo(caja.obtener(f.actor(),f.branch(),session.idSesion()).efectivoEsperado()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM movimientos_caja WHERE id_devolucion=? AND tipo='DEVOLUCION'",Integer.class,refund.idDevolucion()));
    }

    @Test
    void devolucionAbiertaSeRechazaSinMoverCajaNiInventario(){
        Fixture f=directFixture();inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("5.000","abierta-stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),new BigDecimal("10.00"),null,null);
        var order=crearPedido(f,"pedido-abierto-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("10.00"),false,null))),"pago-abierto-"+f.suffix());
        assertThrows(ResponseStatusException.class,()->ventas.devolver(f.actor(),f.branch(),sale.idVenta(),
                new DevolucionSolicitud(List.of(new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"ABIERTO")),"Botella abierta"),"ret-abierto-"+f.suffix()));
        assertEquals(0,new BigDecimal("4.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
        assertEquals(0,new BigDecimal("20.00").compareTo(caja.obtener(f.actor(),f.branch(),session.idSesion()).efectivoEsperado()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM devoluciones WHERE id_venta=?",Integer.class,sale.idVenta()));
    }

    @Test
    void devolucionDePlatoPreparadoNoReponeIngredientes(){
        Fixture f=fixture();jdbc.update("UPDATE productos_catalogo SET permite_devolucion=true,permite_reposicion=true WHERE id_producto=?",f.product());
        inventario.registrarEntrada(f.actor(),f.branch(),f.ingredient(),lote("20.000","plato-stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),new BigDecimal("10.00"),null,null);
        var order=crearPedido(f,"pedido-preparado-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("10.00"),false,null))),"pago-preparado-"+f.suffix());
        var refund=ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"PREPARADO")),"Producto ya preparado"),"ret-preparado-"+f.suffix());
        assertFalse(refund.lineas().getFirst().repuestoStock());
        assertEquals(0,new BigDecimal("15.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.ingredient()).saldoFisico()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM movimientos_inventario WHERE id_devolucion=?",Integer.class,refund.idDevolucion()));
    }

    @Test
    void noPermiteDevolverMasDeLoVendidoAunqueSeUseOtraClave(){
        Fixture f=directFixture();inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("3.000","limite-stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),new BigDecimal("20.00"),null,null);
        var order=crearPedido(f,"pedido-limite-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("10.00"),false,null))),"pago-limite-"+f.suffix());
        ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"CERRADO")),"Devolución completa"),"ret-limite-uno-"+f.suffix());
        assertThrows(ResponseStatusException.class,()->ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                new LineaDevolucionSolicitud(f.product(),f.variant(),new BigDecimal("0.001"),"CERRADO")),"Devolución extra"),"ret-limite-dos-"+f.suffix()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM devoluciones WHERE id_venta=?",Integer.class,sale.idVenta()));
        assertEquals(0,new BigDecimal("3.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
    }

    @Test
    void efectivoInsuficienteBloqueaDevolucionDeVentaQrSinCambiarEstado(){
        Fixture f=directFixture();inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("3.000","qr-stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        var order=crearPedido(f,"pedido-qr-ret-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("QR",new BigDecimal("10.00"),true,"qr-refund"))),"pago-qr-ret-"+f.suffix());
        assertThrows(ResponseStatusException.class,()->ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"CERRADO")),"QR devuelto en efectivo"),"ret-qr-sin-efectivo-"+f.suffix()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM devoluciones WHERE id_venta=?",Integer.class,sale.idVenta()));
        assertEquals(0,new BigDecimal("0.00").compareTo(caja.obtener(f.actor(),f.branch(),session.idSesion()).efectivoEsperado()));
        assertEquals(0,new BigDecimal("2.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
    }

    @Test
    void noPermiteDevolverUnaVentaDeTurnoCerradoDesdeLaSiguienteCaja(){
        Fixture f=directFixture();inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("3.000","turno-stock-"+f.suffix()),true);
        var firstSession=caja.abrir(f.actor(),f.branch(),new BigDecimal("5.00"),null,null);
        var order=crearPedido(f,"pedido-turno-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("10.00"),false,null))),"pago-turno-"+f.suffix());
        BigDecimal closeAmount=caja.obtener(f.actor(),f.branch(),firstSession.idSesion()).efectivoEsperado();
        caja.cerrar(f.actor(),f.branch(),firstSession.idSesion(),closeAmount,null);
        caja.abrir(f.actor(),f.branch(),closeAmount,null,firstSession.idSesion());
        assertThrows(ResponseStatusException.class,()->ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                new LineaDevolucionSolicitud(f.product(),f.variant(),BigDecimal.ONE,"CERRADO")),"Devolución turno posterior"),"ret-turno-posterior-"+f.suffix()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM devoluciones WHERE id_venta=?",Integer.class,sale.idVenta()));
        assertEquals(0,new BigDecimal("2.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
    }

    @Test
    void productoDirectoSinExistenciasNoSePuedeVender(){
        Fixture f=directFixture();inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("1.000","directo-sin-stock-"+f.suffix()),true);
        caja.abrir(f.actor(),f.branch(),BigDecimal.ZERO,null,null);
        assertThrows(ResponseStatusException.class,()->crearPedido(f,"pedido-directo-sin-stock-"+f.suffix(),new BigDecimal("2.000")));
        assertEquals(0,new BigDecimal("1.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).disponible()));
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM pedidos_borrador WHERE id_sucursal=? AND clave_idempotencia=?",Integer.class,
                f.branch(),"pedido-directo-sin-stock-"+f.suffix()));
    }

    @Test
    void devolucionesFraccionadasDistribuyenElRedondeoHastaElTotalOriginal(){
        Fixture f=directFixture();catalogo.cambiarPrecio(f.actor(),f.branch(),f.product(),f.variant(),new CatalogoDto.PrecioSolicitud("SALON",new BigDecimal("0.05")));
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("2.000","fracciones-stock-"+f.suffix()),true);
        var session=caja.abrir(f.actor(),f.branch(),BigDecimal.ONE,null,null);
        var order=crearPedido(f,"pedido-fracciones-"+f.suffix(),BigDecimal.ONE);
        var sale=ventas.cobrar(f.actor(),f.branch(),order.idPedido(),new CobroSolicitud(List.of(new PagoSolicitud("EFECTIVO",new BigDecimal("0.05"),false,null))),"pago-fracciones-"+f.suffix());
        BigDecimal[] portions={new BigDecimal("0.333"),new BigDecimal("0.333"),new BigDecimal("0.334")};BigDecimal refunded=BigDecimal.ZERO;
        for(int i=0;i<portions.length;i++){
            var result=ventas.devolver(f.actor(),f.branch(),sale.idVenta(),new DevolucionSolicitud(List.of(
                    new LineaDevolucionSolicitud(f.product(),f.variant(),portions[i],"CERRADO")),"Prueba devolución fraccionada"),"ret-fracciones-"+i+"-"+f.suffix());
            refunded=refunded.add(result.importeTotal());
        }
        assertEquals(0,new BigDecimal("0.05").compareTo(refunded));
        assertEquals(0,new BigDecimal("2.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM ventas WHERE id_venta=?",Integer.class,sale.idVenta()));
        assertEquals(3,jdbc.queryForObject("SELECT count(*) FROM devoluciones WHERE id_venta=?",Integer.class,sale.idVenta()));
        assertEquals(0,new BigDecimal("1.00").compareTo(caja.obtener(f.actor(),f.branch(),session.idSesion()).efectivoEsperado()));
    }

    private VentaDto.Pedido crearPedido(Fixture f,String key,BigDecimal quantity){
        return ventas.crear(f.actor(),f.branch(),new PedidoSolicitud("SALON",List.of(new LineaSolicitud(f.product(),f.variant(),quantity))),key);
    }
    private VentaDto.Venta cobrarConcurrente(CountDownLatch start,Fixture f,Long order,
            CobroSolicitud request,String key)throws Exception{
        start.await();SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(f.actor(),null,List.of()));
        try{return ventas.cobrar(f.actor(),f.branch(),order,request,key);}finally{SecurityContextHolder.clearContext();}
    }
    private InventarioDto.LoteSolicitud lote(String quantity,String key){return new InventarioDto.LoteSolicitud(new BigDecimal(quantity),null,null,"Venta etapa 5",key);}

    private Fixture fixture(){
        String suffix=UUID.randomUUID().toString();
        Long persona=jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",Long.class,"Prueba ventas");
        Long user=jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",Long.class,"venta-"+suffix,persona,"hash-no-utilizable");
        Long branch=jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",Long.class,"Sucursal venta "+suffix);
        Long admin=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Administrador'",Long.class);
        jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)",user,branch,admin);
        JwtUser actor=new JwtUser(user,"venta-test","session","session-id",branch,0);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor,null,List.of()));
        var unit=catalogo.crearUnidad(actor,branch,new CatalogoDto.UnidadSolicitud("Gramo","g","MASA",3));
        Long ingredient=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo) VALUES (?,?,?,'INSUMO') RETURNING id_producto",Long.class,branch,unit.idUnidadMedida(),"Harina "+suffix);
        Long product=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,nombre,tipo) VALUES (?,?,'PLATO') RETURNING id_producto",Long.class,branch,"Plato "+suffix);
        Long variant=jdbc.queryForObject("INSERT INTO variantes_producto(id_producto,nombre) VALUES (?, 'Regular') RETURNING id_variante_producto",Long.class,product);
        catalogo.cambiarPrecio(actor,branch,product,variant,new CatalogoDto.PrecioSolicitud("SALON",new BigDecimal("10.00")));
        recetas.crearVersion(actor,branch,product,new CatalogoDto.RecetaSolicitud(variant,"Receta prueba",List.of(new CatalogoDto.ComponenteSolicitud(ingredient,new BigDecimal("5.000")))));
        return new Fixture(branch,product,variant,ingredient,unit.idUnidadMedida(),actor,suffix);
    }
    private Fixture directFixture(){
        Fixture base=fixture();
        Long product=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo,permite_devolucion,permite_reposicion) VALUES (?,?,?,'PRODUCTO',true,true) RETURNING id_producto",Long.class,base.branch(),base.unit(),"Bebida cerrada "+base.suffix());
        Long variant=jdbc.queryForObject("INSERT INTO variantes_producto(id_producto,nombre) VALUES (?,'Botella') RETURNING id_variante_producto",Long.class,product);
        catalogo.cambiarPrecio(base.actor(),base.branch(),product,variant,new CatalogoDto.PrecioSolicitud("SALON",new BigDecimal("10.00")));
        return new Fixture(base.branch(),product,variant,base.ingredient(),base.unit(),base.actor(),base.suffix());
    }
    private record Fixture(Long branch,Long product,Long variant,Long ingredient,Long unit,JwtUser actor,String suffix){}
}
