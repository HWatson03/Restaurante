package res.restaurante.restaurante.catalogo.repositorio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import res.restaurante.restaurante.catalogo.entidad.DisponibilidadMenu;
public interface DisponibilidadMenuRepository extends JpaRepository<DisponibilidadMenu, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471117)", nativeQuery=true)
    Integer bloquearCambiosDisponibilidad();
    Optional<DisponibilidadMenu> findByIdProducto(Long idProducto);
    Optional<DisponibilidadMenu> findByIdVarianteProducto(Long idVariante);
}
