package res.restaurante.restaurante.acceso;

import java.util.Collection;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;

@Service
@RequiredArgsConstructor
class AuditoriaAccesoService {
    private final AccesoRepository datosAcceso;

    void evento(Long actor, Long objetivo, Long sucursal, String accion, String detalle) {
        datosAcceso.registrarEvento(actor, objetivo, sucursal, accion, detalle);
    }

    static String jsonArray(Collection<String> values) {
        return values.stream().sorted().map(AuditoriaAccesoService::jsonString)
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    static String jsonNullable(String value) {
        return value == null ? "null" : jsonString(value);
    }

    static String jsonString(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (ch < 0x20) json.append(String.format("\\u%04x", (int) ch));
                    else json.append(ch);
                }
            }
        }
        return json.append('"').toString();
    }
}
