package res.restaurante.restaurante.reportes.repositorio;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ArchivoHistorialRepository {
    private final JdbcTemplate jdbc;

    public ArchivoHistorialRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void archivarHistorialAntiguo() {
        jdbc.queryForObject("SELECT archivar_historial_antiguo()", Long.class);
    }
}
