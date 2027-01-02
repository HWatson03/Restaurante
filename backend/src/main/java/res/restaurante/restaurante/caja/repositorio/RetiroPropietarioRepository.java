package res.restaurante.restaurante.caja.repositorio;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import res.restaurante.restaurante.caja.entidad.RetiroPropietario;

public interface RetiroPropietarioRepository extends JpaRepository<RetiroPropietario, Long> {
    @Query(value = "SELECT * FROM retiros_propietario WHERE idempotency_key = :key", nativeQuery = true)
    Optional<RetiroPropietario> findByIdempotencyKey(@Param("key") String key);
}
