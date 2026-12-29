package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.config.api.IdempotenciaApi;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.repositorio.RecepcionInsumosRepository;
import res.restaurante.restaurante.inventario.repositorio.RecepcionInsumosRepository.Criterios;
import res.restaurante.restaurante.inventario.repositorio.RecepcionInsumosRepository.Origen;
import res.restaurante.restaurante.inventario.repositorio.RecepcionInsumosRepository.RecepcionLeida;

@Service
public class RecepcionInsumosService {
    private static final int TAMANO_PAGINA = 20;
    private final InventarioService inventario;
    private final RecepcionInsumosRepository recepciones;

    public RecepcionInsumosService(InventarioService inventario, RecepcionInsumosRepository recepciones) {
        this.inventario = inventario;
        this.recepciones = recepciones;
    }

    @Transactional
    public Recepcion registrar(JwtUser actor, Long sucursal, Solicitud solicitud, String clave) {
        inventario.autorizar(actor, sucursal, "inventario.entradas");
        boolean despiece = solicitud.idDetalleOrigen() != null;
        if (despiece) inventario.autorizar(actor, sucursal, "cocina.preparar");
        if (despiece != (solicitud.cantidadOrigen() != null)
                || (despiece && solicitud.cantidadOrigen().signum() <= 0)) {
            throw invalido("Indica la recepción y la cantidad de origen para el despiece");
        }
        try {
            clave = IdempotenciaApi.validar(clave);
        } catch (IllegalArgumentException e) {
            throw invalido(e.getMessage());
        }
        List<Linea> lineas = solicitud.lineas().stream().map(this::normalizar).toList();
        Origen origen = despiece ? recepciones.buscarOrigen(sucursal, solicitud.idDetalleOrigen())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La recepción de origen no existe"))
                : null;
        var idNuevo = recepciones.insertarRecepcion(sucursal, actor.userId(), actor.subject(), clave,
                solicitud.idDetalleOrigen(), solicitud.cantidadOrigen());
        if (idNuevo.isEmpty()) {
            Recepcion recepcion = recepciones.buscarPorClave(sucursal, actor.userId(), clave)
                    .map(RecepcionInsumosService::respuesta).orElseThrow();
            if (!Objects.equals(recepcion.idDetalleOrigen(), solicitud.idDetalleOrigen())
                    || !Objects.equals(cantidad(recepcion.cantidadOrigen()), cantidad(solicitud.cantidadOrigen()))
                    || !recepcion.detalles().stream().map(this::linea).toList().equals(lineas)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La Idempotency-Key ya se usó con otro contenido");
            }
            return recepcion;
        }

        Long idRecepcion = idNuevo.orElseThrow();
        String referencia = (despiece ? "Despiece #" : "Recepción #") + idRecepcion;
        List<Long> articulos = new ArrayList<>(lineas.stream().map(Linea::idProducto).toList());
        if (origen != null) articulos.add(origen.idProducto());
        inventario.bloquearArticulosRecepcion(sucursal, articulos);
        if (origen != null) {
            if (origen.idLote() == null) throw invalido("El artículo de origen no tiene unidades aptas");
            inventario.validarArticuloRecepcion(sucursal, origen.idProducto(), solicitud.cantidadOrigen(),
                    BigDecimal.ZERO, true);
            inventario.prepararDesdeRecepcion(sucursal, origen.idProducto(), origen.idLote(),
                    new InventarioDto.OperacionSolicitud(solicitud.cantidadOrigen(), referencia, "Despiece",
                            "recepcion-insumos-" + idRecepcion + "-origen"));
        }

        for (int indice = 0; indice < lineas.size(); indice++) {
            Linea linea = lineas.get(indice);
            if (origen != null && origen.idProducto().equals(linea.idProducto())) {
                throw invalido("Las piezas obtenidas deben ser artículos distintos del insumo de origen");
            }
            String nombre = inventario.validarArticuloRecepcion(sucursal, linea.idProducto(),
                    linea.recibida(), linea.observada(), despiece);
            BigDecimal apta = linea.recibida().subtract(linea.observada());
            Long movimiento = null;
            if (apta.signum() > 0) {
                movimiento = inventario.registrarEntrada(actor, sucursal, linea.idProducto(),
                        new InventarioDto.LoteSolicitud(apta, null, null, referencia,
                                "recepcion-insumos-" + idRecepcion + "-" + indice), false).idMovimientoInventario();
            }
            recepciones.insertarDetalle(idRecepcion, linea.idProducto(), movimiento, nombre, linea.tamano(),
                    linea.recibida(), linea.observada(), linea.motivo());
        }
        return recepciones.buscarPorId(sucursal, idRecepcion).map(RecepcionInsumosService::respuesta).orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<Recepcion> listar(JwtUser actor, Long sucursal, int pagina) {
        return listar(actor, sucursal, pagina, new Filtros(null, List.of(), List.of(), null));
    }

    @Transactional(readOnly = true)
    public List<Recepcion> listar(JwtUser actor, Long sucursal, int pagina, Filtros filtros) {
        inventario.autorizar(actor, sucursal, "inventario.consultar");
        if (pagina < 0) throw invalido("Página inválida");
        return recepciones.listar(sucursal, criterios(filtros), TAMANO_PAGINA, (long) pagina * TAMANO_PAGINA)
                .stream().map(RecepcionInsumosService::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public OpcionesFiltros opcionesFiltros(JwtUser actor, Long sucursal, Filtros filtros) {
        inventario.autorizar(actor, sucursal, "inventario.consultar");
        var opciones = recepciones.opcionesFiltros(sucursal, criterios(filtros));
        return new OpcionesFiltros(opciones.articulos(), opciones.responsables(), opciones.observaciones());
    }

    private static Criterios criterios(Filtros filtros) {
        String texto = limpiar(filtros.busqueda());
        if (texto != null && texto.length() > 160) throw invalido("La búsqueda admite hasta 160 caracteres");
        return new Criterios(texto, filtros.articulos(), filtros.responsables(), filtros.observada());
    }

    private static Recepcion respuesta(RecepcionLeida recepcion) {
        return new Recepcion(recepcion.idRecepcion(), recepcion.fecha(), recepcion.recibidoPor(),
                recepcion.idDetalleOrigen(), recepcion.cantidadOrigen(), recepcion.detalles().stream()
                        .map(d -> new Detalle(d.idDetalle(), d.idProducto(), d.nombreProducto(), d.tamano(),
                                d.recibida(), d.observada(), d.apta(), d.motivo(), d.despiezable()))
                        .toList());
    }

    private Linea normalizar(Linea linea) {
        BigDecimal recibida = cantidad(linea.recibida());
        BigDecimal observada = linea.observada() == null ? BigDecimal.ZERO : cantidad(linea.observada());
        String motivo = limpiar(linea.motivo());
        if (observada.signum() < 0 || observada.compareTo(recibida) > 0
                || (observada.signum() > 0 && motivo == null)) {
            throw invalido("Indica una cantidad observada válida y su motivo");
        }
        return new Linea(linea.idProducto(), limpiar(linea.tamano()), recibida, observada, motivo);
    }

    private Linea linea(Detalle detalle) {
        return normalizar(new Linea(detalle.idProducto(), detalle.tamano(), detalle.recibida(),
                detalle.observada(), detalle.motivo()));
    }

    private static BigDecimal cantidad(BigDecimal valor) {
        return valor == null ? null : valor.stripTrailingZeros();
    }

    private static String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }

    public record Solicitud(Long idDetalleOrigen, BigDecimal cantidadOrigen, List<Linea> lineas) { }
    public record Linea(Long idProducto, String tamano, BigDecimal recibida, BigDecimal observada, String motivo) { }
    public record Detalle(Long idDetalle, Long idProducto, String nombreProducto, String tamano,
            BigDecimal recibida, BigDecimal observada, BigDecimal apta, String motivo, boolean despiezable) { }
    public record Recepcion(Long idRecepcion, Instant fecha, String recibidoPor, Long idDetalleOrigen,
            BigDecimal cantidadOrigen, List<Detalle> detalles) { }
    public record Filtros(String busqueda, List<String> articulos, List<String> responsables, Boolean observada) { }
    public record OpcionesFiltros(List<String> articulos, List<String> responsables, List<Boolean> observaciones) { }
}
