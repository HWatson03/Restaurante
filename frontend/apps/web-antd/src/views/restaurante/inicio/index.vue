<script lang="ts" setup>
import { computed, onMounted, ref, watch } from 'vue';
import { RouterLink } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { Button, Tag } from 'ant-design-vue';

import * as apiAcceso from '#/api/restaurante/acceso';
import * as apiInv from '#/api/restaurante/inventario';
import * as apiRep from '#/api/restaurante/reportes';
import plato from '#/assets/plato.svg';
import { useSesionStore } from '#/store/sesion';
import {
  formatearFechaHora,
  formatearMonto,
  hoyISO,
  intentar,
} from '#/utils/restaurante';

defineOptions({ name: 'Inicio' });

const sesion = useSesionStore();
const sucursales = ref<apiAcceso.SucursalRespuesta[]>([]);
const catalogo = ref<apiAcceso.PermisoVista[]>([]);

const puedeReportes = computed(() => sesion.tiene('reportes.consultar'));
const puedeInventario = computed(() => sesion.tiene('inventario.consultar'));
const mostrarResumenGerencial = computed(
  () => puedeReportes.value || puedeInventario.value,
);

const cargandoResumen = ref(false);
const errorVentas = ref(false);
const errorCajas = ref(false);
const errorAlertas = ref(false);
const actualizadoEn = ref<null | string>(null);
const ventasHoy = ref<{ cantidad: number; neto: number } | null>(null);
const cajasHoy = ref<{ conDiferencia: number; total: number } | null>(null);
const alertasStock = ref<null | number>(null);
let versionResumen = 0;

async function cargarResumenGerencial() {
  const idSucursal = sesion.idSucursal;
  if (idSucursal === null || !mostrarResumenGerencial.value) {
    ventasHoy.value = null;
    cajasHoy.value = null;
    alertasStock.value = null;
    return;
  }
  const version = ++versionResumen;
  const hoy = hoyISO();
  cargandoResumen.value = true;
  errorVentas.value = false;
  errorCajas.value = false;
  errorAlertas.value = false;

  const [repVentas, repCajas, listaAlertas] = await Promise.all([
    puedeReportes.value
      ? intentar(() =>
          apiRep.informe<apiRep.VentaDia>('ventas', {
            desde: hoy,
            hasta: hoy,
            idSucursal,
          }),
        )
      : Promise.resolve(undefined),
    puedeReportes.value
      ? intentar(() =>
          apiRep.informe<apiRep.CajaVista>('cajas', {
            desde: hoy,
            hasta: hoy,
            idSucursal,
          }),
        )
      : Promise.resolve(undefined),
    puedeInventario.value
      ? intentar(() => apiInv.listarAlertas(idSucursal))
      : Promise.resolve(undefined),
  ]);

  if (version !== versionResumen || idSucursal !== sesion.idSucursal) return;

  if (puedeReportes.value) {
    if (repVentas) {
      ventasHoy.value = {
        cantidad: repVentas.filas.reduce((s, f) => s + Number(f.cantidadVentas ?? 0), 0),
        neto: repVentas.filas.reduce((s, f) => s + Number(f.ventasNetas ?? 0), 0),
      };
    } else {
      errorVentas.value = true;
      ventasHoy.value = null;
    }

    if (repCajas) {
      cajasHoy.value = {
        conDiferencia: repCajas.filas.filter(
          (f) => f.diferencia !== null && Number(f.diferencia) !== 0,
        ).length,
        total: repCajas.filas.length,
      };
    } else {
      errorCajas.value = true;
      cajasHoy.value = null;
    }
  }

  if (puedeInventario.value) {
    if (listaAlertas) {
      alertasStock.value = listaAlertas.length;
    } else {
      errorAlertas.value = true;
      alertasStock.value = null;
    }
  }

  actualizadoEn.value = new Date().toISOString();
  cargandoResumen.value = false;
}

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
    titulo: 'Cocina y despacho',
    descripcion: 'Controla tandas, existencias preparadas y pedidos pendientes.',
    icono: 'lucide:chef-hat',
    ruta: '/cocina',
    permisos: ['cocina.consultar'],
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

async function cargarDatosInicio() {
  if (sesion.tiene('sucursales.administrar')) {
    sucursales.value = (await intentar(apiAcceso.listarSucursales)) ?? [];
  }
  if (sesion.tiene('roles.administrar')) {
    catalogo.value = (await intentar(apiAcceso.catalogoPermisos)) ?? [];
  }
  void cargarResumenGerencial();
}

watch(
  () => sesion.idSucursal,
  () => {
    void cargarResumenGerencial();
  },
);

onMounted(() => {
  void cargarDatosInicio();
});
</script>

