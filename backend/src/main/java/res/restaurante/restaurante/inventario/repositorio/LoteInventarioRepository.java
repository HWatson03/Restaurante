package res.restaurante.restaurante.inventario.repositorio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Sort;
import res.restaurante.restaurante.inventario.entidad.LoteInventario;

public interface LoteInventarioRepository extends JpaRepository<LoteInventario,Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(hashtextextended(concat(:branch,':',:product),471120))",nativeQuery=true)
    Integer bloquearArticulo(@Param("branch") Long branch,@Param("product") Long product);
    @Query(value = """
            SELECT l.*
            FROM lotes_inventario l
            WHERE l.id_sucursal = :branch
              AND l.id_producto = :product
              AND l.cantidad_restante > 0
              AND (l.fecha_vencimiento IS NULL OR l.fecha_vencimiento >= :hoy)
            ORDER BY l.fecha_vencimiento ASC NULLS LAST, l.fecha_recepcion, l.id_lote_inventario
            FOR UPDATE
            """, nativeQuery = true)
    List<LoteInventario> lotesDisponiblesParaActualizar(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);
    @Query(value = """
            SELECT l.*
            FROM lotes_inventario l
            WHERE l.id_sucursal = :branch
              AND l.id_producto = :product
              AND l.cantidad_restante > 0
            ORDER BY l.fecha_vencimiento ASC NULLS LAST, l.fecha_recepcion, l.id_lote_inventario
            FOR UPDATE
            """, nativeQuery = true)
    List<LoteInventario> lotesFisicosParaActualizar(@Param("branch") Long branch,@Param("product") Long product);
    @Query(value = """
            SELECT coalesce(sum(l.cantidad_restante),0)
            FROM lotes_inventario l
            WHERE l.id_sucursal = :branch
              AND l.id_producto = :product
            """, nativeQuery = true)
    BigDecimal saldoFisico(@Param("branch") Long branch,@Param("product") Long product);
    @Query(value = """
            SELECT coalesce(sum(l.cantidad_restante),0)
            FROM lotes_inventario l
            WHERE l.id_sucursal = :branch
              AND l.id_producto = :product
              AND (l.fecha_vencimiento IS NULL OR l.fecha_vencimiento >= :hoy)
            """, nativeQuery = true)
    BigDecimal saldoVigente(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);
    @Query(value = """
            SELECT coalesce(sum(l.cantidad_restante),0)
            FROM lotes_inventario l
            WHERE l.id_sucursal = :branch
              AND l.id_producto = :product
              AND l.fecha_vencimiento < :hoy
            """, nativeQuery = true)
    BigDecimal saldoVencido(@Param("branch") Long branch,@Param("product") Long product,@Param("hoy") LocalDate hoy);

    @Query(value = """
            SELECT * FROM lotes_inventario
            WHERE id_sucursal = :branch AND fecha_vencimiento BETWEEN :desde AND :hasta AND cantidad_restante > :cantidad
            ORDER BY fecha_vencimiento ASC
            """, nativeQuery = true)
    List<LoteInventario> findAllByIdSucursalAndFechaVencimientoBetweenAndCantidadRestanteGreaterThanOrderByFechaVencimientoAsc(
            @Param("branch") Long branch,
            @Param("desde") LocalDate desde,
            @Param("hasta") LocalDate hasta,
            @Param("cantidad") BigDecimal cantidad);
}
