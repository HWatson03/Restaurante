package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.StockMinimoProducto;

public interface StockMinimoProductoRepository extends JpaRepository<StockMinimoProducto,Long> {

    @Query(value = """
            SELECT * FROM stock_minimo_producto
            WHERE id_sucursal = :branch
              AND id_producto = :product
            """, nativeQuery = true)
    Optional<StockMinimoProducto> findByIdSucursalAndIdProducto(
            @Param("branch") Long branch,
            @Param("product") Long product);

    @Query(value = """
            SELECT * FROM stock_minimo_producto
            WHERE id_sucursal = :branch
            ORDER BY id_producto ASC
            """, nativeQuery = true)
    List<StockMinimoProducto> findAllByIdSucursalOrderByIdProducto(@Param("branch") Long branch);
}
