package res.restaurante.restaurante.reportes;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import res.restaurante.restaurante.reportes.repositorio.ArchivoHistorialRepository;

@Component
public class ArchivoHistorialScheduler {
    private final ArchivoHistorialRepository archivo;

    public ArchivoHistorialScheduler(ArchivoHistorialRepository archivo) {
        this.archivo = archivo;
    }

    @Scheduled(cron="0 20 3 * * *", zone="America/La_Paz")
    public void archivar() {
        archivo.archivarHistorialAntiguo();
    }
}
