package res.restaurante.restaurante.caja.repositorio;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.caja.entidad.ComprobanteGasto;
public interface ComprobanteGastoRepository extends JpaRepository<ComprobanteGasto,Long> { long countByIdGasto(Long expense); }
