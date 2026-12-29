package res.restaurante.restaurante.reportes.repositorio;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.MovimientoInventario;
import res.restaurante.restaurante.ventas.entidad.ConsumoInterno;
import res.restaurante.restaurante.caja.entidad.Gasto;
import res.restaurante.restaurante.caja.entidad.SesionCaja;

public interface ReporteRepository extends JpaRepository<MovimientoInventario, Long> {
    interface VentaAgregada { LocalDate getFechaOperativa(); Long getIdSesionCaja(); Long getCantidadVentas(); BigDecimal getBruto(); BigDecimal getDevuelto(); BigDecimal getNeto(); BigDecimal getEfectivo(); BigDecimal getQr(); BigDecimal getReembolsado(); }
    interface PagoAgregado { String getMetodo(); BigDecimal getMonto(); }
    interface ConsumoAgregado { Instant getFecha(); Long getIdSesionCaja(); Long getIdProducto(); String getProducto(); String getTipo(); BigDecimal getCantidad(); String getUnidad(); String getReferencia(); }
    interface ConsumoRecetaAgregado { LocalDate getFechaOperativa(); Long getIdSesionCaja(); String getPlato(); String getInsumo(); BigDecimal getCantidad(); String getReferencia(); }
    interface ExistenciaAgregada { Long getIdProducto(); String getProducto(); BigDecimal getInicial(); BigDecimal getEntradas(); BigDecimal getSalidas(); BigDecimal getFinal(); }
    interface CajaAgregada { Long getIdSesionCaja(); Long getIdResponsable(); Instant getApertura(); Instant getCierre(); BigDecimal getFondoInicial(); BigDecimal getEsperado(); BigDecimal getContado(); BigDecimal getDiferencia(); BigDecimal getVentasEfectivo(); BigDecimal getDevoluciones(); BigDecimal getGastos(); BigDecimal getRetiros(); }

    @Query(value="""
        SELECT v.fecha_operativa AS \"fechaOperativa\",v.id_sesion_caja AS \"idSesionCaja\",COUNT(DISTINCT v.id_venta) AS \"cantidadVentas\",
          COALESCE(SUM(v.importe_total),0) AS bruto,COALESCE(SUM(d.importe_total),0) AS devuelto,
          COALESCE(SUM(v.importe_total),0)-COALESCE(SUM(d.importe_total),0) AS neto,
          COALESCE(SUM(p.efectivo),0) AS efectivo,COALESCE(SUM(p.qr),0) AS qr,COALESCE(SUM(d.importe_total),0) AS reembolsado
        FROM ventas v LEFT JOIN (SELECT id_venta,SUM(importe_total) importe_total FROM devoluciones GROUP BY id_venta) d ON d.id_venta=v.id_venta
        LEFT JOIN (SELECT id_venta,SUM(monto) FILTER(WHERE metodo='EFECTIVO') efectivo,SUM(monto) FILTER(WHERE metodo='QR') qr FROM pagos_venta_vigentes GROUP BY id_venta) p ON p.id_venta=v.id_venta
        JOIN sesiones_caja s ON s.id_sesion_caja=v.id_sesion_caja
        WHERE v.id_sucursal=:branch AND v.fecha_operativa BETWEEN :fromDay AND :toDay
          AND (:session IS NULL OR v.id_sesion_caja=:session) AND (:owner IS NULL OR s.id_responsable=:owner)
        GROUP BY v.fecha_operativa,v.id_sesion_caja ORDER BY v.fecha_operativa,v.id_sesion_caja
        """, nativeQuery=true)
    List<VentaAgregada> ventas(@Param("branch") Long branch,@Param("fromDay") LocalDate from,@Param("toDay") LocalDate to,@Param("session") Long session,@Param("owner") Long owner);

    @Query(value="SELECT p.metodo AS metodo,SUM(p.monto) AS monto FROM pagos_venta_vigentes p JOIN ventas v ON v.id_venta=p.id_venta JOIN sesiones_caja s ON s.id_sesion_caja=v.id_sesion_caja WHERE v.id_sucursal=:branch AND v.fecha_operativa BETWEEN :fromDay AND :toDay AND (:session IS NULL OR v.id_sesion_caja=:session) AND (:owner IS NULL OR s.id_responsable=:owner) GROUP BY p.metodo ORDER BY p.metodo",nativeQuery=true)
    List<PagoAgregado> pagos(@Param("branch") Long branch,@Param("fromDay") LocalDate from,@Param("toDay") LocalDate to,@Param("session") Long session,@Param("owner") Long owner);

