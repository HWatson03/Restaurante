package res.restaurante.restaurante.config.logo;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LogoRestauranteRepository extends JpaRepository<LogoRestaurante, Long> {

    @Query(value = "SELECT * FROM logo_restaurante WHERE singleton = TRUE LIMIT 1", nativeQuery = true)
    Optional<LogoRestaurante> findFirstBySingletonTrue();
}
