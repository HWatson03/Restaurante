# Tablas y listados

Consulta `catalogo/productos/index.vue`. Agrupa cabecera, herramientas y tabla en una misma superficie, por ejemplo una Card con Table.

- Ordena filtros, búsqueda con lupa y limpieza, recarga con indicador y acción principal autorizada. Permite varias filas en móvil. Mantén accesibles las acciones por fila y limita el desplazamiento horizontal a la tabla.
- Destaca el identificador útil para el operador. Alinea cantidades e importes a la derecha con los formateadores del proyecto. En `inventario/index.vue`, conserva unidades y distingue cero de dato ausente. Usa alertas solo con criterios definidos por el dominio.
- Usa densidad media y paginación compacta cuando corresponda. Revisa el contrato y `#/utils/paginacion`. Al cambiar criterios vuelve a la primera página. Al volver del detalle recupera filtros y página dentro de la misma sucursal y permisos.
- Prueba dos búsquedas consecutivas haciendo que la primera termine al final. Solo la consulta vigente puede actualizar filas, errores e indicador de carga.
- Diferencia una lista sin registros de una búsqueda sin coincidencias. En el segundo caso ofrece limpiar filtros. Ante un fallo ofrece reintentar y evita presentar datos anteriores como actuales.
