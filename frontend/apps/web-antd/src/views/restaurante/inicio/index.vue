<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';
import { RouterLink } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { Tag } from 'ant-design-vue';

import * as apiAcceso from '#/api/restaurante/acceso';
import { useSesionStore } from '#/store/sesion';
import { intentar } from '#/utils/restaurante';

defineOptions({ name: 'Inicio' });

const sesion = useSesionStore();
const sucursales = ref<apiAcceso.SucursalRespuesta[]>([]);
const catalogo = ref<apiAcceso.PermisoVista[]>([]);

const nombreSucursal = computed(
  () =>
    sucursales.value.find((s) => s.idSucursal === sesion.idSucursal)?.nombre ??
    `Sucursal #${sesion.idSucursal ?? '—'}`,
);

const accesosOperacion = computed(() => [
  {
    titulo: sesion.tiene('ventas.cobrar')
      ? 'Registrar una venta'
      : 'Consultar ventas',
    descripcion: sesion.tiene('ventas.cobrar')
      ? 'Abre el punto de venta para tomar un pedido y cobrarlo.'
      : 'Abre el punto de venta para revisar las ventas del turno.',
    icono: 'lucide:shopping-cart',
    ruta: '/ventas',
    permisos: ['ventas.consultar'],
  },
  {
    titulo: 'Revisar caja y gastos',
    descripcion: 'Revisa el turno de caja y los gastos de la sucursal.',
    icono: 'lucide:wallet',
    ruta: '/caja',
    permisos: ['caja.abrir', 'caja.cerrar', 'caja.retiros', 'gastos.consultar'],
  },
  {
    titulo: 'Consultar existencias',
    descripcion: 'Revisa el stock, los movimientos y las alertas de inventario.',
    icono: 'lucide:boxes',
    ruta: '/inventario',
    permisos: ['inventario.consultar'],
  },
]);

const otrosAccesos = [
  {
    titulo: 'Ver productos y menú',
    icono: 'lucide:utensils',
    ruta: '/catalogo/productos',
    permisos: ['menu.consultar'],
  },
  {
    titulo: 'Consultar reportes',
    icono: 'lucide:bar-chart-3',
    ruta: '/reportes',
    permisos: ['reportes.consultar'],
  },
  {
    titulo: 'Consultar usuarios',
    icono: 'lucide:users',
    ruta: '/administracion/usuarios',
    permisos: ['usuarios.consultar'],
  },
  {
    titulo: 'Administrar roles y permisos',
    icono: 'lucide:key-round',
    ruta: '/administracion/roles',
    permisos: ['roles.administrar'],
  },
];

const operacionVisible = computed(() =>
  accesosOperacion.value.filter((acceso) =>
    sesion.tieneAlguno(acceso.permisos),
  ),
);
const otrosVisibles = computed(() =>
  otrosAccesos.filter((acceso) => sesion.tieneAlguno(acceso.permisos)),
);

const nombresModulos: Record<string, string> = {
  catalogos: 'Catálogos',
  menu: 'Menú',
};

/** Permisos efectivos agrupados por módulo, con su nombre legible del catálogo. */
const permisosPorModulo = computed(() => {
  const nombres = new Map(catalogo.value.map((p) => [p.codigo, p.nombre]));
  const grupos = new Map<string, string[]>();
  for (const codigo of sesion.permisos) {
    const modulo = codigo.split('.')[0] ?? codigo;
    const lista = grupos.get(modulo) ?? [];
    lista.push(nombres.get(codigo) ?? codigo);
    grupos.set(modulo, lista);
  }
  return [...grupos]
    .map(([modulo, permisos]) => ({
      modulo,
      nombre: nombresModulos[modulo] ?? modulo,
      permisos: permisos.sort((a, b) => a.localeCompare(b, 'es')),
    }))
    .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'));
});

onMounted(async () => {
  if (sesion.tiene('sucursales.administrar')) {
    sucursales.value = (await intentar(apiAcceso.listarSucursales)) ?? [];
  }
  if (sesion.tiene('roles.administrar')) {
    catalogo.value = (await intentar(apiAcceso.catalogoPermisos)) ?? [];
  }
});
</script>

