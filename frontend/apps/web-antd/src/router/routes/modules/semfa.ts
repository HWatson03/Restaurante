import type { RouteRecordRaw } from 'vue-router';

import { ROLES } from '#/api/core/auth';

/**
 * Vistas de Vue, indexadas por la clave del módulo.
 *
 * El mapa es explícito (y no un `import()` con variable) para que Vite pueda
 * resolver los chunks estáticamente. Los módulos que no estén aquí caen en
 * un componente de reserva.
 */
const COMPONENTES_MIGRADOS: Record<string, RouteRecordRaw['component']> = {
  actividad: () => import('#/views/semfa/administracion/actividad/index.vue'),
  'categoria-actividad': () =>
    import('#/views/semfa/complementos/categoria-actividad/index.vue'),
  'categoria-criterio': () =>
    import('#/views/semfa/evaluacion/categoria-criterio/index.vue'),
  'categoria-participante': () =>
    import('#/views/semfa/complementos/categoria-participante/index.vue'),
  clasificacion: () =>
    import('#/views/semfa/evaluacion/clasificacion/index.vue'),
  docente: () => import('#/views/semfa/administracion/docente/index.vue'),
  estudiante: () => import('#/views/semfa/administracion/estudiante/index.vue'),
  inscripcion: () =>
    import('#/views/semfa/complementos/inscripcion/index.vue'),
  jurado: () => import('#/views/semfa/administracion/jurado/index.vue'),
  'jurado-asignacion': () =>
    import('#/views/semfa/administracion/jurado-asignacion/index.vue'),
  'jurado-carrera': () =>
    import('#/views/semfa/administracion/jurado-carrera/index.vue'),
  participante: () =>
    import('#/views/semfa/complementos/participante/index.vue'),
  persona: () => import('#/views/semfa/administracion/persona/index.vue'),
  ponderacion: () => import('#/views/semfa/evaluacion/ponderacion/index.vue'),
  pregunta: () => import('#/views/semfa/evaluacion/pregunta/index.vue'),
  proyecto: () => import('#/views/semfa/administracion/proyecto/index.vue'),
  'proyecto-evaluados': () =>
    import('#/views/semfa/administracion/proyecto/evaluados.vue'),
  'ranking-carrera': () =>
    import('#/views/semfa/evaluacion/ranking-carrera/index.vue'),
  rubrica: () => import('#/views/semfa/evaluacion/rubrica/index.vue'),
  'rubrica-criterio': () =>
    import('#/views/semfa/evaluacion/rubrica-criterio/index.vue'),
  'tipo-participante': () =>
    import('#/views/semfa/complementos/tipo-participante/index.vue'),
  'tipo-proyecto': () =>
    import('#/views/semfa/evaluacion/tipo-proyecto/index.vue'),
  usuario: () => import('#/views/semfa/administracion/usuario/index.vue'),
};

type ItemSidebar = {
  descripcion?: string;
  endpoint?: string;
  icono: string;
  nombre: string;
  ruta: string;
  titulo: string;
};

/**
 * Construye los hijos de un grupo del sidebar. `prefijo` evita colisiones de
 * `name` entre grupos (vue-router exige nombres únicos).
 */
const rutas = (prefijo: string, items: ItemSidebar[], oculto = false) =>
  items.map((item) => ({
    component:
      COMPONENTES_MIGRADOS[item.ruta] ??
      (() => import('#/views/semfa/module-placeholder.vue')),
    meta: {
      authority: [ROLES.ADMIN],
      description: item.descripcion,
      endpoint: item.endpoint,
      hideInMenu: oculto,
      icon: item.icono,
      title: item.titulo,
    },
    name: `${prefijo}${item.nombre}`,
    path: item.ruta,
  }));

/**
 * Catálogos generales: no dependen de la actividad de trabajo.
 */
const catalogos = rutas('Catalogo', [
  {
    endpoint: 'GET /api/personas',
    icono: 'lucide:user',
    nombre: 'Persona',
    ruta: 'persona',
    titulo: 'Personas',
  },
  {
    endpoint: 'GET /api/estudiantes',
    icono: 'lucide:graduation-cap',
    nombre: 'Estudiante',
    ruta: 'estudiante',
    titulo: 'Estudiantes',
  },
  {
    endpoint: 'GET /api/docentes',
    icono: 'lucide:book-user',
    nombre: 'Docente',
    ruta: 'docente',
    titulo: 'Docentes',
  },
  {
    endpoint: 'GET /api/usuarios',
    icono: 'lucide:user-cog',
    nombre: 'Usuario',
    ruta: 'usuario',
    titulo: 'Usuarios',
  },
  {
    endpoint: 'GET /api/tipos-participante',
    icono: 'lucide:tags',
    nombre: 'TipoParticipante',
    ruta: 'tipo-participante',
    titulo: 'Tipos de participante',
  },
  {
    endpoint: 'GET /api/categorias-participante',
    icono: 'lucide:layers-2',
    nombre: 'CategoriaParticipante',
    ruta: 'categoria-participante',
    titulo: 'Categorías de participante',
  },
]);