    @Query(value = """
            SELECT g.*
            FROM gastos g
            JOIN sesiones_caja s ON s.id_sesion_caja = g.id_sesion_caja
            WHERE g.id_sucursal = :branch
              AND g.fecha_creacion >= :from
              AND g.fecha_creacion < :to
              AND (cast(:session as bigint) IS NULL OR g.id_sesion_caja = :session)
              AND (cast(:owner as bigint) IS NULL OR s.id_responsable = :owner)
            ORDER BY g.fecha_creacion
            """, nativeQuery = true)
    List<Gasto> gastos(@Param("branch") Long branch,@Param("from") Instant from,@Param("to") Instant to,@Param("session") Long session,@Param("owner") Long owner);

    @Query(value = """
            SELECT c.*
            FROM consumos_internos c
            JOIN sesiones_caja s ON s.id_sesion_caja = c.id_sesion_caja
            WHERE c.id_sucursal = :branch
              AND c.fecha_consumo >= :from
              AND c.fecha_consumo < :to
              AND (cast(:session as bigint) IS NULL OR c.id_sesion_caja = :session)
              AND (cast(:owner as bigint) IS NULL OR s.id_responsable = :owner)
            ORDER BY c.fecha_consumo
            """, nativeQuery = true)
    List<ConsumoInterno> consumos(@Param("branch") Long branch,@Param("from") Instant from,@Param("to") Instant to,@Param("session") Long session,@Param("owner") Long owner);

    @Query(value="""
        WITH desglose AS (
          SELECT v.fecha_operativa AS fecha_operativa,v.id_sesion_caja AS id_sesion_caja,d.nombre AS plato,i.nombre AS insumo,
            pl.cantidad*c.cantidad AS cantidad,concat('Venta #',v.numero_orden,' / ',coalesce(pl.nombre_variante,'base')) AS referencia
          FROM ventas v JOIN sesiones_caja s ON s.id_sesion_caja=v.id_sesion_caja
          JOIN pedido_lineas pl ON pl.id_pedido=v.id_pedido JOIN componentes_receta c ON c.id_receta_version=pl.id_receta_version
          JOIN productos_catalogo d ON d.id_producto=pl.id_producto JOIN productos_catalogo i ON i.id_producto=c.id_producto_insumo
          WHERE v.id_sucursal=:branch AND v.fecha_operativa BETWEEN :fromDay AND :toDay
            AND (:session IS NULL OR v.id_sesion_caja=:session) AND (:owner IS NULL OR s.id_responsable=:owner)
          UNION ALL
          SELECT (ci.fecha_consumo AT TIME ZONE 'America/La_Paz')::date,ci.id_sesion_caja,d.nombre,i.nombre,
            ci.cantidad*c.cantidad,concat('Consumo interno #',ci.id_consumo_interno)
          FROM consumos_internos ci JOIN sesiones_caja s ON s.id_sesion_caja=ci.id_sesion_caja
          JOIN componentes_receta c ON c.id_receta_version=ci.id_receta_version
          JOIN productos_catalogo d ON d.id_producto=ci.id_producto JOIN productos_catalogo i ON i.id_producto=c.id_producto_insumo
          WHERE ci.id_sucursal=:branch AND (ci.fecha_consumo AT TIME ZONE 'America/La_Paz')::date BETWEEN :fromDay AND :toDay
            AND (:session IS NULL OR ci.id_sesion_caja=:session) AND (:owner IS NULL OR s.id_responsable=:owner)
        )
        SELECT fecha_operativa AS \"fechaOperativa\",id_sesion_caja AS \"idSesionCaja\",plato,insumo,SUM(cantidad) AS cantidad,referencia
        FROM desglose GROUP BY fecha_operativa,id_sesion_caja,plato,insumo,referencia ORDER BY fecha_operativa,id_sesion_caja,plato,insumo
        """,nativeQuery=true)
    List<ConsumoRecetaAgregado> consumoRecetas(@Param("branch") Long branch,@Param("fromDay") LocalDate from,@Param("toDay") LocalDate to,@Param("session") Long session,@Param("owner") Long owner);

