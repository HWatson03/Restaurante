package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.inventario.entidad.StockMinimoProducto;

public interface StockMinimoProductoRepository extends JpaRepository<StockMinimoProducto,Long> {
    Optional<StockMinimoProducto> findByIdSucursalAndIdProducto(Long branch,Long product);
    List<StockMinimoProducto> findAllByIdSucursalOrderByIdProducto(Long branch);
}
