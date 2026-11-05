package res.restaurante.restaurante.config.api;

/** Contrato común de Idempotency-Key para operaciones mutables que puedan reintentarse. */
public final class IdempotenciaApi {
    public static final String HEADER = "Idempotency-Key";
    public static final int MAX_LONGITUD = 128;
    private IdempotenciaApi() { }
    public static String validar(String clave) {
        if (clave == null || clave.isBlank() || clave.length() > MAX_LONGITUD)
            throw new IllegalArgumentException("Se requiere una Idempotency-Key de hasta 128 caracteres");
        return clave.trim();
    }
}
