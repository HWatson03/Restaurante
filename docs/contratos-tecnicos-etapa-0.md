# Contratos técnicos base — etapa 0

## Respuesta de errores

La API usa `application/problem+json` de RFC 9457, extendido con `timestamp` y, en validaciones, `fieldErrors` como mapa campo/mensaje. Nunca expone stack traces, SQL, nombres de tablas, secretos ni detalles internos. Códigos: 400 para entrada inválida, 401 para autenticación ausente/inválida, 403 para permiso insuficiente, 404 para recurso inexistente, 409 para conflicto/duplicado y 500 para error no esperado.

## Paginación

Listados paginados reciben `page` desde 0 y `size` entre 1 y 100; por defecto, 20. Respuesta común: `contenido`, `pagina`, `tamano`, `totalElementos`, `totalPaginas`, `primera`, `ultima`. Los ordenamientos públicos deben permitir solo campos explícitos por endpoint.

## Precisión

- Dinero: `BigDecimal`, dos decimales, moneda BOB. No usar `float` ni `double`. Redondear solo al total de línea/venta, con `HALF_UP`, una vez fijada la regla de cálculo del catálogo.
- Cantidades: `BigDecimal`; precisión máxima inicial 6 decimales y escala configurable/validada por unidad. Unidades enteras rechazan fracciones. No perder precisión en equivalencias ni movimientos.
- La zona comercial es `America/La_Paz`; timestamps persistidos como instantes UTC.

## Idempotencia

Operaciones mutables de confirmación (venta, pago, devolución, gasto, apertura/cierre y movimientos de inventario) requieren `Idempotency-Key`, cadena opaca de 1 a 128 caracteres. Alcance: usuario + sucursal + operación. Se guarda también una huella SHA-256 del contenido canónico de la petición y la respuesta final/código.

- Misma clave y misma huella: devolver el resultado original; no repetir efectos.
- Misma clave con huella distinta: responder 409.
- Clave en proceso: responder 409/423 con código de error estable y permitir consulta del estado.
- Reserva de clave, efectos del negocio y resultado se confirman en una sola transacción. Restricción única de base de datos impide carreras.
- Retención: conservar claves mientras exista el registro de negocio asociado; no expirar antes de resolver reintentos posibles.
- La tabla/repositorio de idempotencia se añadirá junto con la primera operación transaccional (venta), cuando se conozca su contrato exacto. Este documento define el comportamiento, no afirma que la protección esté ya activa.

## OpenAPI

Documento servido en `/api/v1/openapi`; Swagger UI en `/api/v1/docs`. Operaciones protegidas usan esquema Bearer JWT. Cada operación debe documentar validación, códigos de error, paginación y permiso requerido.
