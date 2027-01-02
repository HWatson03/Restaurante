package res.restaurante.restaurante.cocina;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Emisor de eventos SSE de cocina agrupado por sucursal.
 * Solo envía avisos ligeros de cambio; cada cliente recarga el estado
 * autorizado mediante el endpoint REST correspondiente.
 */
@Service
public class CocinaEventosService {
    private static final long TIMEOUT_MS = 300_000L;

    private final Map<Long, List<SseEmitter>> emisoresPorSucursal = new ConcurrentHashMap<>();

    public SseEmitter suscribir(Long idSucursal) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> lista = emisoresPorSucursal.computeIfAbsent(idSucursal, k -> new CopyOnWriteArrayList<>());
        lista.add(emitter);

        Runnable limpiar = () -> remover(idSucursal, emitter);
        emitter.onCompletion(limpiar);
        emitter.onTimeout(limpiar);
        emitter.onError(ex -> limpiar.run());

        try {
            emitter.send(SseEmitter.event()
                    .name("conectado")
                    .data(Map.of("tipo", "conectado", "timestamp", Instant.now().toString())));
        } catch (IOException | IllegalStateException ex) {
            limpiar.run();
        }
        return emitter;
    }

    public void notificarDespuesDeCommit(Long idSucursal, String tipo) {
        if (idSucursal == null) return;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publicar(idSucursal, tipo);
                }
            });
        } else {
            publicar(idSucursal, tipo);
        }
    }

    void publicar(Long idSucursal, String tipo) {
        List<SseEmitter> lista = emisoresPorSucursal.get(idSucursal);
        if (lista == null || lista.isEmpty()) return;

        Map<String, String> carga = Map.of("tipo", tipo, "timestamp", Instant.now().toString());
        for (SseEmitter emitter : lista) {
            try {
                emitter.send(SseEmitter.event().name("cocina-actualizada").data(carga));
            } catch (IOException | IllegalStateException ex) {
                remover(idSucursal, emitter);
            }
        }
    }

    private void remover(Long idSucursal, SseEmitter emitter) {
        List<SseEmitter> lista = emisoresPorSucursal.get(idSucursal);
        if (lista == null) return;
        lista.remove(emitter);
        if (lista.isEmpty()) {
            emisoresPorSucursal.remove(idSucursal, lista);
        }
    }
}
