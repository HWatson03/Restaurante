package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.PrecioVariante;
public interface PrecioVarianteRepository extends JpaRepository<PrecioVariante, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471115)", nativeQuery=true)
    Integer bloquearCambiosPrecios();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PrecioVariante p where p.idVarianteProducto=:idVariante and p.canal=:canal and p.vigenteHasta is null")
    Optional<PrecioVariante> buscarVigenteParaActualizar(@Param("idVariante") Long idVariante, @Param("canal") String canal);
    Optional<PrecioVariante> findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(Long idVariante, String canal);
    List<PrecioVariante> findAllByIdVarianteProductoOrderByVigenteDesdeDesc(Long idVariante);
}
