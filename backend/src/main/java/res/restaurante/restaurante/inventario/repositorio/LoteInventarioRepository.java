package res.restaurante.restaurante.inventario.repositorio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Sort;
import jakarta.persistence.LockModeType;
import res.restaurante.restaurante.inventario.entidad.LoteInventario;

public interface LoteInventarioRepository extends JpaRepository<LoteInventario,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat(:branch,':',:product),471120))",nativeQuery=true)
    Integer bloquearArticulo(@Param("branch") Long branch,@Param("product") Long product);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LoteInventario l where l.idSucursal=:branch and l.idProducto=:product and l.cantidadRestante>0 and (l.fechaVencimiento is null or l.fechaVencimiento>=:hoy) order by case when l.fechaVencimiento is null then 1 else 0 end,l.fechaVencimiento,l.fechaRecepcion,l.idLoteInventario")
    List<LoteInventario> lotesDisponiblesParaActualizar(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from LoteInventario l where l.idSucursal=:branch and l.idProducto=:product and l.cantidadRestante>0 order by case when l.fechaVencimiento is null then 1 else 0 end,l.fechaVencimiento,l.fechaRecepcion,l.idLoteInventario")
    List<LoteInventario> lotesFisicosParaActualizar(@Param("branch") Long branch,@Param("product") Long product);
    @Query("select coalesce(sum(l.cantidadRestante),0) from LoteInventario l where l.idSucursal=:branch and l.idProducto=:product")
    BigDecimal saldoFisico(@Param("branch") Long branch,@Param("product") Long product);
    @Query("select coalesce(sum(l.cantidadRestante),0) from LoteInventario l where l.idSucursal=:branch and l.idProducto=:product and (l.fechaVencimiento is null or l.fechaVencimiento>=:hoy)")
    BigDecimal saldoVigente(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);
    @Query("select coalesce(sum(l.cantidadRestante),0) from LoteInventario l where l.idSucursal=:branch and l.idProducto=:product and l.fechaVencimiento<:hoy")
    BigDecimal saldoVencido(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);
    List<LoteInventario> findAllByIdSucursalAndFechaVencimientoBetweenAndCantidadRestanteGreaterThanOrderByFechaVencimientoAsc(
            Long branch,LocalDate desde,LocalDate hasta,BigDecimal cantidad);
}
