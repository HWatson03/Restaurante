package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.PrecioVariante;
public interface PrecioVarianteRepository extends JpaRepository<PrecioVariante, Long> {
    @Query(value="SELECT 1 FROM pg_advisory_xact_lock(471115)", nativeQuery=true)
    Integer bloquearCambiosPrecios();
    @Query(value = """
            SELECT p.*
            FROM precios_variante p
            WHERE p.id_variante_producto = :idVariante
              AND p.canal = :canal
              AND p.vigente_hasta IS NULL
            FOR UPDATE
            """, nativeQuery = true)
    Optional<PrecioVariante> buscarVigenteParaActualizar(@Param("idVariante") Long idVariante, @Param("canal") String canal);

    @Query(value = """
            SELECT * FROM precios_variante
            WHERE id_variante_producto = :idVariante
              AND canal = :canal
              AND vigente_hasta IS NULL
            LIMIT 1
            """, nativeQuery = true)
    Optional<PrecioVariante> findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(
            @Param("idVariante") Long idVariante,
            @Param("canal") String canal);

    @Query(value = """
            SELECT * FROM precios_variante
            WHERE id_variante_producto = :idVariante
            ORDER BY vigente_desde DESC
            """, nativeQuery = true)
    List<PrecioVariante> findAllByIdVarianteProductoOrderByVigenteDesdeDesc(@Param("idVariante") Long idVariante);
}
