package res.restaurante.restaurante.config.paginacion;

import java.util.List;
import org.springframework.data.domain.Page;

/** Metadatos de página independientes del formato interno de Spring Data. */
public record PaginaRespuesta<T>(List<T> contenido, int numero, int tamano, long totalElementos,
        int totalPaginas, boolean primera, boolean ultima) {
    public static <T> PaginaRespuesta<T> desde(Page<T> page) {
        return new PaginaRespuesta<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isFirst(), page.isLast());
    }
}
