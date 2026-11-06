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
    @Query("select coalesce(sum(case when m.tipo in ('DEPOSITO','AJUSTE_CUSTODIA','VENTA') then m.monto else -m.monto end),0) from MovimientoCaja m where m.idSesionCaja=:session and m.tipo in ('DEPOSITO','RETIRO','GASTO','RETIRO_CUSTODIA','AJUSTE_CUSTODIA','VENTA','DEVOLUCION') and (m.tipo<>'GASTO' or exists (select g.idGasto from Gasto g where g.idGasto=m.idGasto and g.metodoPago='EFECTIVO'))")
    java.math.BigDecimal balance(@Param("session") Long session);
}
