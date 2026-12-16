package res.restaurante.restaurante.config.logo;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LogoRestauranteRepository extends JpaRepository<LogoRestaurante, Long> {
    Optional<LogoRestaurante> findFirstBySingletonTrue();
}
