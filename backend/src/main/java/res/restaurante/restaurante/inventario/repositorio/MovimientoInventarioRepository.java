package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.MovimientoInventario;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario,Long> {
    @Query(value="SELECT id_movimiento_inventario FROM movimientos_inventario WHERE id_consumo_interno=:consumo ORDER BY id_movimiento_inventario",nativeQuery=true)
    List<Long> findIdsByIdConsumoInterno(@Param("consumo") Long consumo);
    Optional<MovimientoInventario> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<MovimientoInventario> findByIdMovimientoInventarioAndIdSucursal(Long id,Long branch);
    List<MovimientoInventario> findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(Long branch,String key);
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(Long branch,Long product,String key);
    long countByIdSucursalAndIdProducto(Long branch,Long product);
    boolean existsByIdSucursalAndIdProductoAndTipo(Long branch,Long product,String type);
    Page<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(Long branch,Long product,Pageable pageable);
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(Long branch,Long product);
    List<MovimientoInventario> findAllByIdVentaAndIdProductoAndTipoOrderByIdMovimientoInventarioAsc(Long sale,Long product,String type);
}
