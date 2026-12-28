package res.restaurante.restaurante.cocina;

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
}
