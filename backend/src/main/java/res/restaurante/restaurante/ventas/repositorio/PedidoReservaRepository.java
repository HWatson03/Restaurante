package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import res.restaurante.restaurante.ventas.entidad.PedidoReserva;

public interface PedidoReservaRepository extends JpaRepository<PedidoReserva,Long> {

    @Query(value = "SELECT * FROM pedido_reservas WHERE id_pedido = :order ORDER BY id_producto ASC", nativeQuery = true)
    List<PedidoReserva> findAllByIdPedidoOrderByIdProductoAsc(@Param("order") Long order);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM pedido_reservas WHERE id_pedido = :order", nativeQuery = true)
    void deleteAllByIdPedido(@Param("order") Long order);
}
