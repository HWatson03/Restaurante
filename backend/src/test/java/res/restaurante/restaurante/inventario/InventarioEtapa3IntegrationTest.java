package res.restaurante.restaurante.inventario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.web.servlet.MockMvc;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.config.security.JwtService;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import org.junit.jupiter.api.AfterEach;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InventarioEtapa3IntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired InventarioService inventario;
    @Autowired RecepcionInsumosService recepciones;
    @Autowired MockMvc mockMvc;
    @Autowired JwtService jwtService;
    @Autowired AccesoRepository accesos;
    @Autowired EntityManager entityManager;

    @AfterEach
    void limpiarContextoSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void recepcionYDespieceConservanLaObservacionSinInflarElStock() {
        Fixture f = fixture();
        Long unidad = jdbc.queryForObject("""
                INSERT INTO unidades_medida(id_sucursal,nombre,simbolo,tipo,escala)
                VALUES (?, 'Unidad', 'ud', 'UNIDAD', 0) RETURNING id_unidad_medida
                """, Long.class, f.branch());
        Long pollo = crearInsumoPorUnidad(f, unidad, "Pollo entero");
        Long ala = crearInsumoPorUnidad(f, unidad, "Ala");
        Long milanesa = crearInsumoPorUnidad(f, unidad, "Milanesa");
        inventario.registrarEntrada(f.actor(), f.branch(), pollo, lote("1", null, "stock-previo"), false);
        var entrada = new RecepcionInsumosService.Solicitud(null, null, List.of(
                new RecepcionInsumosService.Linea(pollo, null, BigDecimal.ONE, BigDecimal.ZERO, null),
                new RecepcionInsumosService.Linea(ala, "Grande", new BigDecimal("20"), new BigDecimal("5"),
                        "Llegaron con puro hueso")));
        var recibida = recepciones.registrar(f.actor(), f.branch(), entrada, "recepcion-prueba");
        assertEquals(recibida.idRecepcion(), recepciones.registrar(f.actor(), f.branch(), entrada,
                "recepcion-prueba").idRecepcion());
        assertEquals("inventory-test", recibida.recibidoPor());
        assertEquals(0, new BigDecimal("15").compareTo(inventario.saldo(f.actor(), f.branch(), ala).disponible()));
        assertEquals("Llegaron con puro hueso", recibida.detalles().get(1).motivo());
        assertEquals("Grande", recibida.detalles().get(1).tamano());

        var solicitud = new RecepcionInsumosService.Solicitud(recibida.detalles().getFirst().idDetalle(),
                BigDecimal.ONE, List.of(new RecepcionInsumosService.Linea(milanesa, null, BigDecimal.ONE,
                        BigDecimal.ZERO, null)));
        var despiece = recepciones.registrar(f.actor(), f.branch(), solicitud, "despiece-prueba");
        assertEquals(despiece.idRecepcion(), recepciones.registrar(f.actor(), f.branch(), solicitud,
                "despiece-prueba").idRecepcion());
        assertEquals(0, BigDecimal.ONE.compareTo(inventario.saldo(f.actor(), f.branch(), pollo).disponible()));
        assertEquals(0, BigDecimal.ONE.compareTo(inventario.saldo(f.actor(), f.branch(), milanesa).disponible()));
        assertEquals(despiece.idRecepcion(), recepciones.listar(f.actor(), f.branch(), 0).getFirst().idRecepcion());
        assertThrows(ResponseStatusException.class, () ->
                recepciones.registrar(f.actor(), f.branch(), entrada, "despiece-prueba"));
    }

    private Long crearInsumoPorUnidad(Fixture f, Long unidad, String nombre) {
        return jdbc.queryForObject("""
                INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo)
                VALUES (?,?,?,'INSUMO') RETURNING id_producto
                """, Long.class, f.branch(), unidad, nombre);
    }

    @Test
    @Transactional
    void stockInicialEntradasYMermaConservanSaldoEIdempotencia() {
        Fixture f=fixture();
        var initial=inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("10.000",null,"inicial-"+f.suffix()),true);
        var replay=inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("10.000",null,"inicial-"+f.suffix()),true);
        assertEquals(initial.idMovimientoInventario(),replay.idMovimientoInventario());
        assertThrows(ResponseStatusException.class,()->inventario.registrarEntrada(f.actor(),f.branch(),f.product(),
                lote("11.000",null,"inicial-"+f.suffix()),true));

        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("5.000",LocalDate.now().plusDays(30),"entrada-"+f.suffix()),false);
        var shrink=inventario.registrarMerma(f.actor(),f.branch(),f.product(),new InventarioDto.OperacionSolicitud(
                new BigDecimal("2.000"),"Merma de prueba","Producto dañado","merma-"+f.suffix()));

        assertEquals(1,shrink.size());
        assertEquals("MERMA",shrink.getFirst().tipo());
        var saldo=inventario.saldo(f.actor(),f.branch(),f.product());
        assertEquals(0,new BigDecimal("13.000").compareTo(saldo.saldoFisico()));
        assertEquals(0,new BigDecimal("13.000").compareTo(saldo.disponible()));
        assertThrows(ResponseStatusException.class,()->inventario.registrarEntrada(f.actor(),f.branch(),f.product(),
                lote("1.000",null,"otro-inicial-"+f.suffix),true));
    }

    @Test
    @Transactional
    void reservaReduceDisponibilidadYExpiraSinDescontarExistencia() {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("8.000",null,"stock-"+f.suffix),true);
        var reservation=inventario.reservar(f.actor(),f.branch(),f.product(),new InventarioDto.ReservaSolicitud(
                new BigDecimal("6.000"),"Borrador venta","reserva-"+f.suffix));
        var balance=inventario.saldo(f.actor(),f.branch(),f.product());
        assertEquals(0,new BigDecimal("8.000").compareTo(balance.saldoFisico()));
        assertEquals(0,new BigDecimal("6.000").compareTo(balance.reservado()));
        assertEquals(0,new BigDecimal("2.000").compareTo(balance.disponible()));
        assertThrows(ResponseStatusException.class,()->inventario.reservar(f.actor(),f.branch(),f.product(),new InventarioDto.ReservaSolicitud(
                new BigDecimal("5.000"),"Borrador venta","reserva-"+f.suffix)));

        inventario.consumirReserva(f.actor(),f.branch(),reservation.idReservaInventario(),"consumir-"+f.suffix);
        assertThrows(ResponseStatusException.class,()->inventario.consumirReserva(f.actor(),f.branch(),reservation.idReservaInventario(),"consumir-alterno-"+f.suffix));
        balance=inventario.saldo(f.actor(),f.branch(),f.product());
        assertEquals(0,new BigDecimal("2.000").compareTo(balance.saldoFisico()));
        assertEquals(0,new BigDecimal("2.000").compareTo(balance.disponible()));
    }

    @Test
    @Transactional
    void conteoPausaArticuloHastaConfirmarYDejaAjusteTrazable() {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("10.000",null,"stock-"+f.suffix),true);
        var request=new InventarioDto.ConteoSolicitud("Conteo de prueba",List.of(f.product()),"conteo-"+f.suffix);
        var count=inventario.iniciarConteo(f.actor(),f.branch(),request);
        var replay=inventario.iniciarConteo(f.actor(),f.branch(),request);
        assertEquals(count.idConteoInventario(),replay.idConteoInventario());
        assertThrows(ResponseStatusException.class,()->inventario.iniciarConteo(f.actor(),f.branch(),
                new InventarioDto.ConteoSolicitud("Otro motivo",List.of(f.product()),"conteo-"+f.suffix)));
        assertThrows(ResponseStatusException.class,()->inventario.registrarMerma(f.actor(),f.branch(),f.product(),
                new InventarioDto.OperacionSolicitud(new BigDecimal("1.000"),"No procede","Pausa","merma-pausada-"+f.suffix)));
        inventario.ingresarConteo(f.actor(),f.branch(),count.idConteoInventario(),f.product(),new BigDecimal("9.000"));
        var confirmed=inventario.confirmarConteo(f.actor(),f.branch(),count.idConteoInventario());
        assertEquals(confirmed.idConteoInventario(),inventario.confirmarConteo(f.actor(),f.branch(),count.idConteoInventario()).idConteoInventario());

        assertEquals("CONFIRMADO",confirmed.estado());
        assertEquals(0,new BigDecimal("9.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
        assertTrue(inventario.movimientos(f.actor(),f.branch(),f.product(),0,50).stream().anyMatch(m->m.tipo().equals("AJUSTE_NEGATIVO")));
    }

    @Test
    @Transactional
    void ajustesConMotivoYAlertasDeVencimientoYMinimo() {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("10.000",LocalDate.now().plusDays(10),"stock-"+f.suffix),true);
        inventario.configurarStockMinimo(f.actor(),f.branch(),f.product(),new BigDecimal("5.000"));
        assertTrue(inventario.alertas(f.actor(),f.branch()).stream().anyMatch(a->a.tipo().equals("VENCIMIENTO")));

        var changes=inventario.ajustar(f.actor(),f.branch(),f.product(),new InventarioDto.AjusteSolicitud(false,
                new BigDecimal("7.000"),"Corrección conteo","Se encontraron siete unidades menos","ajuste-"+f.suffix));
        assertTrue(changes.stream().allMatch(m->m.tipo().equals("AJUSTE_NEGATIVO")));
        assertTrue(inventario.alertas(f.actor(),f.branch()).stream().anyMatch(a->a.tipo().equals("STOCK_MINIMO")));
        assertEquals(0,new BigDecimal("3.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).disponible()));
    }

    @Test
    @Transactional
    void lotesVencidosPermanecenEnSaldoFisicoPeroNoSePuedenConsumir() {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("4.000",LocalDate.now().minusDays(1),"vencido-"+f.suffix),true);
        var saldo=inventario.saldo(f.actor(),f.branch(),f.product());
        assertEquals(0,new BigDecimal("4.000").compareTo(saldo.saldoFisico()));
        assertEquals(0,new BigDecimal("4.000").compareTo(saldo.vencido()));
        assertEquals(0,new BigDecimal("0.000").compareTo(saldo.disponible()));
        assertThrows(ResponseStatusException.class,()->inventario.registrarMerma(f.actor(),f.branch(),f.product(),
                new InventarioDto.OperacionSolicitud(new BigDecimal("1.000"),"Merma","Prueba","merma-vencido-"+f.suffix)));
    }

    @Test
    @Transactional
    void consumePrimeroElLoteConVencimientoMasProximo() {
        Fixture f=fixture();
        var first=inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("2.000",LocalDate.now().plusDays(5),"lote-1-"+f.suffix),true);
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("2.000",LocalDate.now().plusDays(10),"lote-2-"+f.suffix),false);

        var out=inventario.registrarMerma(f.actor(),f.branch(),f.product(),new InventarioDto.OperacionSolicitud(
                new BigDecimal("1.000"),"FEFO","Prueba de vencimiento","merma-fefo-"+f.suffix));

        assertEquals(first.idLoteInventario(),out.getFirst().idLoteInventario());
        assertEquals(0,new BigDecimal("3.000").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).disponible()));
    }

    @Test
    @Transactional
    void preparacionConsumeVersionFijadaDeRecetaSinDuplicarPorReintento() {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("5.000",null,"stock-"+f.suffix),true);
        Long dish=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,nombre,tipo) VALUES (?,?,'PLATO') RETURNING id_producto",Long.class,f.branch(),"Plato "+f.suffix);
        Long recipe=jdbc.queryForObject("INSERT INTO recetas_versiones(id_producto,numero_version,instrucciones,id_creado_por) VALUES (?,1,'Preparación',?) RETURNING id_receta_version",Long.class,dish,f.actor().userId());
        jdbc.update("INSERT INTO componentes_receta(id_receta_version,id_producto_insumo,id_unidad_medida,cantidad,orden) VALUES (?,?,?,?,0)",recipe,f.product(),
                jdbc.queryForObject("SELECT id_unidad_base FROM productos_catalogo WHERE id_producto=?",Long.class,f.product()),new BigDecimal("0.250000"));

        var first=inventario.consumirReceta(f.actor(),f.branch(),dish,recipe,new BigDecimal("2.000"),"Preparación almuerzo","prep-"+f.suffix);
        var retry=inventario.consumirReceta(f.actor(),f.branch(),dish,recipe,new BigDecimal("2.000"),"Preparación almuerzo","prep-"+f.suffix);

        assertEquals(1,first.size()); assertEquals(first.getFirst().idMovimientoInventario(),retry.getFirst().idMovimientoInventario());
        assertThrows(ResponseStatusException.class,()->inventario.consumirReceta(f.actor(),f.branch(),dish,recipe,new BigDecimal("3.000"),"Preparación almuerzo","prep-"+f.suffix));
        assertEquals("PREPARACION",first.getFirst().tipo());
        assertEquals(0,new BigDecimal("4.500").compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).disponible()));
    }

    @Test
    void dosSalidasConcurrentesNoPuedenConsumirLaMismaUltimaUnidad() throws Exception {
        Fixture f=fixture();
        try {
            inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("1.000",null,"stock-race-"+f.suffix),true);
            var pool=Executors.newFixedThreadPool(2);
            try {
                var one=pool.submit(()->mermarUnaUnidad(f,"salida-a-"+f.suffix));
                var two=pool.submit(()->mermarUnaUnidad(f,"salida-b-"+f.suffix));
                int successful=(one.get()?1:0)+(two.get()?1:0);
                assertEquals(1,successful);
                assertEquals(0,BigDecimal.ZERO.compareTo(inventario.saldo(f.actor(),f.branch(),f.product()).saldoFisico()));
            } finally { pool.shutdownNow(); }
        } finally { limpiarFixture(f); }
    }

    @Test
    @Transactional
    void endpointReservaInformaVencimientoYDevuelveDisponibleElSaldo() throws Exception {
        Fixture f=fixture();
        inventario.registrarEntrada(f.actor(),f.branch(),f.product(),lote("8.000",null,"http-stock-"+f.suffix),true);
        String token=token(f.actor());
        String path="/api/v1/inventario/sucursales/"+f.branch()+"/articulos/"+f.product()+"/reservas";
        String key="http-reserva-"+f.suffix;

        mockMvc.perform(post(path).header("Authorization","Bearer "+token).header("Idempotency-Key",key)
                .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":\"6.000\",\"referencia\":\"prueba HTTP\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.estado").value("ACTIVA"));
        jdbc.update("UPDATE reservas_inventario SET fecha_expiracion=now()-interval '1 second' WHERE id_sucursal=? AND clave_idempotencia=?",f.branch(),key);
        entityManager.clear();

        mockMvc.perform(post(path).header("Authorization","Bearer "+token).header("Idempotency-Key",key)
                .contentType(MediaType.APPLICATION_JSON).content("{\"cantidad\":\"6.000\",\"referencia\":\"prueba HTTP\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.estado").value("VENCIDA"));
        mockMvc.perform(get("/api/v1/inventario/sucursales/"+f.branch()+"/articulos/"+f.product()+"/saldo")
                .header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reservado").value(0)).andExpect(jsonPath("$.disponible").value(8));
    }

    private boolean mermarUnaUnidad(Fixture f,String key){
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(f.actor(),null,List.of()));
        try {
            inventario.registrarMerma(f.actor(),f.branch(),f.product(),new InventarioDto.OperacionSolicitud(
                    BigDecimal.ONE,"Salida concurrente","Prueba de bloqueo",key));
            return true;
        } catch(ResponseStatusException e) {
            if(e.getStatusCode()==HttpStatus.CONFLICT)return false;
            throw e;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private String token(JwtUser actor){
        UUID session=UUID.randomUUID(); java.time.Instant now=java.time.Instant.now();
        accesos.crearSesion(session,actor.userId(),"inventory-http-refresh-"+session,now,now,now.plusSeconds(3600));
        return jwtService.createAccessToken(actor.userId(),actor.subject(),actor.role(),session,actor.branchId(),actor.securityVersion());
    }

    private void limpiarFixture(Fixture f){
        jdbc.update("DELETE FROM movimientos_inventario WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM reservas_inventario WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM detalle_conteo_inventario WHERE id_conteo_inventario IN (SELECT id_conteo_inventario FROM conteos_inventario WHERE id_sucursal=?)",f.branch());
        jdbc.update("DELETE FROM conteos_inventario WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM stock_minimo_producto WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM lotes_inventario WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM productos_catalogo WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM unidades_medida WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM asignaciones_usuario_sucursal WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM sucursales WHERE id_sucursal=?",f.branch());
        jdbc.update("DELETE FROM usuarios WHERE id_usuario=?",f.actor().userId());
    }

    private InventarioDto.LoteSolicitud lote(String quantity,LocalDate expiry,String key){
        return new InventarioDto.LoteSolicitud(new BigDecimal(quantity),expiry,null,"Prueba",key);
    }
    private Fixture fixture(){
        String suffix=UUID.randomUUID().toString();
        Long persona=jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",Long.class,"Prueba inventario");
        Long user=jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",Long.class,"inventory-test-"+suffix,persona,"invalid-hash");
        Long branch=jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",Long.class,"Sucursal inventario "+suffix);
        Long role=jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Administrador'",Long.class);
        jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)",user,branch,role);
        Long unit=jdbc.queryForObject("INSERT INTO unidades_medida(id_sucursal,nombre,simbolo,tipo,escala) VALUES (?,?,'kg','MASA',3) RETURNING id_unidad_medida",Long.class,branch,"Unidad "+suffix);
        Long product=jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo) VALUES (?,?,?,'INSUMO') RETURNING id_producto",Long.class,branch,unit,"Insumo "+suffix);
        JwtUser actor=new JwtUser(user,"inventory-test","session","session-id",branch,0);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor,null,List.of()));
        return new Fixture(branch,product,actor,suffix);
    }
    private record Fixture(Long branch,Long product,JwtUser actor,String suffix){}
}
