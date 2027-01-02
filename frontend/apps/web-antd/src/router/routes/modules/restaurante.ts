import type { RouteRecordRaw } from 'vue-router';

/**
 * Rutas de Restaurante. Cada página declara en `meta.authority` los códigos de
 * permiso (catálogo `permisos` del backend) que la habilitan: basta uno.
 * Sin `authority` la página es visible para cualquier sesión.
 *
 * Los grupos no tienen `component`: vben los cuelga bajo el layout y solo
 * muestra los hijos a los que el usuario tiene acceso.
 */
const administracion: RouteRecordRaw = {
  meta: {
    authority: [
      'usuarios.consultar',
      'roles.administrar',
      'sucursales.administrar',
      'restaurante.logo.administrar',
    ],
    icon: 'lucide:shield',
    order: 20,
    title: 'Administración',
  },
  name: 'Administracion',
  path: '/administracion',
  children: [
    {
      component: () =>
        import('#/views/restaurante/administracion/usuarios/index.vue'),
      meta: {
        authority: ['usuarios.consultar'],
        icon: 'lucide:users',
        keepAlive: true,
        title: 'Usuarios',
      },
      name: 'AdminUsuarios',
      path: 'usuarios',
    },
    {
      component: () =>
        import('#/views/restaurante/administracion/roles/index.vue'),
      meta: {
        authority: ['roles.administrar'],
        icon: 'lucide:key-round',
        keepAlive: true,
        title: 'Roles y permisos',
      },
      name: 'AdminRoles',
      path: 'roles',
    },
    {
      component: () =>
        import('#/views/restaurante/administracion/sucursales/index.vue'),
      meta: {
        authority: ['sucursales.administrar'],
        icon: 'lucide:store',
        keepAlive: true,
        title: 'Sucursales',
      },
      name: 'AdminSucursales',
      path: 'sucursales',
    },
    {
      component: () => import('#/views/restaurante/administracion/logo/index.vue'),
      meta: {
        authority: ['restaurante.logo.administrar'],
        icon: 'lucide:image',
        keepAlive: true,
        title: 'Logo del restaurante',
      },
      name: 'AdminLogo',
      path: 'logo',
    },
  ],
};

const catalogo: RouteRecordRaw = {
  meta: {
    authority: [
      'menu.consultar',
      'catalogos.consultar',
      'proveedores.administrar',
      'unidades.administrar',
      'recetas.consultar',
      'menu.editar',
    ],
    icon: 'lucide:book-open',
    order: 30,
    title: 'Catálogo',
  },
  name: 'Catalogo',
  path: '/catalogo',
  children: [
    {
      component: () =>
        import('#/views/restaurante/catalogo/productos/index.vue'),
      meta: {
        authority: ['menu.consultar'],
        icon: 'lucide:utensils',
        keepAlive: true,
        title: 'Productos y menú',
      },
      name: 'CatalogoProductos',
      path: 'productos',
    },
    {
      component: () =>
        import('#/views/restaurante/catalogo/categorias/index.vue'),
      meta: {
        authority: ['catalogos.consultar'],
        icon: 'lucide:tags',
        keepAlive: true,
        title: 'Categorías',
      },
      name: 'CatalogoCategorias',
      path: 'categorias',
    },
    {
      component: () =>
        import('#/views/restaurante/catalogo/proveedores/index.vue'),
      meta: {
        authority: ['proveedores.administrar', 'catalogos.consultar'],
        icon: 'lucide:truck',
        keepAlive: true,
        title: 'Proveedores',
      },
      name: 'CatalogoProveedores',
      path: 'proveedores',
    },
    {
      component: () =>
        import('#/views/restaurante/catalogo/unidades/index.vue'),
      meta: {
        authority: ['unidades.administrar', 'catalogos.consultar'],
        icon: 'lucide:ruler',
        keepAlive: true,
        title: 'Unidades de medida',
      },
      name: 'CatalogoUnidades',
      path: 'unidades',
    },
    {
      component: () =>
        import('#/views/restaurante/catalogo/recetas/index.vue'),
      meta: {
        authority: ['recetas.consultar'],
        icon: 'lucide:chef-hat',
        keepAlive: true,
        title: 'Recetas',
      },
      name: 'CatalogoRecetas',
      path: 'recetas',
    },
    {
      component: () =>
        import('#/views/restaurante/catalogo/importacion/index.vue'),
      meta: {
        authority: ['menu.editar'],
        icon: 'lucide:file-spreadsheet',
        keepAlive: true,
        title: 'Importar Excel',
      },
      name: 'CatalogoImportacion',
      path: 'importacion',
    },
  ],
};

const restauranteRutas: RouteRecordRaw[] = [
  {
    component: () => import('#/views/restaurante/inicio/index.vue'),
    meta: {
      icon: 'lucide:layout-dashboard',
      keepAlive: true,
      order: 0,
      title: 'Inicio',
    },
    name: 'Inicio',
    path: '/inicio',
  },
  {
    component: () => import('#/views/restaurante/ventas/index.vue'),
    meta: {
      authority: ['ventas.consultar'],
      icon: 'lucide:shopping-cart',
      keepAlive: true,
      order: 10,
      title: 'Punto de venta',
    },
    name: 'Ventas',
    path: '/ventas',
  },
  {
    component: () => import('#/views/restaurante/cocina/index.vue'),
    meta: {
      authority: ['cocina.consultar'],
      icon: 'lucide:chef-hat',
      keepAlive: true,
      order: 11,
      title: 'Cocina',
    },
    name: 'Cocina',
    path: '/cocina',
  },
  {
    component: () => import('#/views/restaurante/inventario/index.vue'),
    meta: {
      authority: ['inventario.consultar'],
      icon: 'lucide:boxes',
      keepAlive: true,
      order: 12,
      title: 'Inventario',
    },
    name: 'Inventario',
    path: '/inventario',
  },
  {
    component: () => import('#/views/restaurante/caja/index.vue'),
    meta: {
      authority: [
        'caja.abrir',
        'caja.cerrar',
        'caja.retiros',
        'gastos.consultar',
      ],
      icon: 'lucide:wallet',
      keepAlive: true,
      order: 13,
      title: 'Caja y gastos',
    },
    name: 'Caja',
    path: '/caja',
  },
  {
    component: () => import('#/views/restaurante/reportes/index.vue'),
    meta: {
      authority: ['reportes.consultar'],
      icon: 'lucide:bar-chart-3',
      keepAlive: true,
      order: 14,
      title: 'Reportes',
    },
    name: 'Reportes',
    path: '/reportes',
  },
  catalogo,
  administracion,
];

export default restauranteRutas;
