package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.ventas.entidad.PedidoLinea;

public interface PedidoLineaRepository extends JpaRepository<PedidoLinea,Long> {
    List<PedidoLinea> findAllByIdPedidoOrderByIdPedidoLineaAsc(Long order);
    void deleteAllByIdPedido(Long order);
}
