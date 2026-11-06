package res.restaurante.restaurante.reportes;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ArchivoHistorialScheduler {
    private final JdbcTemplate jdbc;
    public ArchivoHistorialScheduler(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @Scheduled(cron="0 20 3 * * *", zone="America/La_Paz")
    public void archivar(){jdbc.queryForObject("SELECT archivar_historial_antiguo()",Long.class);}
}
