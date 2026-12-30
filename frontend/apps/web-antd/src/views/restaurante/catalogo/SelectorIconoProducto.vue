<script lang="ts" setup>
import type { GrupoIconoProducto } from '#/utils/iconos-producto';

import { computed, nextTick, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { createReusableTemplate, useMediaQuery } from '@vueuse/core';
import { Button, Input, Popover, Select } from 'ant-design-vue';

import {
  filtrarIconosProducto,
  GRUPOS_ICONOS_PRODUCTO,
  ICONO_PRODUCTO_PREDETERMINADO,
  ICONOS_PRODUCTO,
  iconoProducto,
} from '#/utils/iconos-producto';

const props = defineProps<{
  compacto?: boolean;
  disabled?: boolean;
  idPanel?: string;
  modelValue: null | string;
}>();

const emit = defineEmits<{
  'update:modelValue': [valor: null | string];
}>();

const [DefinirOpciones, OpcionesIcono] = createReusableTemplate();
const pantallaAncha = useMediaQuery('(min-width: 640px)');
const botonCambiar = ref<{ $el: HTMLButtonElement }>();
const buscador = ref<{ focus: () => void }>();
const desplegado = ref(false);
const busqueda = ref('');
const grupo = ref<'' | GrupoIconoProducto>('');
const listaOpciones = ref<HTMLElement>();
const opcionesVisibles = computed(() => filtrarIconosProducto(busqueda.value, grupo.value));
const seleccionActual = computed(() => ICONOS_PRODUCTO.find((opcion) => opcion.icono === props.modelValue));
const opcionesGrupo = [
  { label: 'Todos los grupos', value: '' },
  ...GRUPOS_ICONOS_PRODUCTO.map((nombre) => ({ label: nombre, value: nombre })),
];

watch([busqueda, grupo], () => {
  if (listaOpciones.value) listaOpciones.value.scrollTop = 0;
});

watch(() => props.disabled, (disabled) => {
  if (disabled) desplegado.value = false;
});

watch(desplegado, async (abierto) => {
  if (!abierto) return;
  await nextTick();
  buscador.value?.focus();
}, { flush: 'post' });

function contenedorGrupo(disparador: HTMLElement): HTMLElement {
  return disparador.closest<HTMLElement>('.ant-popover') ?? document.body;
}

function alPulsarEscape(evento: KeyboardEvent) {
  if (!props.compacto) return;
  evento.stopPropagation();
  evento.preventDefault();
  cerrarPanel();
}

function cerrarPanel() {
  desplegado.value = false;
  void nextTick(() => botonCambiar.value?.$el.focus());
}

function seleccionarIcono(valor: null | string) {
  if (props.disabled) return;
  emit('update:modelValue', valor);
  if (props.compacto) cerrarPanel();
}

function limpiarFiltros() {
  busqueda.value = '';
  grupo.value = '';
}
</script>

<template>
  <DefinirOpciones>
    <div
      :id="idPanel"
      role="group"
      aria-label="Elegir icono del artículo"
      class="space-y-3"
      :class="compacto ? 'panel-iconos-flotante' : ''"
      @keydown.esc="alPulsarEscape"
    >
      <p v-if="compacto" class="text-sm text-muted-foreground">Elige cómo reconocer este artículo. Sin selección se usará el paquete predeterminado.</p>
      <div class="grid gap-3 sm:grid-cols-2">
        <label class="grid gap-1.5 text-sm">
          <span>Buscar icono</span>
          <Input
            ref="buscador"
            v-model:value="busqueda"
            :disabled="disabled"
            aria-label="Buscar icono"
            placeholder="Ej.: arroz, botella, detergente…"
            allow-clear
            @keydown.enter.prevent
          >
            <template #prefix><IconifyIcon icon="lucide:search" class="size-4 text-muted-foreground" aria-hidden="true" /></template>
          </Input>
        </label>
        <div class="grid gap-1.5 text-sm">
          <span>Grupo</span>
          <Select v-model:value="grupo" :get-popup-container="contenedorGrupo" :disabled="disabled" :options="opcionesGrupo" aria-label="Grupo de iconos" style="width: 100%" />
        </div>
      </div>
      <button
        v-if="compacto"
        :disabled="disabled"
        type="button"
        :aria-pressed="modelValue === null"
        :class="modelValue === null ? 'border-primary bg-primary/10 text-primary' : 'border-border bg-background'"
        class="flex items-center justify-center gap-2 rounded-lg border px-3 py-2 text-sm hover:border-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
        @click="seleccionarIcono(null)"
      >
        <IconifyIcon :icon="ICONO_PRODUCTO_PREDETERMINADO" class="size-5" aria-hidden="true" />
        <span>Predeterminado</span>
      </button>
      <p class="text-xs text-muted-foreground" role="status">{{ opcionesVisibles.length }} de {{ ICONOS_PRODUCTO.length }} iconos</p>
      <div v-if="!opcionesVisibles.length" class="space-y-3 rounded-lg border border-dashed border-border px-3 py-6 text-center">
        <p class="text-sm text-muted-foreground">No hay iconos que coincidan con estos filtros.</p>
        <Button :disabled="disabled" @click="limpiarFiltros">Limpiar filtros</Button>
      </div>
      <div v-else ref="listaOpciones" role="group" aria-label="Opciones de iconos" :class="compacto ? 'max-h-40 sm:grid-cols-3' : 'max-h-64 sm:grid-cols-4'" class="grid grid-cols-2 gap-2 overflow-y-auto p-1">
        <button
          v-for="opcion in opcionesVisibles"
          :key="opcion.icono"
          :disabled="disabled"
          type="button"
          :aria-pressed="modelValue === opcion.icono"
          :class="[modelValue === opcion.icono ? 'border-primary bg-primary/10 text-primary' : 'border-border bg-background', compacto ? 'min-h-11 flex-row' : 'min-h-20 flex-col']"
          class="flex items-center justify-center gap-2 rounded-lg border p-2 text-sm hover:border-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
          @click="seleccionarIcono(opcion.icono)"
        >
          <IconifyIcon :icon="opcion.icono" :class="compacto ? 'size-5' : 'size-7'" class="shrink-0" aria-hidden="true" />
          <span>{{ opcion.nombre }}</span>
        </button>
      </div>
    </div>
  </DefinirOpciones>
  <fieldset :disabled="disabled" class="min-w-0 space-y-3 rounded-lg border border-border p-3">
    <legend class="px-1 text-sm font-semibold">Icono del artículo</legend>
    <p v-if="!compacto" class="text-sm text-muted-foreground">Elige cómo reconocer este artículo. Sin selección se usará el paquete predeterminado.</p>
    <div class="flex flex-wrap items-center justify-between gap-3 rounded-lg bg-muted/50 p-2">
      <span class="flex min-w-0 items-center gap-2 text-sm">
        <IconifyIcon :icon="iconoProducto(modelValue)" class="size-6 shrink-0 text-primary" aria-hidden="true" />
        <span>Seleccionado: <strong>{{ seleccionActual?.nombre ?? 'Predeterminado' }}</strong></span>
      </span>
      <button
        v-if="!compacto"
        type="button"
        :aria-pressed="modelValue === null"
        :class="modelValue === null ? 'border-primary bg-primary/10 text-primary' : 'border-border bg-background'"
        class="flex items-center justify-center gap-2 rounded-lg border px-3 py-2 text-sm hover:border-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
        @click="seleccionarIcono(null)"
      >
        <IconifyIcon :icon="ICONO_PRODUCTO_PREDETERMINADO" class="size-5" aria-hidden="true" />
        <span>Predeterminado</span>
      </button>
      <Popover
        v-if="compacto"
        v-model:open="desplegado"
        :trigger="disabled ? [] : ['click']"
        placement="bottomRight"
        :align="{ offset: [pantallaAncha ? 12 : 0, 10] }"
        :auto-adjust-overflow="true"
        overlay-class-name="selector-iconos-popover"
      >
        <template #content>
          <OpcionesIcono />
        </template>
        <Button
          ref="botonCambiar"
          class="!border-primary/40 !bg-primary/10 !text-primary"
          :disabled="disabled"
          :aria-expanded="desplegado"
          :aria-controls="idPanel"
          @keydown.esc.stop.prevent="cerrarPanel"
        >
          <template #icon>
            <IconifyIcon icon="lucide:palette" class="size-4" aria-hidden="true" />
          </template>
          Cambiar icono
        </Button>
      </Popover>
    </div>
    <OpcionesIcono v-if="!compacto" />
  </fieldset>
</template>

<style scoped>
:global(.selector-iconos-popover .ant-popover-inner) {
  border: 1px solid hsl(var(--primary) / 40%);
  border-block-start: 3px solid hsl(var(--primary));
  border-radius: 0.75rem;
  background: linear-gradient(hsl(var(--primary) / 10%), hsl(var(--primary) / 10%)),
    hsl(var(--background));
  box-shadow: 0 18px 48px rgb(0 0 0 / 28%), 0 4px 12px rgb(0 0 0 / 16%);
}

:global(.selector-iconos-popover .ant-popover-arrow::before) {
  background: linear-gradient(hsl(var(--primary) / 10%), hsl(var(--primary) / 10%)),
    hsl(var(--background));
}

.panel-iconos-flotante {
  width: min(28rem, calc(100vw - 4rem));
  max-height: min(26rem, calc(100dvh - 8rem));
  overflow: auto;
  overscroll-behavior: contain;
}

.panel-iconos-flotante [aria-label='Opciones de iconos'] {
  grid-template-columns: repeat(3, minmax(0, 1fr));
  overflow-x: hidden;
}

.panel-iconos-flotante [aria-label='Opciones de iconos'] button {
  overflow-wrap: anywhere;
}

@media (max-width: 479px) {
  .panel-iconos-flotante [aria-label='Opciones de iconos'] {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
