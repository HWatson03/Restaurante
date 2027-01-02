package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.PagoVenta;

public interface PagoVentaRepository extends JpaRepository<PagoVenta,Long> {

    @Query(value = "SELECT * FROM pagos_venta WHERE id_venta = :sale ORDER BY id_pago_venta ASC", nativeQuery = true)
    List<PagoVenta> findAllByIdVentaOrderByIdPagoVentaAsc(@Param("sale") Long sale);
}