/**
 * Pantallas propias de la feria EXPOINNOVA (proyectos por carrera) y del árbol
 * antiguo de criterios. Se dejan aparte para que no estorben al configurar otras
 * actividades.
 */
const expoinnova = rutas('Expo', [
  {
    descripcion:
      'Registra proyectos por tipo de concurso, con respaldo PDF y jurados asignados.',
    endpoint: 'GET /api/proyectos/tipos',
    icono: 'lucide:folder-kanban',
    nombre: 'Proyecto',
    ruta: 'proyecto',
    titulo: 'Gestión de proyectos',
  },
  {
    endpoint: 'GET /api/proyectos/evaluados',
    icono: 'lucide:award',
    nombre: 'ProyectoEvaluados',
    ruta: 'proyecto-evaluados',
    titulo: 'Proyectos evaluados',
  },
  {
    endpoint: 'GET /api/clasificacion/datos',
    icono: 'lucide:list-checks',
    nombre: 'Clasificacion',
    ruta: 'clasificacion',
    titulo: 'Clasificar proyectos',
  },
  {
    endpoint: 'GET /api/jurado-carrera/datos',
    icono: 'lucide:users',
    nombre: 'JuradoCarrera',
    ruta: 'jurado-carrera',
    titulo: 'Jurados por carrera',
  },
  {
    endpoint: 'GET /api/ranking-carrera/datos',
    icono: 'lucide:trophy',
    nombre: 'RankingCarrera',
    ruta: 'ranking-carrera',
    titulo: 'Ranking por carrera',
  },
  {
    endpoint: 'GET /api/tipos-proyecto',
    icono: 'lucide:shapes',
    nombre: 'TipoProyecto',
    ruta: 'tipo-proyecto',
    titulo: 'Tipos de proyecto',
  },
  {
    endpoint: 'GET /api/categorias-criterio',
    icono: 'lucide:folder-tree',
    nombre: 'CategoriaCriterio',
    ruta: 'categoria-criterio',
    titulo: 'Categorías de criterio',
  },
  {
    endpoint: 'GET /api/preguntas',
    icono: 'lucide:message-circle-question',
    nombre: 'Pregunta',
    ruta: 'pregunta',
    titulo: 'Preguntas',
  },
  {
    endpoint: 'GET /api/ponderaciones',
    icono: 'lucide:scale',
    nombre: 'Ponderacion',
    ruta: 'ponderacion',
    titulo: 'Ponderaciones',
  },
]);

/**
 * Configuración de una actividad: viven como pasos de «Mi actividad»
 * (`views/semfa/actividad`), así que no van en el menú. Las rutas se conservan
 * para los enlaces directos.
 */
const configuracion = rutas(
  'Config',
  [
  {
    endpoint: 'GET /api/jurados',
    icono: 'lucide:clipboard-check',
    nombre: 'Jurado',
    ruta: 'jurado',
    titulo: 'Jurados',
  },
  {
    endpoint: 'GET /api/participantes',
    icono: 'lucide:user-round',
    nombre: 'Participante',
    ruta: 'participante',
    titulo: 'Participantes',
  },
  {
    endpoint: 'GET /api/categorias-actividad',
    icono: 'lucide:layers',
    nombre: 'CategoriaActividad',
    ruta: 'categoria-actividad',
    titulo: 'Categorías de la actividad',
  },
  {
    endpoint: 'GET /api/inscripciones',
    icono: 'lucide:file-signature',
    nombre: 'Inscripcion',
    ruta: 'inscripcion',
    titulo: 'Inscripciones',
  },
  {
    endpoint: 'GET /api/rubricas',
    icono: 'lucide:table-properties',
    nombre: 'Rubrica',
    ruta: 'rubrica',
    titulo: 'Rúbricas',
  },
  {
    endpoint: 'GET /api/rubricas-criterio',
    icono: 'lucide:rows-3',
    nombre: 'RubricaCriterio',
    ruta: 'rubrica-criterio',
    titulo: 'Criterios de rúbrica',
  },
  {
    descripcion:
      'Asigna un jurado a una actividad, a una categoría de actividad, o a ambas.',
    endpoint: 'GET /api/jurado-asignaciones',
    icono: 'lucide:user-round-check',
    nombre: 'JuradoAsignacion',
    ruta: 'jurado-asignacion',
    titulo: 'Asignación de jurados',
  },
  ],
  true,
);

