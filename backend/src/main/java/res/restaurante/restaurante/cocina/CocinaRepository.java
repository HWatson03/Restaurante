package res.restaurante.restaurante.cocina;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import static res.restaurante.restaurante.cocina.CocinaDto.*;

@Repository
class CocinaRepository {
    private final JdbcTemplate db;
    CocinaRepository(JdbcTemplate db){this.db=db;}

    Estado estado(Long sucursal,boolean informes,boolean configurar){
        var existencias=db.queryForList("""
            SELECT d.*,p.nombre,s.estado='CERRADA' AND NOT EXISTS (
                SELECT 1 FROM ajustes_cocina a JOIN sesiones_caja actual USING(id_sesion_caja)
                WHERE a.id_pieza=d.id_pieza AND actual.estado='ABIERTA') AS revisar
            FROM disponibilidad_cocina d JOIN productos_catalogo p USING(id_producto)
            JOIN sesiones_caja s ON s.id_sesion_caja=d.id_sesion_caja
            WHERE d.id_sucursal=? AND (d.libres>0 OR d.reservadas>0)
            ORDER BY d.id_tanda,d.id_pieza
            """,sucursal);
        var pendientes=db.queryForList("""
            SELECT d.id_despacho,d.nombre_referencia,d.para_llevar,d.canal,d.id_venta,v.numero_orden,
                   a.id_producto,p.nombre,a.tamano,a.cantidad,a.lista,a.id_tanda,d.creado
            FROM despachos_cocina d JOIN (
              SELECT x.id_despacho,b.id_producto,x.tamano,x.cantidad,b.lista,b.id_tanda
              FROM asignaciones_vigentes_cocina x JOIN disponibilidad_cocina b USING(id_pieza)
            ) a USING(id_despacho) JOIN productos_catalogo p USING(id_producto)
            LEFT JOIN ventas v ON v.id_venta=d.id_venta
            WHERE d.id_sucursal=? AND d.cancelado IS NULL AND d.entregado IS NULL
            ORDER BY d.id_despacho,a.id_producto
            """,sucursal);
        var composicion=db.queryForList("""
            SELECT c.*,p.nombre FROM composicion_cocina c JOIN productos_catalogo p USING(id_producto)
            WHERE p.id_sucursal=? ORDER BY c.id_variante_producto,p.nombre
            """,sucursal);
        List<Map<String,Object>> plantillas=configurar?db.queryForList("""
            SELECT t.nombre,t.id_producto AS origen,r.id_producto,r.cantidad
            FROM plantillas_despiece t JOIN rendimientos_despiece r USING(id_plantilla_despiece)
            WHERE t.id_sucursal=? ORDER BY t.nombre,r.id_producto
            """,sucursal):List.of();
        List<Map<String,Object>> movimientos=informes?db.queryForList("""
            SELECT o.tipo,o.fecha_creacion,o.id_usuario,o.detalle,a.esperado,a.contado,a.motivo,p.nombre
            FROM operaciones_cocina o LEFT JOIN ajustes_cocina a USING(id_operacion_cocina)
            LEFT JOIN piezas_cocina b USING(id_pieza) LEFT JOIN productos_catalogo p USING(id_producto)
            WHERE o.id_sucursal=? ORDER BY o.id_operacion_cocina DESC LIMIT 100
            """,sucursal):List.of();
        List<Map<String,Object>> consumos=informes?db.queryForList("""
            SELECT c.tipo,p.nombre,c.beneficiario,sum(c.cantidad) cantidad FROM consumos_internos c
            JOIN productos_catalogo p USING(id_producto) JOIN sesiones_caja s ON s.id_sesion_caja=c.id_sesion_caja
            WHERE c.id_sucursal=? AND s.estado='ABIERTA' GROUP BY c.tipo,p.nombre,c.beneficiario
            ORDER BY c.tipo,p.nombre
            """,sucursal):List.of();
        var articulos=db.queryForList("""
            SELECT p.id_producto FROM productos_catalogo p JOIN unidades_medida u ON u.id_unidad_medida=p.id_unidad_base
            WHERE p.id_sucursal=? AND p.tipo='INSUMO' AND p.activo AND NOT p.archivado AND u.tipo='UNIDAD'
            """,Long.class,sucursal);
        return new Estado(articulos,existencias,pendientes,composicion,plantillas,movimientos,consumos);
    }

