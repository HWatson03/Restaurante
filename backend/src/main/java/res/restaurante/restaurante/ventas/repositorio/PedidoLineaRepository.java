package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import res.restaurante.restaurante.ventas.entidad.PedidoLinea;

public interface PedidoLineaRepository extends JpaRepository<PedidoLinea,Long> {

    @Query(value = "SELECT * FROM pedido_lineas WHERE id_pedido = :order ORDER BY id_pedido_linea ASC", nativeQuery = true)
    List<PedidoLinea> findAllByIdPedidoOrderByIdPedidoLineaAsc(@Param("order") Long order);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM pedido_lineas WHERE id_pedido = :order", nativeQuery = true)
    void deleteAllByIdPedido(@Param("order") Long order);
}