/**
 * App del jurado: fuera de `BasicLayout` (`noBasicLayout`), sin sidebar, pestañas
 * ni migas; solo `layouts/jurado.vue` con su nombre y «Salir». Pensada para el
 * celular. El inicio es la lista de participantes; un toque abre la hoja.
 */
const juradoApp: RouteRecordRaw = {
  component: () => import('#/layouts/jurado.vue'),
  meta: {
    authority: [ROLES.JURADO],
    hideInMenu: true,
    noBasicLayout: true,
    title: 'Jurado',
  },
  name: 'JuradoApp',
  path: '/jurado',
  redirect: '/jurado/participantes',
  children: [
    {
      component: () => import('#/views/semfa/jurado/mis-evaluaciones.vue'),
      meta: {
        authority: [ROLES.JURADO],
        endpoint: 'GET /api/jurado/tablero',
        title: 'Mis evaluaciones',
      },
      name: 'JuradoParticipantes',
      path: 'participantes',
    },
    {
      component: () => import('#/views/semfa/jurado/evaluar.vue'),
      meta: {
        authority: [ROLES.JURADO],
        endpoint: 'GET /api/jurado/categorias/{c}/participantes/{p}/evaluacion',
        title: 'Evaluar',
      },
      name: 'JuradoEvaluar',
      path: 'evaluar/:categoriaId/:participanteId',
    },
    // Flujos de otros tipos de concurso (rúbrica de escala por actividad y
    // entrada universitaria con cronómetro). Solo por URL.
    {
      component: () => import('#/views/semfa/jurado/panel.vue'),
      meta: {
        authority: [ROLES.JURADO],
        endpoint: 'GET /api/jurado/actividades',
        title: 'Evaluación por actividad',
      },
      name: 'JuradoPorActividad',
      path: 'por-actividad',
    },
    {
      component: () => import('#/views/semfa/jurado/entrada.vue'),
      meta: {
        authority: [ROLES.JURADO],
        endpoint: 'GET /api/jurado/entrada/{actId}/datos',
        title: 'Entrada universitaria',
      },
      name: 'JuradoEntrada',
      path: 'entrada',
    },
  ],
};


/**
 * Pantalla de transmisión (TV) de los resultados: a pantalla completa, fuera de
 * `BasicLayout`. Se abre en otra pestaña desde «Resultados y reportes».
 */

const routes: RouteRecordRaw[] = [
  {
    meta: {
      icon: 'lucide:layout-dashboard',
      order: -1,
      title: 'SEMFA',
    },
    name: 'Semfa',
    path: '/semfa',
    redirect: '/semfa/admin',
    children: [
      {
        meta: {
          authority: [ROLES.ADMIN],
          icon: 'lucide:gauge',
          title: 'Panel de evaluación',
        },
        name: 'SemfaAdmin',
        path: 'admin',
        component: () => import('#/views/semfa/admin/dashboard.vue'),
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          icon: 'lucide:file-chart-column',
          title: 'Resultados y reportes',
        },
        name: 'SemfaReportes',
        path: 'reportes',
        component: () => import('#/views/semfa/reportes/index.vue'),
      },
      {
        meta: {
          authority: [ROLES.COORDINADOR],
          icon: 'lucide:timer',
          title: 'Coordinación',
        },
        name: 'SemfaCoordinador',
        path: 'coordinador',
        component: () => import('#/views/semfa/coordinador/control.vue'),
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          // Los pasos van en `?paso=`: una sola pestaña para todos.
          fullPathKey: false,
          icon: 'lucide:trophy',
          title: 'Mi actividad',
        },
        name: 'SemfaMiActividad',
        path: 'actividad',
        component: () => import('#/views/semfa/actividad/index.vue'),
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          icon: 'lucide:calendar-days',
          title: 'Actividades',
        },
        name: 'SemfaActividades',
        path: 'actividades',
        component: () => import('#/views/semfa/administracion/actividad/index.vue'),
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          icon: 'lucide:library',
          title: 'Catálogos',
        },
        name: 'SemfaCatalogos',
        path: 'catalogos',
        children: catalogos,
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          icon: 'lucide:graduation-cap',
          title: 'EXPOINNOVA (feria)',
        },
        name: 'SemfaExpoinnova',
        path: 'expoinnova',
        children: expoinnova,
      },
      {
        meta: {
          authority: [ROLES.ADMIN],
          hideInMenu: true,
          title: 'Configuración de la actividad',
        },
        name: 'SemfaConfiguracion',
        path: 'configuracion',
        children: configuracion,
      },
    ],
  },
  juradoApp,
];

export default routes;
