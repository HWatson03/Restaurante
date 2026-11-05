package res.restaurante.restaurante.config.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Conversión común de páginas Spring a una respuesta estable para el frontend. */
public record PaginacionApi<T>(java.util.List<T> contenido, int pagina, int tamano,
                               long totalElementos, int totalPaginas, boolean primera, boolean ultima) {
    public static <T> PaginacionApi<T> desde(Page<T> page) {
        Pageable pageable = page.getPageable();
        return new PaginacionApi<>(page.getContent(), pageable.getPageNumber(), pageable.getPageSize(),
                page.getTotalElements(), page.getTotalPages(), page.isFirst(), page.isLast());
    }
}