    List<Pieza> componentes(Long sucursal,Long variante){
        return db.query("""
            SELECT c.id_producto,c.tamano,c.cantidad FROM composicion_cocina c
            JOIN productos_catalogo p USING(id_producto) WHERE p.id_sucursal=? AND c.id_variante_producto=?
            ORDER BY c.id_producto,c.tamano
            """,(rs,n)->new Pieza(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3)),sucursal,variante);
    }

    record OperacionAnterior(String huella, Resultado resultado) {}

    Boolean sesionAbierta(Long sesion, Long sucursal){
        return db.queryForObject("SELECT estado='ABIERTA' FROM sesiones_caja WHERE id_sesion_caja=? AND id_sucursal=? FOR UPDATE", Boolean.class, sesion, sucursal);
    }

    List<OperacionAnterior> operacionAnterior(Long sucursal, String clave){
        return db.query("SELECT id_operacion_cocina,id_despacho,huella FROM operaciones_cocina WHERE id_sucursal=? AND clave_idempotencia=?", (rs,n) -> new OperacionAnterior(rs.getString(3), new Resultado(rs.getLong(1),rs.getObject(2,Long.class))), sucursal, clave);
    }

    Long registrarOperacion(Long sucursal, Long usuario, String accion, String clave, String hash, String detalle){
        return db.queryForObject("""
            INSERT INTO operaciones_cocina(id_sucursal,id_usuario,tipo,clave_idempotencia,huella,detalle)
            VALUES(?,?,?,?,?,?) RETURNING id_operacion_cocina
            """, Long.class, sucursal, usuario, accion, clave, hash, detalle);
    }

    Long crearTanda(Long sucursal, Long operacion, Long sesion, Integer minutos, boolean ingreso){
        return db.queryForObject("""
                    INSERT INTO tandas_cocina(id_sucursal,id_operacion_cocina,id_sesion_caja,estimada,lista)
                    VALUES(?,?,?,now()+cast(? AS integer)*interval '1 minute',CASE WHEN ? THEN now() END) RETURNING id_tanda
                    """, Long.class, sucursal, operacion, sesion, minutos, ingreso);
    }

    int actualizarDetalle(String detalle, Long operacion){
        return db.update("UPDATE operaciones_cocina SET detalle=? WHERE id_operacion_cocina=?", detalle, operacion);
    }

    int agregarPieza(Long tanda, Long producto, String tamano, BigDecimal cantidad){
        return db.update("INSERT INTO piezas_cocina(id_tanda,id_producto,tamano,cantidad) VALUES(?,?,?,?)", tanda, producto, tamano, cantidad);
    }

    int marcarLista(Long sucursal, Long tanda){
        return db.update("UPDATE tandas_cocina SET lista=now() WHERE id_sucursal=? AND id_tanda=? AND lista IS NULL", sucursal, tanda);
    }

    List<Map<String,Object>> piezasParaClasificar(Long sucursal, Long pieza, Long sesion){
        return db.queryForList("""
                    SELECT id_producto,id_tanda,libres FROM disponibilidad_cocina d
                    WHERE id_sucursal=? AND id_pieza=? AND tamano=''
                    AND (id_sesion_caja=? OR EXISTS(SELECT 1 FROM ajustes_cocina j WHERE j.id_pieza=d.id_pieza AND j.id_sesion_caja=?))
                    """, sucursal, pieza, sesion, sesion);
    }

    int registrarAjuste(Long operacion, Long pieza, BigDecimal esperado, BigDecimal contado, String motivo, Long sesion){
        return db.update("INSERT INTO ajustes_cocina(id_operacion_cocina,id_pieza,esperado,contado,motivo,id_sesion_caja) VALUES(?,?,?,?,?,?)", operacion, pieza, esperado, contado, motivo, sesion);
    }

    Long crearPieza(Long tanda, Long producto, String tamano, BigDecimal cantidad){
        return db.queryForObject("INSERT INTO piezas_cocina(id_tanda,id_producto,tamano,cantidad) VALUES(?,?,?,?) RETURNING id_pieza", Long.class, tanda, producto, tamano, cantidad);
    }

    List<Map<String,Object>> bloquearDespacho(Long despacho, Long sucursal){
        return db.queryForList("""
                    SELECT id_venta FROM despachos_cocina WHERE id_despacho=? AND id_sucursal=?
                    AND entregado IS NULL AND cancelado IS NULL FOR UPDATE
                    """, despacho, sucursal);
    }

    int cancelarDespacho(Long despacho){
        return db.update("UPDATE despachos_cocina SET cancelado=now() WHERE id_despacho=?", despacho);
    }

    List<Map<String,Object>> asignacionesVigentes(Long despacho){
        return db.queryForList("SELECT 1 FROM asignaciones_vigentes_cocina WHERE id_despacho=?", despacho);
    }

    int entregarDespacho(Long despacho){
        return db.update("UPDATE despachos_cocina SET entregado=now() WHERE id_despacho=?", despacho);
    }

    int vincularDespacho(Long despacho, Long operacion){
        return db.update("UPDATE operaciones_cocina SET id_despacho=? WHERE id_operacion_cocina=?", despacho, operacion);
    }

    Boolean articuloDisponible(Long sucursal, Long producto){
        return db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM productos_catalogo WHERE id_sucursal=? AND id_producto=?
            AND activo AND NOT archivado AND tipo='INSUMO' AND id_unidad_base IN
            (SELECT id_unidad_medida FROM unidades_medida WHERE tipo='UNIDAD'))
            """, Boolean.class, sucursal, producto);
    }

    Long guardarPlantilla(Long sucursal, String nombre, Long producto){
        return db.queryForObject("""
                INSERT INTO plantillas_despiece(id_sucursal,nombre,id_producto) VALUES(?,?,?)
                ON CONFLICT(id_sucursal,nombre) DO UPDATE SET id_producto=excluded.id_producto RETURNING id_plantilla_despiece
                """, Long.class, sucursal, nombre, producto);
    }

    int limpiarRendimientos(Long plantilla){
        return db.update("DELETE FROM rendimientos_despiece WHERE id_plantilla_despiece=?", plantilla);
    }

    int agregarRendimiento(Long plantilla, Long producto, BigDecimal cantidad){
        return db.update("INSERT INTO rendimientos_despiece VALUES(?,?,?)", plantilla, producto, cantidad);
    }

    List<Map<String,Object>> varianteDisponible(Long sucursal, Long variante){
        return db.queryForList("""
            SELECT v.id_variante_producto FROM variantes_producto v JOIN productos_catalogo p USING(id_producto)
            WHERE p.id_sucursal=? AND v.id_variante_producto=? AND v.activa AND p.activo AND p.tipo<>'INSUMO'
            """, sucursal, variante);
    }

    Boolean tieneComposicionActiva(Long variante){
        return db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM pedido_lineas l JOIN pedidos_borrador b USING(id_pedido)
            WHERE l.id_variante_producto=? AND b.estado='BORRADOR' AND b.fecha_expiracion_reserva>now())
            """, Boolean.class, variante);
    }

    int limpiarComposicion(Long variante){
        return db.update("DELETE FROM composicion_cocina WHERE id_variante_producto=?", variante);
    }

    int agregarComponente(Long variante, Long producto, String tamano, BigDecimal cantidad){
        return db.update("INSERT INTO composicion_cocina VALUES(?,?,?,?)", variante, producto, tamano, cantidad);
    }

    List<Map<String,Object>> saldo(Long sucursal, Long pieza){
        return db.queryForList("SELECT libres,reservadas FROM disponibilidad_cocina WHERE id_sucursal=? AND id_pieza=?", sucursal, pieza);
    }

    Boolean pendiente(Long despacho, Long sesion){
        return db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM asignaciones_vigentes_cocina a JOIN disponibilidad_cocina d USING(id_pieza)
            WHERE a.id_despacho=? AND (d.lista IS NULL OR (d.id_sesion_caja<>? AND NOT EXISTS
              (SELECT 1 FROM ajustes_cocina j WHERE j.id_pieza=d.id_pieza AND j.id_sesion_caja=?))))
            """, Boolean.class, despacho, sesion, sesion);
    }

    List<Map<String,Object>> reservaVigente(Long reserva, Long sucursal, Long sesion){
        return db.queryForList("""
                SELECT canal,para_llevar FROM despachos_cocina WHERE id_despacho=? AND id_sucursal=?
                AND id_sesion_caja=? AND id_venta IS NULL AND id_consumo_interno IS NULL
                AND cancelado IS NULL AND entregado IS NULL FOR UPDATE
                """, reserva, sucursal, sesion);
    }

    List<Pieza> piezasReservadas(Long reserva){
        return db.query("""
                SELECT p.id_producto,a.tamano,a.cantidad FROM asignaciones_cocina a
                JOIN piezas_cocina p USING(id_pieza) WHERE a.id_despacho=?
                """, (rs,n)->new Pieza(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3)), reserva);
    }

    Long crearDespacho(Long sucursal, Long sesion, Long venta, Long consumo, String nombre, String canal, boolean llevar, Long reserva){
        return db.queryForObject("""
            INSERT INTO despachos_cocina(id_sucursal,id_sesion_caja,id_venta,id_consumo_interno,nombre_referencia,canal,para_llevar,id_reserva_origen)
            VALUES(?,?,?,?,?,?,?,?) RETURNING id_despacho
            """, Long.class, sucursal, sesion, venta, consumo, nombre, canal, llevar, reserva);
    }

    List<Map<String,Object>> candidatas(Long sucursal, Long producto, Long sesion, String tamano, boolean permitePreparacion, boolean confirmado){
        return db.queryForList("""
                SELECT id_pieza,libres FROM disponibilidad_cocina d
                WHERE id_sucursal=? AND id_producto=? AND libres>0
                AND (id_sesion_caja=? OR EXISTS(SELECT 1 FROM ajustes_cocina j WHERE j.id_pieza=d.id_pieza AND j.id_sesion_caja=?))
                AND (tamano=? OR tamano='' OR ?='')
                AND (lista IS NOT NULL OR (? AND (tamano<>'' OR ?)))
                ORDER BY (lista IS NULL), (tamano<>?),id_pieza
                """, sucursal, producto, sesion, sesion, tamano, tamano, permitePreparacion, confirmado, tamano);
    }

    int asignarPieza(Long despacho, Long pieza, String tamano, BigDecimal cantidad, Long linea){
        return db.update("INSERT INTO asignaciones_cocina(id_despacho,id_pieza,tamano,cantidad,id_pedido_linea) VALUES(?,?,?,?,?)", despacho, pieza, tamano, cantidad, linea);
    }

    Boolean usaCocina(Long venta, Long linea){
        return db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM asignaciones_cocina a JOIN despachos_cocina d USING(id_despacho)
              WHERE d.id_venta=? AND a.id_pedido_linea=?)
            """, Boolean.class, venta, linea);
    }

    List<Map<String,Object>> gruposPorLinea(Long sucursal, Long venta, Long linea){
        return db.queryForList("""
            SELECT p.id_producto,a.tamano,sum(a.cantidad) total
            FROM asignaciones_cocina a JOIN despachos_cocina d USING(id_despacho) JOIN piezas_cocina p USING(id_pieza)
            WHERE d.id_sucursal=? AND d.id_venta=? AND a.id_pedido_linea=? AND d.entregado IS NULL
            GROUP BY p.id_producto,a.tamano
            """, sucursal, venta, linea);
    }

    List<Map<String,Object>> asignacionesPorLinea(Long linea, Long producto, String tamano){
        return db.queryForList("""
                SELECT a.id_asignacion_cocina,a.cantidad FROM asignaciones_vigentes_cocina a JOIN piezas_cocina p USING(id_pieza)
                WHERE a.id_pedido_linea=? AND p.id_producto=? AND a.tamano=? ORDER BY a.id_asignacion_cocina DESC
                """, linea, producto, tamano);
    }

    int liberarAsignacion(Long asignacion, Long devolucion, BigDecimal cantidad){
        return db.update("INSERT INTO liberaciones_cocina(id_asignacion_cocina,id_devolucion_linea,cantidad) VALUES(?,?,?)", asignacion, devolucion, cantidad);
    }
}
