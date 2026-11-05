package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.RecetaVersion;
public interface RecetaVersionRepository extends JpaRepository<RecetaVersion, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471116)", nativeQuery=true)
    Integer bloquearCreacionVersiones();
    @Query("select coalesce(max(r.numeroVersion),0) from RecetaVersion r where r.idProducto=:idProducto and ((:idVariante is null and r.idVarianteProducto is null) or r.idVarianteProducto=:idVariante)")
    int obtenerUltimaVersion(@Param("idProducto") Long idProducto, @Param("idVariante") Long idVariante);
    List<RecetaVersion> findAllByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(Long idProducto, Long idVariante);
    Optional<RecetaVersion> findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(Long idProducto, Long idVariante);
    Optional<RecetaVersion> findByIdRecetaVersionAndIdProducto(Long id, Long idProducto);
}
