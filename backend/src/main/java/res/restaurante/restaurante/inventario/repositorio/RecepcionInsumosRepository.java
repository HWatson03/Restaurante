package res.restaurante.restaurante.inventario.repositorio;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RecepcionInsumosRepository {
    private static final String CON_OBSERVACIONES = """
            EXISTS (SELECT 1 FROM detalles_recepcion_insumos d
                    WHERE d.id_recepcion_insumos = r.id_recepcion_insumos
                      AND (d.cantidad_observada > 0 OR d.motivo IS NOT NULL))
            """;

    private static final String LEER_RECEPCIONES = """
            WITH seleccion AS (%s)
            SELECT r.id_recepcion_insumos, r.fecha_recepcion, r.recibido_por, r.id_detalle_origen,
                   r.cantidad_origen, d.id_detalle_recepcion_insumos, d.id_producto, d.nombre_producto,
                   d.tamano, d.cantidad_recibida, d.cantidad_observada,
                   d.cantidad_recibida - d.cantidad_observada AS cantidad_apta, d.motivo,
                   p.tipo = 'INSUMO' AND u.tipo = 'UNIDAD' AS despiezable
            FROM seleccion r
            LEFT JOIN detalles_recepcion_insumos d USING (id_recepcion_insumos)
            LEFT JOIN productos_catalogo p USING (id_producto)
            LEFT JOIN unidades_medida u ON u.id_unidad_medida = p.id_unidad_base
            ORDER BY r.id_recepcion_insumos DESC, d.id_detalle_recepcion_insumos
            """;

    private final NamedParameterJdbcTemplate consultas;

    public RecepcionInsumosRepository(NamedParameterJdbcTemplate consultas) {
        this.consultas = consultas;
    }

    public Optional<Long> insertarRecepcion(Long sucursal, Long idUsuario, String recibidoPor, String clave,
            Long idDetalleOrigen, BigDecimal cantidadOrigen) {
        var parametros = new MapSqlParameterSource("sucursal", sucursal)
                .addValue("usuario", idUsuario).addValue("recibidoPor", recibidoPor).addValue("clave", clave)
                .addValue("detalleOrigen", idDetalleOrigen).addValue("cantidadOrigen", cantidadOrigen);
        return consultas.queryForList("""
                INSERT INTO recepciones_insumos
                    (id_sucursal, id_usuario, recibido_por, clave_idempotencia, id_detalle_origen, cantidad_origen)
                VALUES (:sucursal, :usuario, :recibidoPor, :clave, :detalleOrigen, :cantidadOrigen)
                ON CONFLICT (id_sucursal, id_usuario, clave_idempotencia) DO NOTHING
                RETURNING id_recepcion_insumos
                """, parametros, Long.class).stream().findFirst();
    }

    public void insertarDetalle(Long idRecepcion, Long idProducto, Long idMovimiento, String nombre,
            String tamano, BigDecimal recibida, BigDecimal observada, String motivo) {
        consultas.update("""
                INSERT INTO detalles_recepcion_insumos
                    (id_recepcion_insumos, id_producto, id_movimiento_inventario, nombre_producto,
                     tamano, cantidad_recibida, cantidad_observada, motivo)
                VALUES (:recepcion, :producto, :movimiento, :nombre, :tamano, :recibida, :observada, :motivo)
                """, new MapSqlParameterSource("recepcion", idRecepcion).addValue("producto", idProducto)
                .addValue("movimiento", idMovimiento).addValue("nombre", nombre).addValue("tamano", tamano)
                .addValue("recibida", recibida).addValue("observada", observada).addValue("motivo", motivo));
    }

    public Optional<RecepcionLeida> buscarPorClave(Long sucursal, Long idUsuario, String clave) {
        return leerRecepciones("""
                SELECT * FROM recepciones_insumos
                WHERE id_sucursal = :sucursal AND id_usuario = :usuario AND clave_idempotencia = :clave
                """, new MapSqlParameterSource("sucursal", sucursal).addValue("usuario", idUsuario)
                .addValue("clave", clave)).stream().findFirst();
    }

    public Optional<RecepcionLeida> buscarPorId(Long sucursal, Long idRecepcion) {
        return leerRecepciones("""
                SELECT * FROM recepciones_insumos
                WHERE id_sucursal = :sucursal AND id_recepcion_insumos = :recepcion
                """, new MapSqlParameterSource("sucursal", sucursal).addValue("recepcion", idRecepcion))
                .stream().findFirst();
    }

    public Optional<Origen> buscarOrigen(Long sucursal, Long idDetalle) {
        return consultas.query("""
                SELECT d.id_producto, m.id_lote_inventario
                FROM detalles_recepcion_insumos d JOIN recepciones_insumos r USING (id_recepcion_insumos)
                LEFT JOIN movimientos_inventario m USING (id_movimiento_inventario)
                WHERE r.id_sucursal = :sucursal AND d.id_detalle_recepcion_insumos = :detalle
                """, Map.of("sucursal", sucursal, "detalle", idDetalle), (rs, fila) ->
                new Origen(rs.getLong("id_producto"), rs.getObject("id_lote_inventario", Long.class)))
                .stream().findFirst();
    }

    public List<RecepcionLeida> listar(Long sucursal, Criterios filtros, int limite, long inicio) {
        return leerRecepciones("SELECT r.* FROM recepciones_insumos r " + condicionesHistorial(filtros, null)
                + " ORDER BY r.id_recepcion_insumos DESC LIMIT :limite OFFSET :inicio",
                parametrosHistorial(sucursal, filtros).addValue("limite", limite).addValue("inicio", inicio));
    }

    public Opciones opcionesFiltros(Long sucursal, Criterios filtros) {
        return consultas.queryForObject("""
                SELECT ARRAY(
                    SELECT DISTINCT articulo.nombre_producto
                    FROM recepciones_insumos r JOIN detalles_recepcion_insumos articulo USING (id_recepcion_insumos)
                    %s ORDER BY 1
                ) AS articulos,
                ARRAY(
                    SELECT DISTINCT r.recibido_por FROM recepciones_insumos r
                    %s ORDER BY 1
                ) AS responsables,
                ARRAY(
                    SELECT DISTINCT %s FROM recepciones_insumos r
                    %s ORDER BY 1
                ) AS observaciones
                """.formatted(condicionesHistorial(filtros, ColumnaFiltro.ARTICULOS),
                condicionesHistorial(filtros, ColumnaFiltro.RESPONSABLES), CON_OBSERVACIONES,
                condicionesHistorial(filtros, ColumnaFiltro.OBSERVACIONES)), parametrosHistorial(sucursal, filtros),
                (rs, fila) -> new Opciones(List.of((String[]) rs.getArray("articulos").getArray()),
                        List.of((String[]) rs.getArray("responsables").getArray()),
                        List.of((Boolean[]) rs.getArray("observaciones").getArray())));
    }

    private List<RecepcionLeida> leerRecepciones(String seleccion, MapSqlParameterSource parametros) {
        return consultas.query(LEER_RECEPCIONES.formatted(seleccion), parametros, rs -> {
            var recepciones = new LinkedHashMap<Long, RecepcionLeida>();
            while (rs.next()) {
                Long idRecepcion = rs.getLong("id_recepcion_insumos");
                var recepcion = recepciones.get(idRecepcion);
                if (recepcion == null) {
                    recepcion = new RecepcionLeida(idRecepcion, rs.getTimestamp("fecha_recepcion").toInstant(),
                            rs.getString("recibido_por"), rs.getObject("id_detalle_origen", Long.class),
                            rs.getBigDecimal("cantidad_origen"), new ArrayList<>());
                    recepciones.put(idRecepcion, recepcion);
                }
                Long idDetalle = rs.getObject("id_detalle_recepcion_insumos", Long.class);
                if (idDetalle != null) recepcion.detalles().add(leerDetalle(rs, idDetalle));
            }
            return List.copyOf(recepciones.values());
        });
    }

    private static DetalleLeido leerDetalle(ResultSet rs, Long idDetalle) throws SQLException {
        return new DetalleLeido(idDetalle, rs.getLong("id_producto"), rs.getString("nombre_producto"),
                rs.getString("tamano"), rs.getBigDecimal("cantidad_recibida"), rs.getBigDecimal("cantidad_observada"),
                rs.getBigDecimal("cantidad_apta"), rs.getString("motivo"), rs.getBoolean("despiezable"));
    }

    private static MapSqlParameterSource parametrosHistorial(Long sucursal, Criterios filtros) {
        var parametros = new MapSqlParameterSource("sucursal", sucursal)
                .addValue("articulos", filtros.articulos()).addValue("responsables", filtros.responsables())
                .addValue("observada", filtros.observada());
        if (filtros.busqueda() != null) {
            parametros.addValue("texto", "%" + filtros.busqueda().replace("!", "!!").replace("%", "!%")
                    .replace("_", "!_") + "%");
        }
        return parametros;
    }

    private static String condicionesHistorial(Criterios filtros, ColumnaFiltro omitir) {
        var where = new StringBuilder("WHERE r.id_sucursal = :sucursal");
        if (filtros.busqueda() != null) {
            where.append(' ').append("""
                    AND (r.recibido_por ILIKE :texto ESCAPE '!' OR EXISTS (
                        SELECT 1 FROM detalles_recepcion_insumos d
                        WHERE d.id_recepcion_insumos = r.id_recepcion_insumos
                          AND (concat_ws(' ', d.nombre_producto, d.tamano) ILIKE :texto ESCAPE '!'
                               OR d.motivo ILIKE :texto ESCAPE '!')))
                    """);
        }
        if (omitir != ColumnaFiltro.ARTICULOS && !filtros.articulos().isEmpty()) {
            where.append(' ').append("""
                    AND EXISTS (SELECT 1 FROM detalles_recepcion_insumos d
                                 WHERE d.id_recepcion_insumos = r.id_recepcion_insumos
                                   AND d.nombre_producto IN (:articulos))
                    """);
        }
        if (omitir != ColumnaFiltro.RESPONSABLES && !filtros.responsables().isEmpty()) {
            where.append(" AND r.recibido_por IN (:responsables)");
        }
        if (omitir != ColumnaFiltro.OBSERVACIONES && filtros.observada() != null) {
            where.append(" AND (").append(CON_OBSERVACIONES).append(") = :observada");
        }
        return where.toString();
    }

    public record Criterios(String busqueda, List<String> articulos, List<String> responsables, Boolean observada) { }
    public record Opciones(List<String> articulos, List<String> responsables, List<Boolean> observaciones) { }
    public record Origen(Long idProducto, Long idLote) { }
    public record RecepcionLeida(Long idRecepcion, Instant fecha, String recibidoPor, Long idDetalleOrigen,
            BigDecimal cantidadOrigen, List<DetalleLeido> detalles) { }
    public record DetalleLeido(Long idDetalle, Long idProducto, String nombreProducto, String tamano, BigDecimal recibida,
            BigDecimal observada, BigDecimal apta, String motivo, boolean despiezable) { }
    private enum ColumnaFiltro { ARTICULOS, RESPONSABLES, OBSERVACIONES }
}
