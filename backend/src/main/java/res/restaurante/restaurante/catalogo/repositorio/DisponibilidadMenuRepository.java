package res.restaurante.restaurante.catalogo.repositorio;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;
import res.restaurante.restaurante.catalogo.entidad.DisponibilidadMenu;
public interface DisponibilidadMenuRepository extends JpaRepository<DisponibilidadMenu, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471117)", nativeQuery=true)
    Integer bloquearCambiosDisponibilidad();

    @Query(value = """
            SELECT * FROM disponibilidad_menu
            WHERE id_producto IS NOT DISTINCT FROM CAST(:idProducto AS bigint)
            """, nativeQuery = true)
    Optional<DisponibilidadMenu> findByIdProducto(@Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT * FROM disponibilidad_menu
            WHERE id_variante_producto IS NOT DISTINCT FROM CAST(:idVariante AS bigint)
            """, nativeQuery = true)
    Optional<DisponibilidadMenu> findByIdVarianteProducto(@Param("idVariante") Long idVariante);
}
