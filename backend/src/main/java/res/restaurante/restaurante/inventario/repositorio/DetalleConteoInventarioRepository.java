package res.restaurante.restaurante.inventario.repositorio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.inventario.entidad.DetalleConteoInventario;

public interface DetalleConteoInventarioRepository extends JpaRepository<DetalleConteoInventario,Long> {
    List<DetalleConteoInventario> findAllByIdConteoInventarioOrderByIdProducto(Long countId);
    Optional<DetalleConteoInventario> findByIdConteoInventarioAndIdProducto(Long countId,Long productId);
    @Query("select count(d) from DetalleConteoInventario d join ConteoInventario c on c.idConteoInventario=d.idConteoInventario where d.idConteoInventario=:countId and d.idProducto=:productId and c.estado='ABIERTO'")
    long existeArticuloEnConteoAbierto(@Param("countId") Long countId,@Param("productId") Long productId);
    @Query("select count(d) from DetalleConteoInventario d join ConteoInventario c on c.idConteoInventario=d.idConteoInventario where d.idProducto=:productId and c.idSucursal=:branch and c.estado='ABIERTO'")
    long articuloEnConteoAbierto(@Param("branch") Long branch,@Param("productId") Long productId);
}
