package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.inventario.entidad.MovimientoInventario;

public interface MovimientoInventarioRepository extends JpaRepository<MovimientoInventario,Long> {
    Optional<MovimientoInventario> findByIdSucursalAndClaveIdempotencia(Long branch,String key);
    Optional<MovimientoInventario> findByIdMovimientoInventarioAndIdSucursal(Long id,Long branch);
    List<MovimientoInventario> findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(Long branch,String key);
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(Long branch,Long product,String key);
    long countByIdSucursalAndIdProducto(Long branch,Long product);
    boolean existsByIdSucursalAndIdProductoAndTipo(Long branch,Long product,String type);
    Page<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(Long branch,Long product,Pageable pageable);
    List<MovimientoInventario> findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(Long branch,Long product);
}