<template>
  <div class="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
    <header class="rounded-xl border border-border bg-card p-5 sm:p-6">
      <h1 class="break-words text-2xl font-semibold text-foreground">
        {{
          sesion.identidad?.nombreUsuario
            ? `Bienvenido, ${sesion.identidad.nombreUsuario}`
            : 'Bienvenido'
        }}
      </h1>
      <p class="mt-2 flex items-center gap-2 text-sm text-muted-foreground">
        <IconifyIcon
          aria-hidden="true"
          class="size-4 shrink-0"
          icon="lucide:store"
        />
        <span>Sucursal activa: {{ nombreSucursal }}</span>
      </p>
    </header>

    <section v-if="operacionVisible.length" aria-labelledby="inicio-operacion">
      <h2 id="inicio-operacion" class="mb-3 text-lg font-semibold">
        Operación diaria
      </h2>
      <div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <RouterLink
          v-for="acceso in operacionVisible"
          :key="acceso.ruta"
          :to="acceso.ruta"
          class="group flex items-start gap-3 rounded-xl border border-border bg-card p-4 text-foreground transition-colors hover:border-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary sm:p-5"
        >
          <span
            class="grid size-10 shrink-0 place-items-center rounded-lg bg-primary/10 text-primary"
          >
            <IconifyIcon
              aria-hidden="true"
              class="size-5"
              :icon="acceso.icono"
            />
          </span>
          <span class="min-w-0 flex-1">
            <span class="block font-semibold group-hover:text-primary">{{
              acceso.titulo
            }}</span>
            <span class="mt-1 block text-sm text-muted-foreground">{{
              acceso.descripcion
            }}</span>
          </span>
          <IconifyIcon
            aria-hidden="true"
            class="mt-1 size-4 shrink-0 text-primary"
            icon="lucide:arrow-right"
          />
        </RouterLink>
      </div>
    </section>

    <section v-if="otrosVisibles.length" aria-labelledby="inicio-gestion">
      <h2 id="inicio-gestion" class="mb-3 text-lg font-semibold">
        Gestión y consultas
      </h2>
      <div class="grid gap-3 sm:grid-cols-2">
        <RouterLink
          v-for="acceso in otrosVisibles"
          :key="acceso.ruta"
          :to="acceso.ruta"
          class="flex items-center gap-3 rounded-lg border border-border bg-card p-4 text-sm font-medium text-foreground transition-colors hover:border-primary hover:text-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          <IconifyIcon
            aria-hidden="true"
            class="size-5 shrink-0"
            :icon="acceso.icono"
          />
          <span class="min-w-0 flex-1">{{ acceso.titulo }}</span>
          <IconifyIcon
            aria-hidden="true"
            class="size-4 shrink-0"
            icon="lucide:chevron-right"
          />
        </RouterLink>
      </div>
    </section>

    <p
      v-if="!sesion.permisos.length"
      class="rounded-lg border border-border bg-card p-4 text-sm"
    >
      No tiene permisos asignados en esta sucursal. Consulte con un
      administrador.
    </p>
    <details v-else class="rounded-lg border border-border bg-card">
      <summary
        class="cursor-pointer rounded-lg px-4 py-3 text-sm font-medium focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary"
      >
        Sus permisos en esta sucursal
        <span class="ml-2 text-muted-foreground">
          {{ sesion.permisos.length }} en total
        </span>
      </summary>
      <div
        class="grid items-start gap-3 border-t border-border p-4 sm:grid-cols-2 xl:grid-cols-3"
      >
        <div
          v-for="grupo in permisosPorModulo"
          :key="grupo.modulo"
          class="min-w-0 rounded-lg border border-border bg-background/50 p-3"
        >
          <h3
            class="mb-2 flex items-center justify-between gap-2 text-sm font-semibold"
          >
            <span class="capitalize">{{ grupo.nombre }}</span>
            <span class="text-xs font-normal text-muted-foreground">{{
              grupo.permisos.length
            }}</span>
          </h3>
          <div class="flex flex-wrap gap-1.5">
            <Tag
              v-for="permiso in grupo.permisos"
              :key="permiso"
              class="m-0 max-w-full whitespace-normal break-words"
            >
              {{ permiso }}
            </Tag>
          </div>
        </div>
      </div>
    </details>
  </div>
</template>
