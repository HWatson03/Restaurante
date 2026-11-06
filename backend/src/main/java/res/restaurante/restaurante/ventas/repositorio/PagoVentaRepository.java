package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.ventas.entidad.PagoVenta;

public interface PagoVentaRepository extends JpaRepository<PagoVenta,Long> {
    List<PagoVenta> findAllByIdVentaOrderByIdPagoVentaAsc(Long sale);
}
