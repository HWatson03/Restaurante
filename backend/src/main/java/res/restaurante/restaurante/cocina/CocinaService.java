package res.restaurante.restaurante.cocina;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;
import static res.restaurante.restaurante.cocina.CocinaDto.*;

@Service
public class CocinaService {
    private final CocinaRepository repositorio;
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final SesionCajaRepository sesiones;
    private final InventarioService inventario;
    private final CocinaEventosService eventos;

    public CocinaService(CocinaRepository repositorio,AccesoService acceso,SucursalRepository sucursales,
                         SesionCajaRepository sesiones,InventarioService inventario,CocinaEventosService eventos){
        this.repositorio=repositorio;
        this.acceso=acceso;
        this.sucursales=sucursales;
        this.sesiones=sesiones;
        this.inventario=inventario;
        this.eventos=eventos;
    }

    private static void validar(boolean ok,String mensaje){
        if(!ok)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,mensaje);
    }
    private static void exigir(boolean ok,String mensaje){
        if(!ok)throw new ResponseStatusException(HttpStatus.CONFLICT,mensaje);
    }
    private static ResponseStatusException ausente(){
        return new ResponseStatusException(HttpStatus.NOT_FOUND,"Registro de cocina inexistente");
    }
    private Set<String> autorizar(JwtUser actor,Long sucursal,String permiso){
        sucursales.findByIdSucursalAndActivaTrue(sucursal).orElseThrow(CocinaService::ausente);
        var permisos=acceso.permisos(actor.userId(),sucursal);
        if(!permisos.contains(permiso))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");
        return permisos;
    }
    private Long turno(JwtUser actor,Long sucursal,Set<String> permisos,boolean responsable){
        var caja=sesiones.findFirstByIdSucursalAndEstado(sucursal,"ABIERTA")
                .orElseThrow(()->new ResponseStatusException(HttpStatus.CONFLICT,"Abre la caja antes de operar"));
        sesiones.bloquearOperacion(caja.getIdSesionCaja());
        exigir(Boolean.TRUE.equals(repositorio.sesionAbierta(caja.getIdSesionCaja(),sucursal)),"La caja ya cerró");
        if(responsable && !actor.userId().equals(caja.getIdResponsable()) && !permisos.contains("caja.cerrar_ajena"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"La caja está a cargo de otra persona");
        return caja.getIdSesionCaja();
    }

    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Estado estado(JwtUser actor,Long sucursal){
        var permisos=autorizar(actor,sucursal,"cocina.consultar");
        boolean plantillas=permisos.contains("cocina.configurar") ||
                (permisos.contains("cocina.preparar") && permisos.contains("inventario.entradas"));
        return repositorio.estado(sucursal,permisos.contains("reportes.consultar"),plantillas);
    }

    public SseEmitter suscribirEventos(JwtUser actor,Long sucursal){
        autorizar(actor,sucursal,"cocina.consultar");
        return eventos.suscribir(sucursal);
    }

    private static String huella(String texto){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }

    @Transactional
    public Resultado registrar(JwtUser actor,Long sucursal,String accion,Operacion r,String clave){
        String permiso=switch(accion){
            case "plantilla","composicion" -> "cocina.configurar";
            case "despiece","tanda","lista","clasificar" -> "cocina.preparar";
            case "conteo","ingreso" -> "cocina.conciliar";
            case "reserva","cancelar","entregar" -> "cocina.despachar";
            default -> throw ausente();
        };
        var permisos=autorizar(actor,sucursal,permiso);
        validar(clave!=null && !clave.isBlank() && clave.length()<=100,"Clave de operación inválida");
        clave=res.restaurante.restaurante.config.api.IdempotenciaApi.validar(clave);
        validar(r!=null,"Solicitud inválida");
        validar(r.piezas()==null||r.piezas().size()<=100,"Máximo 100 líneas");
        sesiones.bloquearSucursal(sucursal);
        String hash=huella(actor.userId()+"|"+accion+"|"+r);
        var anterior=repositorio.operacionAnterior(sucursal,clave);
        if(!anterior.isEmpty()){
            exigir(hash.equals(anterior.getFirst().huella()),"Clave utilizada con otros datos");
            return anterior.getFirst().resultado();
        }
        boolean configuracion=permiso.equals("cocina.configurar");
        Long sesion=null;
        if(!configuracion && !accion.equals("despiece")){
            sesion=turno(actor,sucursal,permisos,!permiso.equals("cocina.preparar"));
        }else{
            sesiones.findFirstByIdSucursalAndEstado(sucursal,"ABIERTA").ifPresent(s->sesiones.bloquearOperacion(s.getIdSesionCaja()));
        }
        String detalle=texto(r.motivo(),240);
        if(r.nombre()!=null && configuracion)detalle=texto(r.nombre(),80);
        if(accion.equals("lista"))detalle="Tanda #"+r.idTanda();
        if(accion.equals("despiece"))detalle="Pollos enteros: "+r.cantidad()+" · "+texto(r.nombre(),80);
        if(accion.equals("composicion"))detalle="Variante #"+r.idVarianteProducto();
        if(accion.equals("entregar")||accion.equals("cancelar"))detalle="Despacho #"+r.idDespacho();
        Long op=repositorio.registrarOperacion(sucursal,actor.userId(),accion,clave,hash,detalle);
        Long despacho=null;
        switch(accion){
            case "plantilla","despiece" -> despiece(actor,sucursal,op,r,configuracion);
            case "composicion" -> configurar(sucursal,r);
            case "tanda","ingreso" -> {
                boolean ingreso=accion.equals("ingreso");
                if(ingreso)validar(!detalle.isBlank(),"Indica el motivo del ingreso");
                validar(r.minutos()==null||r.minutos()>0,"Los minutos deben ser positivos");
                var piezas=validarPiezas(sucursal,r.piezas());
                Long tanda=repositorio.crearTanda(sucursal,op,sesion,r.minutos(),ingreso);
                repositorio.actualizarDetalle("Tanda #"+tanda+" · "+piezas.stream().map(Pieza::cantidad).reduce(BigDecimal.ZERO,BigDecimal::add)+" piezas "+detalle,op);
                if(!ingreso)totales(piezas).forEach((producto,cantidad)->inventario.prepararPiezas(actor,sucursal,producto,
                        new InventarioDto.OperacionSolicitud(cantidad,"Tanda #"+tanda,"Preparación de piezas","tanda-"+tanda+"-"+producto)));
                for(Pieza p:piezas)repositorio.agregarPieza(tanda,p.idProducto(),p.tamano(),p.cantidad());
            }
            case "lista" -> {
                int filas=repositorio.marcarLista(sucursal,r.idTanda());
                if(filas==0)throw ausente();
            }
            case "clasificar" -> {
                var filas=repositorio.piezasParaClasificar(sucursal,r.idPieza(),sesion);
                if(filas.isEmpty())throw ausente();
                var fila=filas.getFirst();
                var libres=(BigDecimal)fila.get("libres");
                var partes=validarPiezas(sucursal,r.piezas());
                validar(partes.stream().allMatch(p->p.idProducto().equals(fila.get("id_producto"))&&!p.tamano().isBlank()),"Indica tamaños de la misma presa");
                var suma=partes.stream().map(Pieza::cantidad).reduce(BigDecimal.ZERO,BigDecimal::add);
                exigir(libres.compareTo(suma)>=0,"Hay menos piezas libres que las indicadas");
                repositorio.registrarAjuste(op,r.idPieza(),libres,libres.subtract(suma),"Clasificación por tamaño",sesion);
                for(Pieza p:partes){
                    Long nueva=repositorio.crearPieza((Long)fila.get("id_tanda"),p.idProducto(),p.tamano(),p.cantidad());
                    repositorio.registrarAjuste(op,nueva,p.cantidad(),p.cantidad(),"Tamaño confirmado",sesion);
                }
            }
            case "conteo" -> contar(sucursal,sesion,op,r);
            case "reserva" -> {
                validar("SALON".equals(r.canal())||"DELIVERY".equals(r.canal()),"Canal inválido");
                despacho=asignar(sucursal,sesion,null,null,r.nombre(),r.canal(),Boolean.TRUE.equals(r.paraLlevar()),
                        validarPiezas(sucursal,r.piezas()),null,false);
            }
            case "cancelar","entregar" -> {
                despacho=r.idDespacho();
                var registro=repositorio.bloquearDespacho(despacho,sucursal);
                if(registro.isEmpty())throw ausente();
                boolean pagado=registro.getFirst().get("id_venta")!=null;
                if(accion.equals("cancelar")){
                    exigir(!pagado,"Un pedido pagado requiere devolución");
                    repositorio.cancelarDespacho(despacho);
                }else{
                    exigir(pagado,"Cobra el pedido antes de entregarlo");
                    exigir(!repositorio.asignacionesVigentes(despacho).isEmpty(),"El pedido ya fue devuelto");
                    exigir(!pendiente(despacho,sesion),"Hay piezas en preparación o pendientes de conteo");
                    repositorio.entregarDespacho(despacho);
                }
            }
            default -> throw ausente();
        }
        if(accion.equals("reserva"))repositorio.actualizarDetalle("Reserva #"+despacho,op);
        if(despacho!=null)repositorio.vincularDespacho(despacho,op);
        eventos.notificarDespuesDeCommit(sucursal,accion);
        return new Resultado(op,despacho);
    }

    public static String texto(String valor,int max){
        if(valor==null)return "";
        validar(valor.length()<=max && valor.chars().noneMatch(Character::isISOControl),"Texto inválido o demasiado largo");
        return valor.trim();
    }
    private static void cantidad(BigDecimal valor,boolean cero){
        validar(valor!=null && valor.signum()>=(cero?0:1) && valor.stripTrailingZeros().scale()<=0
                && valor.compareTo(new BigDecimal("999999999999"))<=0,"Indica una cantidad entera de piezas");
    }
    private void articulo(Long sucursal,Long producto){
        if(!Boolean.TRUE.equals(repositorio.articuloDisponible(sucursal,producto)))throw ausente();
    }
    private List<Pieza> validarPiezas(Long sucursal,List<Pieza> lineas){
        validar(lineas!=null&&!lineas.isEmpty(),"Agrega al menos una pieza");
        var salida=new ArrayList<Pieza>();
        Set<String> claves=new HashSet<>();
        for(Pieza p:lineas){
            validar(p!=null,"Pieza inválida");
            articulo(sucursal,p.idProducto());
            cantidad(p.cantidad(),false);
            String tamano=texto(p.tamano(),60);
            validar(claves.add(p.idProducto()+"|"+tamano),"Agrupa las piezas del mismo tipo y tamaño");
            salida.add(new Pieza(p.idProducto(),tamano,p.cantidad()));
        }
        return salida;
    }
    static Map<Long,BigDecimal> totales(List<Pieza> piezas){
        Map<Long,BigDecimal> suma=new TreeMap<>();
        for(Pieza p:piezas)suma.merge(p.idProducto(),p.cantidad().stripTrailingZeros(),BigDecimal::add);
        suma.replaceAll((k,v)->v.stripTrailingZeros());
        return suma;
    }

    private void despiece(JwtUser actor,Long sucursal,Long op,Operacion r,boolean plantilla){
        articulo(sucursal,r.idProducto());
        var piezas=validarPiezas(sucursal,r.piezas());
        validar(piezas.stream().allMatch(p->!p.idProducto().equals(r.idProducto())&&p.tamano().isEmpty()),
                "Usa artículos de salida distintos del pollo entero");
        if(plantilla){
            String nombre=texto(r.nombre(),80);
            validar(!nombre.isBlank(),"Nombra la plantilla");
            Long id=repositorio.guardarPlantilla(sucursal,nombre,r.idProducto());
            repositorio.limpiarRendimientos(id);
            for(Pieza p:piezas)repositorio.agregarRendimiento(id,p.idProducto(),p.cantidad());
        }else{
            cantidad(r.cantidad(),false);
            String ref="Despiece #"+op;
            inventario.prepararPiezas(actor,sucursal,r.idProducto(),new InventarioDto.OperacionSolicitud(
                    r.cantidad(),ref,"Pollos enteros","despiece-origen-"+op));
            for(Pieza p:piezas)inventario.registrarEntrada(actor,sucursal,p.idProducto(),new InventarioDto.LoteSolicitud(
                    p.cantidad(),null,null,ref,"despiece-"+op+"-"+p.idProducto()),false);
        }
    }

    private void configurar(Long sucursal,Operacion r){
        if(repositorio.varianteDisponible(sucursal,r.idVarianteProducto()).isEmpty())throw ausente();
        exigir(!Boolean.TRUE.equals(repositorio.tieneComposicionActiva(r.idVarianteProducto())),"Hay pedidos activos con esta variante");
        validar(r.piezas()!=null,"Falta la composición");
        repositorio.limpiarComposicion(r.idVarianteProducto());
        if(!r.piezas().isEmpty())for(Pieza p:validarPiezas(sucursal,r.piezas()))
            repositorio.agregarComponente(r.idVarianteProducto(),p.idProducto(),p.tamano(),p.cantidad());
    }

    private void contar(Long sucursal,Long sesion,Long op,Operacion r){
        cantidad(r.cantidad(),true);
        validar(!texto(r.motivo(),240).isBlank()&&r.esperado()!=null,"Indica motivo y saldo esperado");
        var saldo=repositorio.saldo(sucursal,r.idPieza());
        if(saldo.isEmpty())throw ausente();
        var fila=saldo.getFirst();
        var comprometidas=(BigDecimal)fila.get("reservadas");
        var esperado=comprometidas.add((BigDecimal)fila.get("libres"));
        exigir(esperado.compareTo(r.esperado())==0,"El saldo cambió. Actualiza el conteo");
        exigir(r.cantidad().compareTo(comprometidas)>=0,"Resuelve primero las reservas afectadas");
        repositorio.registrarAjuste(op,r.idPieza(),esperado,r.cantidad(),r.motivo(),sesion);
    }

    public List<Pieza> componentes(Long sucursal,Long variante){
        return repositorio.componentes(sucursal,variante);
    }

    private boolean pendiente(Long despacho,Long sesion){
        return Boolean.TRUE.equals(repositorio.pendiente(despacho,sesion));
    }

    // El llamador ya mantiene el bloqueo de la caja de origen durante toda la transacción.
    public void despachar(JwtUser actor,Long sucursal,Long sesion,Long venta,Long consumo,String nombre,
            String canal,boolean llevar,List<Pieza> piezas,Long reserva,boolean confirmado){
        if(piezas.isEmpty() && reserva==null)return;
        autorizar(actor,sucursal,"cocina.despachar");
        exigir(!piezas.isEmpty(),"Selecciona los productos de la reserva");
        asignar(sucursal,sesion,venta,consumo,nombre,canal,llevar,piezas,reserva,confirmado);
        eventos.notificarDespuesDeCommit(sucursal,"despacho");
    }

    private Long asignar(Long sucursal,Long sesion,Long venta,Long consumo,String nombre,String canal,
                         boolean llevar,List<Pieza> piezas,Long reserva,boolean confirmado){
        boolean sinPago=venta==null && consumo==null;
        if(reserva!=null){
            var anterior=repositorio.reservaVigente(reserva,sucursal,sesion);
            if(anterior.isEmpty())throw ausente();
            exigir(canal.equals(anterior.getFirst().get("canal")) && Boolean.valueOf(llevar).equals(anterior.getFirst().get("para_llevar")),
                    "El canal debe coincidir con la reserva");
            var retenidas=repositorio.piezasReservadas(reserva);
            exigir(totales(retenidas).equals(totales(piezas)),"Las piezas del pedido no coinciden con la reserva");
            for(Pieza p:retenidas)if(!p.tamano().isEmpty()){
                exigir(sumarTamano(piezas,p).compareTo(sumarTamano(retenidas,p))>=0,"Respeta el tamaño reservado");
            }
            repositorio.cancelarDespacho(reserva);
        }
        Long id=repositorio.crearDespacho(sucursal,sesion,venta,consumo,texto(nombre,60),canal,llevar,reserva);
        // Primero las tallas específicas. Las reservas genéricas usan primero las piezas sin clasificar.
        for(Pieza p:piezas.stream().sorted(Comparator.comparing(x->x.tamano().isEmpty())).toList()){
            cantidad(p.cantidad(),false);
            BigDecimal falta=p.cantidad();
            var candidatas=repositorio.candidatas(sucursal,p.idProducto(),sesion,p.tamano(),consumo==null,sinPago||confirmado);
            for(var fila:candidatas){
                BigDecimal tomar=falta.min((BigDecimal)fila.get("libres"));
                repositorio.asignarPieza(id,(Long)fila.get("id_pieza"),p.tamano(),tomar,p.idPedidoLinea());
                falta=falta.subtract(tomar);
                if(falta.signum()==0)break;
            }
            exigir(falta.signum()==0,consumo!=null?"No hay suficientes piezas listas":
                    "Faltan piezas disponibles o la confirmación del tamaño de cocina");
        }
        if(consumo!=null)repositorio.entregarDespacho(id);
        return id;
    }

    public boolean usaCocina(Long venta,Long linea){
        return Boolean.TRUE.equals(repositorio.usaCocina(venta,linea));
    }

    // Una devolución antes de la entrega libera solo las piezas de las líneas devueltas.
    public void liberarDevueltas(Long sucursal,Long venta,Long linea,Long devolucion,BigDecimal cantidad,BigDecimal vendidas){
        if(!usaCocina(venta,linea))return;
        cantidad(cantidad,false);
        var grupos=repositorio.gruposPorLinea(sucursal,venta,linea);
        for(var g:grupos){
            BigDecimal faltan=((BigDecimal)g.get("total")).multiply(cantidad).divide(vendidas,0,java.math.RoundingMode.UNNECESSARY);
            var filas=repositorio.asignacionesPorLinea(linea,(Long)g.get("id_producto"),(String)g.get("tamano"));
            for(var f:filas){
                BigDecimal liberar=faltan.min((BigDecimal)f.get("cantidad"));
                repositorio.liberarAsignacion((Long)f.get("id_asignacion_cocina"),devolucion,liberar);
                faltan=faltan.subtract(liberar);
                if(faltan.signum()==0)break;
            }
            exigir(faltan.signum()==0,"No se pudo conciliar la devolución con cocina");
        }
        eventos.notificarDespuesDeCommit(sucursal,"devolucion");
    }

    private static BigDecimal sumarTamano(List<Pieza> piezas,Pieza referencia){
        return piezas.stream().filter(p->p.idProducto().equals(referencia.idProducto())&&p.tamano().equals(referencia.tamano()))
                .map(Pieza::cantidad).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
}
