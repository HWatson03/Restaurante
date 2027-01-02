package res.restaurante.restaurante.acceso.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import res.restaurante.restaurante.acceso.entidad.Persona;

public interface PersonaRepository extends JpaRepository<Persona, Long> {

    @Query(value = "SELECT * FROM personas WHERE UPPER(ci) = UPPER(:ci)", nativeQuery = true)
    Optional<Persona> findByCiIgnoreCase(@Param("ci") String ci);
}
