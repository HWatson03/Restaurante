package res.restaurante.restaurante.acceso.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import res.restaurante.restaurante.acceso.entidad.Persona;

public interface PersonaRepository extends JpaRepository<Persona, Long> {
    Optional<Persona> findByCiIgnoreCase(String ci);
}
