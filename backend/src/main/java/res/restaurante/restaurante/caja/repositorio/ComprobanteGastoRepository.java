package res.restaurante.restaurante.caja.repositorio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.caja.entidad.ComprobanteGasto;
public interface ComprobanteGastoRepository extends JpaRepository<ComprobanteGasto,Long> {

    @Query(value = "SELECT COUNT(*) FROM comprobantes_gasto WHERE id_gasto = :expense", nativeQuery = true)
    long countByIdGasto(@Param("expense") Long expense);
}
