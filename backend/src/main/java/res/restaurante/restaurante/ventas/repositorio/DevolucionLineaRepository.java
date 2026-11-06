package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.ventas.entidad.DevolucionLinea;

public interface DevolucionLineaRepository extends JpaRepository<DevolucionLinea,Long> {
    List<DevolucionLinea> findAllByIdDevolucionOrderByIdDevolucionLineaAsc(Long refund);
}
