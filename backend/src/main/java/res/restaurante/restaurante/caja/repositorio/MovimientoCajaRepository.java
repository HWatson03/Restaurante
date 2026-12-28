package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
public interface MovimientoCajaRepository extends JpaRepository<MovimientoCaja,Long> {
    Optional<MovimientoCaja> findByIdSesionCajaAndIdempotencyKey(Long session,String key);
    List<MovimientoCaja> findAllByIdSesionCajaOrderByFechaCreacionAsc(Long session);
    boolean existsByIdSesionCajaAndIdempotencyKey(Long session,String key);
    java.util.Optional<MovimientoCaja> findByIdGasto(Long expense);
    @Query("select coalesce(sum(case when m.tipo in ('DEPOSITO','AJUSTE_CUSTODIA','VENTA','PAGO_ENTRADA') then m.monto else -m.monto end),0) from MovimientoCaja m where m.idSesionCaja=:session and m.tipo in ('DEPOSITO','RETIRO','GASTO','RETIRO_CUSTODIA','AJUSTE_CUSTODIA','VENTA','DEVOLUCION','PAGO_ENTRADA','PAGO_SALIDA') and (m.tipo<>'GASTO' or exists (select g.idGasto from Gasto g where g.idGasto=m.idGasto and g.metodoPago='EFECTIVO'))")
    java.math.BigDecimal balance(@Param("session") Long session);
    /** Total por tipo de movimiento de una sesión: filas [tipo, total]. */
    @Query("select m.tipo, coalesce(sum(m.monto),0) from MovimientoCaja m where m.idSesionCaja=:session group by m.tipo")
    List<Object[]> totalesPorTipo(@Param("session") Long session);
    /** Cobros por método de pago de las ventas de una sesión (lectura de ventas y pagos): filas [metodo, total]. */
    @Query(value="select p.metodo, coalesce(sum(p.monto),0) from pagos_venta_vigentes p join ventas v on v.id_venta=p.id_venta where v.id_sesion_caja=:session and v.archivado=false group by p.metodo order by p.metodo",nativeQuery=true)
    List<Object[]> pagosPorMetodo(@Param("session") Long session);
    @Query(value="select count(*) from ventas v where v.id_sesion_caja=:session and v.archivado=false",nativeQuery=true)
    Number cantidadVentas(@Param("session") Long session);
}
