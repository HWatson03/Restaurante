package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.ventas.entidad.PedidoReserva;

public interface PedidoReservaRepository extends JpaRepository<PedidoReserva,Long> {
    List<PedidoReserva> findAllByIdPedidoOrderByIdProductoAsc(Long order);
    void deleteAllByIdPedido(Long order);
}
