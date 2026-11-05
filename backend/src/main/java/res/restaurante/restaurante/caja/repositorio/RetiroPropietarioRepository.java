package res.restaurante.restaurante.caja.repositorio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.caja.entidad.RetiroPropietario;
public interface RetiroPropietarioRepository extends JpaRepository<RetiroPropietario,Long>{Optional<RetiroPropietario> findByIdempotencyKey(String key);}