    @Query(value="""
        SELECT m.id_producto AS \"idProducto\",p.nombre AS producto,
          COALESCE(SUM(CASE WHEN m.tipo IN ('STOCK_INICIAL','ENTRADA','AJUSTE_POSITIVO','REPOSICION') THEN m.cantidad WHEN m.tipo IN ('CONSUMO','MERMA','AJUSTE_NEGATIVO','PREPARACION') THEN -m.cantidad ELSE 0 END) FILTER(WHERE m.fecha_creacion<:fromInstant),0) AS inicial,
          COALESCE(SUM(m.cantidad) FILTER(WHERE m.tipo IN ('STOCK_INICIAL','ENTRADA','AJUSTE_POSITIVO','REPOSICION') AND m.fecha_creacion>=:fromInstant AND m.fecha_creacion<:toInstant),0) AS entradas,
          COALESCE(SUM(m.cantidad) FILTER(WHERE m.tipo IN ('CONSUMO','MERMA','AJUSTE_NEGATIVO','PREPARACION') AND m.fecha_creacion>=:fromInstant AND m.fecha_creacion<:toInstant),0) AS salidas,
          COALESCE(SUM(CASE WHEN m.tipo IN ('STOCK_INICIAL','ENTRADA','AJUSTE_POSITIVO','REPOSICION') THEN m.cantidad WHEN m.tipo IN ('CONSUMO','MERMA','AJUSTE_NEGATIVO','PREPARACION') THEN -m.cantidad ELSE 0 END),0) AS final
        FROM movimientos_inventario m JOIN productos_catalogo p ON p.id_producto=m.id_producto
        WHERE m.id_sucursal=:branch AND m.fecha_creacion<:toInstant AND p.tipo IN ('INSUMO','PRODUCTO')
          AND (:product IS NULL OR m.id_producto=:product)
        GROUP BY m.id_producto,p.nombre ORDER BY p.nombre
        """,nativeQuery=true)
    List<ExistenciaAgregada> existencia(@Param("branch") Long branch,@Param("product") Long product,@Param("fromInstant") Instant from,@Param("toInstant") Instant to);

    @Query(value="""
        SELECT s.id_sesion_caja AS \"idSesionCaja\",s.id_responsable AS \"idResponsable\",s.fecha_apertura AS apertura,s.fecha_cierre AS cierre,
          s.fondo_inicial AS \"fondoInicial\",s.efectivo_esperado_cierre AS esperado,s.efectivo_contado_cierre AS contado,s.diferencia_cierre AS diferencia,
          COALESCE(SUM(CASE WHEN m.tipo='PAGO_SALIDA' THEN -m.monto ELSE m.monto END) FILTER(WHERE m.tipo IN ('VENTA','PAGO_ENTRADA','PAGO_SALIDA')),0) AS \"ventasEfectivo\",
          COALESCE(SUM(abs(m.monto)) FILTER(WHERE m.tipo='DEVOLUCION'),0) AS devoluciones,
          COALESCE(SUM(abs(m.monto)) FILTER(WHERE m.tipo='GASTO'),0) AS gastos,
          COALESCE(SUM(abs(m.monto)) FILTER(WHERE m.tipo IN ('RETIRO','RETIRO_CUSTODIA')),0) AS retiros
        FROM sesiones_caja s LEFT JOIN movimientos_caja m ON m.id_sesion_caja=s.id_sesion_caja
        WHERE s.id_sucursal=:branch AND (s.fecha_apertura AT TIME ZONE 'America/La_Paz')::date BETWEEN :fromDay AND :toDay
          AND (:session IS NULL OR s.id_sesion_caja=:session) AND (:owner IS NULL OR s.id_responsable=:owner)
        GROUP BY s.id_sesion_caja ORDER BY s.fecha_apertura
        """,nativeQuery=true)
    List<CajaAgregada> cajas(@Param("branch") Long branch,@Param("fromDay") LocalDate from,@Param("toDay") LocalDate to,@Param("session") Long session,@Param("owner") Long owner);
}