<template>
  <div class="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
    <header class="bienvenida">
      <img :src="plato" alt="" />
      <div class="sucursal">
        <IconifyIcon icon="lucide:store" aria-hidden="true" />
        {{ nombreSucursal }}
      </div>
      <h1 class="break-words">
        {{
          sesion.identidad?.nombreUsuario
            ? `Bienvenido, ${sesion.identidad.nombreUsuario}`
            : 'Bienvenido'
        }}
      </h1>
      <RouterLink
        v-if="operacionVisible[0]"
        :to="operacionVisible[0].ruta"
        class="atajo"
      >
        {{ operacionVisible[0].titulo }}
        <IconifyIcon icon="lucide:arrow-up-right" aria-hidden="true" />
      </RouterLink>
    </header>

    <section
      v-if="mostrarResumenGerencial"
      aria-labelledby="inicio-indicadores"
      class="space-y-3"
    >
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 id="inicio-indicadores" class="text-lg font-semibold">
            Resumen del día · {{ nombreSucursal }}
          </h2>
          <p v-if="actualizadoEn" class="text-xs text-muted-foreground">
            Actualizado: {{ formatearFechaHora(actualizadoEn) }}
          </p>
        </div>
        <Button
          size="small"
          :loading="cargandoResumen"
          @click="cargarResumenGerencial"
        >
          Actualizar indicadores
        </Button>
      </div>
      <div class="indicadores-inicio grid gap-4">
        <RouterLink
          v-if="puedeReportes"
          to="/reportes"
          class="tarjeta-indicador"
        >
          <span class="text-xs font-medium text-muted-foreground">Ventas netas hoy</span>
          <strong class="text-2xl font-bold">
            <template v-if="cargandoResumen && !ventasHoy">Cargando…</template>
            <template v-else-if="errorVentas">Sin datos</template>
            <template v-else>{{ formatearMonto(ventasHoy?.neto ?? 0) }}</template>
          </strong>
          <span class="text-xs text-muted-foreground">
            <template v-if="errorVentas">No se pudo consultar el reporte.</template>
            <template v-else-if="ventasHoy">{{ ventasHoy.cantidad }} ventas · Ver reporte</template>
            <template v-else>Consultando jornada actual…</template>
          </span>
        </RouterLink>

        <RouterLink
          v-if="puedeReportes"
          to="/reportes"
          class="tarjeta-indicador"
        >
          <span class="text-xs font-medium text-muted-foreground">Turnos de caja hoy</span>
          <strong class="text-2xl font-bold">
            <template v-if="cargandoResumen && !cajasHoy">Cargando…</template>
            <template v-else-if="errorCajas">Sin datos</template>
            <template v-else>{{ cajasHoy?.total ?? 0 }}</template>
          </strong>
          <span class="text-xs text-muted-foreground">
            <template v-if="errorCajas">No se pudo consultar cierres.</template>
            <template v-else-if="cajasHoy">
              {{
                cajasHoy.conDiferencia
                  ? `${cajasHoy.conDiferencia} con diferencia · Revisar`
                  : 'Sin diferencias registradas'
              }}
            </template>
            <template v-else>Consultando turnos…</template>
          </span>
        </RouterLink>

        <RouterLink
          v-if="puedeInventario"
          to="/inventario"
          class="tarjeta-indicador"
        >
          <span class="text-xs font-medium text-muted-foreground">Alertas de inventario</span>
          <strong class="text-2xl font-bold">
            <template v-if="cargandoResumen && alertasStock === null">Cargando…</template>
            <template v-else-if="errorAlertas">Sin datos</template>
            <template v-else>{{ alertasStock ?? 0 }}</template>
          </strong>
          <span class="text-xs text-muted-foreground">
            <template v-if="errorAlertas">No se pudieron cargar alertas.</template>
            <template v-else-if="alertasStock === 0">Sin alertas activas</template>
            <template v-else-if="alertasStock !== null">Revisar stock y vencimientos</template>
            <template v-else>Consultando inventario…</template>
          </span>
        </RouterLink>
      </div>
    </section>

    <section v-if="operacionVisible.length > 1" aria-labelledby="inicio-operacion">
      <h2 id="inicio-operacion" class="mb-3 text-lg font-semibold">
        Operación diaria
      </h2>
      <div class="acciones grid gap-4">
        <RouterLink
          v-for="acceso in operacionVisible.slice(1)"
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
      <div class="acciones grid gap-3">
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

<style scoped>
.bienvenida {
  position: relative;
  overflow: hidden;
  padding: clamp(24px, 4vw, 48px);
  padding-right: 35%;
  border-radius: 24px;
  background: radial-gradient(circle at 90% 50%, var(--sistema-color), var(--sistema-fondo) 46%, #161616);
  color: white;
}

.bienvenida img {
  position: absolute;
  top: 50%;
  right: -2%;
  width: 38%;
  max-height: 125%;
  transform: translateY(-50%) rotate(-12deg);
  pointer-events: none;
}

.sucursal,
.atajo {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 650;
}

.sucursal {
  color: hsl(0 0% 100% / 90%);
  overflow-wrap: anywhere;
}

.bienvenida h1 {
  margin: 10px 0 0;
  color: inherit;
  font-size: clamp(26px, 3.6vw, 44px);
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 1.12;
}

.atajo {
  margin-top: 22px;
  padding: 12px 18px;
  border-radius: 12px;
  background: var(--sistema-color);
  color: var(--sistema-contraste);
}

.atajo:hover {
  background: var(--sistema-hover);
}

.atajo:focus-visible {
  outline-color: white;
}

.acciones {
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 270px), 1fr));
}

.indicadores-inicio {
  grid-template-columns: repeat(auto-fit, minmax(min(100%, 220px), 1fr));
}

.tarjeta-indicador {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px;
  border: 1px solid hsl(var(--border));
  border-radius: 16px;
  background: hsl(var(--card));
  color: hsl(var(--foreground));
  box-shadow: var(--sistema-sombra);
  font-variant-numeric: tabular-nums;
  transition: border-color 0.15s;
}

.tarjeta-indicador:hover {
  border-color: hsl(var(--primary));
}

.acciones a {
  min-height: 72px;
  border-radius: 16px;
  box-shadow: var(--sistema-sombra);
}

@media (max-width: 600px) {
  .bienvenida {
    padding: 22px;
  }

  .bienvenida img {
    display: none;
  }
}
</style>
