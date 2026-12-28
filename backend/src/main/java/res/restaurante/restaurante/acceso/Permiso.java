package res.restaurante.restaurante.acceso;

import java.util.Set;

/**
 * Acciones estables de la API; asignables a roles y excepciones.
 */
public enum Permiso {
    USUARIOS_CONSULTAR("usuarios.consultar"), USUARIOS_ADMINISTRAR("usuarios.administrar"),
    USUARIOS_SUPLANTAR("usuarios.suplantar"),
    ROLES_ADMINISTRAR("roles.administrar"), PERMISOS_ASIGNAR("permisos.asignar"),
    SUCURSALES_ADMINISTRAR("sucursales.administrar"), MENU_CONSULTAR("menu.consultar"),
    MENU_EDITAR("menu.editar"), MENU_PRECIOS_EDITAR("menu.precios.editar"),
    MENU_AGOTADOS_EDITAR("menu.agotados.editar"), RECETAS_CONSULTAR("recetas.consultar"),
    RECETAS_CREAR("recetas.crear"), RECETAS_EDITAR("recetas.editar"),
    CATALOGOS_CONSULTAR("catalogos.consultar"),
    INVENTARIO_CONSULTAR("inventario.consultar"), INVENTARIO_ENTRADAS("inventario.entradas"),
    INVENTARIO_MERMAS("inventario.mermas"), INVENTARIO_AJUSTES("inventario.ajustes"),
    INVENTARIO_CONTEOS("inventario.conteos"), INVENTARIO_RESERVAS("inventario.reservas"),
    INVENTARIO_PREPARAR("inventario.preparar"),
    VENTAS_CONSULTAR("ventas.consultar"), VENTAS_COBRAR("ventas.cobrar"),
    VENTAS_CORREGIR_PAGO("ventas.corregir_pago"),
    COCINA_CONSULTAR("cocina.consultar"), COCINA_PREPARAR("cocina.preparar"),
    COCINA_DESPACHAR("cocina.despachar"), COCINA_CONCILIAR("cocina.conciliar"), COCINA_CONFIGURAR("cocina.configurar"),
    VENTAS_DEVOLVER("ventas.devolver"), CAJA_ABRIR("caja.abrir"), CAJA_CERRAR("caja.cerrar"),
    CAJA_CERRAR_AJENA("caja.cerrar_ajena"), CAJA_RETIROS("caja.retiros"),
    GASTOS_CONSULTAR("gastos.consultar"), GASTOS_REGISTRAR("gastos.registrar"), GASTOS_CATEGORIAS_ADMINISTRAR("gastos.categorias.administrar"),
    GASTOS_CORREGIR("gastos.corregir"), REPORTES_CONSULTAR("reportes.consultar"),
    REPORTES_EXPORTAR("reportes.exportar"), REPORTES_HISTORICOS("reportes.historicos"),
    REPORTES_CONSOLIDAR("reportes.consolidar"), RESTAURANTE_LOGO_ADMINISTRAR("restaurante.logo.administrar");

    private final String codigo;

    Permiso(String codigo) {
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }

    public static Set<String> codigos() {
        return java.util.Arrays.stream(values()).map(Permiso::codigo).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
}
