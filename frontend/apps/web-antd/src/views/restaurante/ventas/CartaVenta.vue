<script lang="ts" setup>
import type { Categoria, Producto, Variante } from '#/api/restaurante/catalogo';
import type { CanalVenta } from '#/api/restaurante/ventas';

import { computed, ref } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Alert, Button, Card, Input, Segmented, Tag } from 'ant-design-vue';

import { iconoProducto } from '#/utils/iconos-producto';
import { formatearMonto } from '#/utils/restaurante';
import { agruparVariantes } from '#/utils/venta';

const props = defineProps<{
  cantidades: Map<number, number>;
  canal: CanalVenta;
  cargando: boolean;
  categorias: Categoria[];
  deshabilitado: boolean;
  error: boolean;
  puedeAgregar: boolean;
  puedeEditarMenu?: boolean;
  productos: Producto[];
  reserva: boolean;
  saldos: Map<number, string>;
  tienePedido: boolean;
}>();
const emit = defineEmits<{
  actualizar: [];
  agregar: [producto: Producto, variante: Variante];
  alternarAgotado: [producto: Producto];
  'update:canal': [canal: CanalVenta];
}>();
const busqueda = ref('');
const categoria = ref<number | 'sin' | 'todas'>('todas');
const normalizar = (texto: string) => texto.normalize('NFD').replaceAll(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es').trim();
const filtros = computed(() => [
  { nombre: 'Todos', valor: 'todas' as const },
  ...props.categorias.filter((c) => props.productos.some((p) => p.idCategoriaMenu === c.idCategoriaMenu)).map((c) => ({ nombre: c.nombre, valor: c.idCategoriaMenu })),
  ...(props.productos.some((p) => p.idCategoriaMenu === null) ? [{ nombre: 'Sin categoría', valor: 'sin' as const }] : []),
]);
const visibles = computed(() => {
  const terminos = normalizar(busqueda.value).split(/\s+/).filter(Boolean);
  return props.productos.filter((p) => {
    if (categoria.value !== 'todas' && (categoria.value === 'sin' ? p.idCategoriaMenu !== null : p.idCategoriaMenu !== categoria.value)) return false;
    const grupo = props.categorias.find((c) => c.idCategoriaMenu === p.idCategoriaMenu)?.nombre ?? '';
    const texto = normalizar(`${p.nombre} ${grupo} ${p.variantes.filter((v) => v.activa).map((v) => v.nombre).join(' ')}`);
    return terminos.every((t) => texto.includes(t));
  });
});
function precio(v: Variante) { return props.canal === 'SALON' ? v.precioSalon : v.precioDelivery; }
function estado(p: Producto, v: Variante) {
  if (p.agotado || v.agotado) return 'Agotado';
  if (precio(v) === null) return 'Sin precio';
  if (!props.reserva && props.saldos.get(v.idVarianteProducto) === 'Sin piezas libres') return 'Sin piezas libres';
  return '';
}
function agregar(p: Producto, v: Variante) {
  if (!props.deshabilitado && props.puedeAgregar && !estado(p, v)) emit('agregar', p, v);
}
</script>

<template>
  <Card class="carta-venta">
    <template #title><div class="flex items-center gap-2"><IconifyIcon icon="lucide:utensils" class="size-5 text-primary" aria-hidden="true" /><span>Carta</span></div></template>
    <template #extra><Button :loading="cargando" :disabled="deshabilitado" aria-label="Actualizar carta" title="Actualizar carta" @click="emit('actualizar')"><template #icon><IconifyIcon icon="lucide:refresh-cw" /></template></Button></template>
    <div class="space-y-4">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <Segmented :value="canal" :options="[{ label: 'Salón', value: 'SALON' }, { label: 'Delivery', value: 'DELIVERY' }]" :disabled="tienePedido || deshabilitado" aria-label="Canal de venta" @change="(valor) => emit('update:canal', valor as CanalVenta)" />
        <span class="text-xs text-muted-foreground">Elige una variante para añadirla al pedido.</span>
      </div>
      <Input v-model:value="busqueda" size="large" allow-clear placeholder="Buscar producto o variante…" aria-label="Buscar en la carta" @keydown.enter.prevent>
        <template #prefix><IconifyIcon icon="lucide:search" class="size-5 text-muted-foreground" aria-hidden="true" /></template>
      </Input>
      <div class="categorias" role="group" aria-label="Categorías de la carta">
        <button v-for="filtro in filtros" :key="filtro.valor" type="button" :aria-pressed="categoria === filtro.valor" class="filtro-categoria" :class="{ activo: categoria === filtro.valor }" @click="categoria = filtro.valor">{{ filtro.nombre }}</button>
      </div>
      <Alert v-if="!puedeAgregar" type="info" show-icon message="Puedes consultar la carta. Para armar y cobrar pedidos necesitas el permiso de cobro." />
      <div v-if="cargando" class="estado-carta" role="status"><IconifyIcon icon="lucide:loader-circle" class="size-7 animate-spin text-primary" aria-hidden="true" /><p>Cargando carta…</p></div>
      <div v-else-if="error" class="estado-carta" role="alert"><p>No se pudo cargar la carta.</p><Button @click="emit('actualizar')">Reintentar</Button></div>
      <div v-else-if="!productos.length" class="estado-carta"><IconifyIcon icon="lucide:utensils" class="size-9 text-muted-foreground" aria-hidden="true" /><p>No hay productos vendibles disponibles.</p></div>
      <div v-else-if="!visibles.length" class="estado-carta"><p>No hay coincidencias para estos filtros.</p><Button @click="busqueda = ''; categoria = 'todas'">Limpiar filtros</Button></div>
      <div v-else class="rejilla-productos">
        <article v-for="producto in visibles" :key="producto.idProducto" class="producto-carta" :class="{ 'producto-agotado': producto.agotado }">
          <header class="cabecera-plato">
            <span class="icono-producto"><IconifyIcon :icon="iconoProducto(producto.icono)" class="size-8" aria-hidden="true" /></span>
            <div class="min-w-0 flex-1">
              <h3 class="min-w-0 break-words font-semibold">{{ producto.nombre }}</h3>
              <Tag v-if="producto.agotado" color="red" class="mt-1">Agotado</Tag>
            </div>
            <Button
              v-if="puedeEditarMenu"
              size="small"
              :disabled="deshabilitado"
              :title="producto.agotado ? `Restituir ${producto.nombre}` : `Marcar ${producto.nombre} como agotado`"
              :aria-label="producto.agotado ? `Restituir ${producto.nombre}` : `Marcar ${producto.nombre} como agotado`"
              @click="emit('alternarAgotado', producto)"
            >
              {{ producto.agotado ? 'Restituir' : 'Agotar' }}
            </Button>
          </header>
          <div v-for="grupo in agruparVariantes(producto.variantes)" :key="grupo.tamano" class="space-y-2">
            <p v-if="grupo.tamano" class="text-xs font-medium text-muted-foreground">{{ grupo.tamano }}</p>
            <button v-for="{ etiqueta, variante } in grupo.opciones" :key="variante.idVarianteProducto" type="button" class="opcion-carta" :class="{ elegida: cantidades.has(variante.idVarianteProducto) }" :disabled="deshabilitado || !puedeAgregar || !!estado(producto, variante)" :aria-label="`Agregar ${producto.nombre}, ${etiqueta}`" @click="agregar(producto, variante)">
              <span class="flex min-w-0 flex-1 flex-col items-start gap-1">
                <span class="break-words text-sm font-medium">{{ etiqueta === 'Regular' && producto.variantes.filter(v => v.activa).length === 1 ? 'Agregar al pedido' : etiqueta }}</span>
                <strong class="text-base">{{ estado(producto, variante) || formatearMonto(precio(variante)) }}</strong>
                <span v-if="saldos.has(variante.idVarianteProducto) && !estado(producto, variante)" class="disponibilidad">{{ saldos.get(variante.idVarianteProducto) }}</span>
              </span>
              <span v-if="cantidades.has(variante.idVarianteProducto)" class="cantidad-elegida" :aria-label="`${cantidades.get(variante.idVarianteProducto)} en el pedido`">{{ cantidades.get(variante.idVarianteProducto) }}</span>
              <IconifyIcon v-else icon="lucide:plus" class="size-5 shrink-0 text-primary" aria-hidden="true" />
            </button>
          </div>
          <p v-if="!producto.variantes.some(v => v.activa)" class="text-sm text-muted-foreground">Sin variantes activas</p>
        </article>
      </div>
      <p v-if="!cargando && !error" class="text-xs text-muted-foreground" role="status">{{ visibles.length }} de {{ productos.length }} productos</p>
    </div>
  </Card>
</template>

<style scoped>
.carta-venta {
  min-width: 0;
  container-type: inline-size;
}

.carta-venta :deep(.ant-card-body) {
  padding: clamp(12px, 3cqi, 20px);
}

.categorias {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 4px;
  scrollbar-width: thin;
}

.filtro-categoria {
  flex-shrink: 0;
  max-width: 100%;
  overflow-wrap: anywhere;
  min-height: 44px;
  padding: 6px 16px;
  border: 1px solid hsl(var(--border));
  border-radius: 999px;
  font-size: 14px;
  font-weight: 600;
  background: hsl(var(--background));
}

.filtro-categoria.activo {
  border-color: var(--sistema-color);
  color: var(--sistema-contraste);
  background: var(--sistema-color);
}

.cabecera-plato {
  margin-inline: -10px;
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 76px;
  padding: 12px;
  background: var(--sistema-suave);
  border-radius: 14px 14px 0 0;
}

.cabecera-plato h3 {
  min-width: 0;
  overflow-wrap: anywhere;
  font-size: 16px;
  line-height: 1.25;
}

.opcion-carta strong {
  color: var(--sistema-acento);
  font-size: 18px;
  font-weight: 750;
}

.opcion-carta:disabled strong {
  color: inherit;
}

.disponibilidad {
  color: hsl(var(--muted-foreground));
  font-size: 12px;
  line-height: 1.3;
}

.filtro-categoria:focus-visible, .opcion-carta:focus-visible { outline: 2px solid hsl(var(--primary)); outline-offset: 2px; }
.estado-carta { display: flex; min-height: 220px; flex-direction: column; align-items: center; justify-content: center; gap: 12px; color: hsl(var(--muted-foreground)); text-align: center; }
.rejilla-productos { display: grid; max-height: min(64dvh, 720px); grid-template-columns: repeat(auto-fill, minmax(min(100%, 210px), 1fr)); align-items: start; gap: 12px; padding: 3px; overflow-y: auto; overscroll-behavior: contain; }
.producto-carta { display: flex; min-width: 0; flex-direction: column; gap: 10px; padding: 0 10px 10px; border: 1px solid hsl(var(--border)); border-radius: 15px; box-shadow: var(--sistema-sombra); }
.producto-agotado { opacity: 0.72; }
.icono-producto { display: flex; flex: 0 0 48px; align-items: center; justify-content: center; height: 48px; border-radius: 50%; color: var(--sistema-acento); background: hsl(var(--background)); }
.opcion-carta { display: flex; min-height: 76px; align-items: center; gap: 10px; padding: 12px; border: 1px solid hsl(var(--primary) / 25%); border-radius: 10px; text-align: left; background: hsl(var(--background)); transition: border-color .15s, background .15s; }
.opcion-carta:hover:not(:disabled), .opcion-carta.elegida { border-color: hsl(var(--primary)); background: hsl(var(--primary) / 6%); }
.opcion-carta:disabled { cursor: not-allowed; background: hsl(var(--muted)); }
.cantidad-elegida { display: flex; min-width: 32px; height: 32px; align-items: center; justify-content: center; padding: 0 6px; border-radius: 999px; color: hsl(var(--primary-foreground)); background: hsl(var(--primary)); }
</style>
