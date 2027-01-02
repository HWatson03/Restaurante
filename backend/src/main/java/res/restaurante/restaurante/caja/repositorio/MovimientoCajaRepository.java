package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
public interface MovimientoCajaRepository extends JpaRepository<MovimientoCaja,Long> {

    @Query(value = """
            SELECT * FROM movimientos_caja
            WHERE id_sesion_caja = :session
              AND idempotency_key = :key
            """, nativeQuery = true)
    Optional<MovimientoCaja> findByIdSesionCajaAndIdempotencyKey(
            @Param("session") Long session,
            @Param("key") String key);

    @Query(value = """
            SELECT * FROM movimientos_caja
            WHERE id_sesion_caja = :session
            ORDER BY fecha_creacion ASC
            """, nativeQuery = true)
    List<MovimientoCaja> findAllByIdSesionCajaOrderByFechaCreacionAsc(@Param("session") Long session);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM movimientos_caja
            WHERE id_sesion_caja = :session
              AND idempotency_key = :key)
            """, nativeQuery = true)
    boolean existsByIdSesionCajaAndIdempotencyKey(@Param("session") Long session, @Param("key") String key);

    @Query(value = """
            SELECT * FROM movimientos_caja
            WHERE id_gasto IS NOT DISTINCT FROM CAST(:expense AS bigint)
            """, nativeQuery = true)
    java.util.Optional<MovimientoCaja> findByIdGasto(@Param("expense") Long expense);
    @Query(value = """
            SELECT coalesce(sum(CASE WHEN m.tipo IN ('DEPOSITO','AJUSTE_CUSTODIA','VENTA','PAGO_ENTRADA') THEN m.monto ELSE -m.monto END),0)
            FROM movimientos_caja m
            WHERE m.id_sesion_caja = :session
              AND m.tipo IN ('DEPOSITO','RETIRO','GASTO','RETIRO_CUSTODIA','AJUSTE_CUSTODIA','VENTA','DEVOLUCION','PAGO_ENTRADA','PAGO_SALIDA')
              AND (m.tipo <> 'GASTO' OR EXISTS (
                SELECT g.id_gasto
                FROM gastos g
                WHERE g.id_gasto = m.id_gasto
                  AND g.metodo_pago = 'EFECTIVO'
              ))
            """, nativeQuery = true)
    java.math.BigDecimal balance(@Param("session") Long session);
    /** Total por tipo de movimiento de una sesión: filas [tipo, total]. */
    @Query(value = """
            SELECT m.tipo, coalesce(sum(m.monto),0)
            FROM movimientos_caja m
            WHERE m.id_sesion_caja = :session
            GROUP BY m.tipo
            """, nativeQuery = true)
    List<Object[]> totalesPorTipo(@Param("session") Long session);
    /** Cobros por método de pago de las ventas de una sesión (lectura de ventas y pagos): filas [metodo, total]. */
    @Query(value="select p.metodo, coalesce(sum(p.monto),0) from pagos_venta_vigentes p join ventas v on v.id_venta=p.id_venta where v.id_sesion_caja=:session and v.archivado=false group by p.metodo order by p.metodo",nativeQuery=true)
    List<Object[]> pagosPorMetodo(@Param("session") Long session);
    @Query(value="select count(*) from ventas v where v.id_sesion_caja=:session and v.archivado=false",nativeQuery=true)
    Number cantidadVentas(@Param("session") Long session);
}
