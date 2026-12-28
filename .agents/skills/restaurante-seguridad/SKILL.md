---
name: restaurante-seguridad
description: "Analizar JWT, suplantación, roles y permisos efectivos."
---

# Seguridad y permisos

Consulta `backend/src/main/java/res/restaurante/restaurante/acceso/PermisoAutorizacion.java` y la sección aplicable de `docs/plan-implementacion-por-etapas.md`. Sigue `AGENTS.md` §§4–6. Para editar espera aprobación del plan. El usuario compila, ejecuta typecheck y build e inicia los servidores.

## Procedimiento

1. Sigue el principal hasta AccesoService.permisos y AccesoRepository.permisosEfectivos. Comprueba usuario, sucursal, asignación y excepciones vigentes. La denegación prevalece.
2. Separa administración global de roles de operación local. Revisa el filtro del recurso, la siguiente petición tras revocar y la protección del último administrador.

## Evidencia del proyecto

Inspecciona `backend/src/test/java/res/restaurante/restaurante/acceso/AdministracionAccesoServiceTest.java` como referencia. Para diagnóstico autorizado consulta verificar_permisos_usuario siguiendo `docs/agentes-y-mcp.md`. Compara permiso del rol, concesión adicional, denegación vigente y excepción revocada. Una lista de permisos no certifica que la sucursal operativa del principal coincida.

## Control de salida

Distingue 403 por falta de permiso y 404 por registro ajeno. Para suplantación verifica atribución del actor con JwtSuplantacionTest. Distingue evidencia observada y verificaciones pendientes.
