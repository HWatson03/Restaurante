package res.restaurante.restaurante.ventas.repositorio;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.ventas.entidad.DevolucionLinea;

public interface DevolucionLineaRepository extends JpaRepository<DevolucionLinea,Long> {

    @Query(value = """
            SELECT * FROM devolucion_lineas
            WHERE id_devolucion = :refund
            ORDER BY id_devolucion_linea ASC
            """, nativeQuery = true)
    List<DevolucionLinea> findAllByIdDevolucionOrderByIdDevolucionLineaAsc(@Param("refund") Long refund);
}
