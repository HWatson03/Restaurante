<script lang="ts" setup>
import type { Dayjs } from 'dayjs';

import { computed, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Calendar, Input, Popover } from 'ant-design-vue';
import dayjs from 'dayjs';

import {
  formatearEntradaFecha,
  validarFechaTexto,
} from '#/utils/fecha-texto';

const props = withDefaults(
  defineProps<{
    disabled?: boolean;
    id?: string;
    modelValue?: string;
    size?: 'large' | 'middle' | 'small';
  }>(),
  { disabled: false, id: undefined, modelValue: '', size: 'large' },
);

const emit = defineEmits<{
  'update:modelValue': [iso: string];
  'update:valido': [valido: boolean];
}>();

/** Tope: hoy menos 90 años (incluido) y no se admiten fechas futuras. */
const hoy = dayjs();
const minima = hoy.subtract(90, 'year');
const maxima = hoy;

const texto = ref(aTexto(props.modelValue));
const tocado = ref(false);
const abierto = ref(false);

function aTexto(iso: string) {
  return iso ? dayjs(iso).format('DD/MM/YYYY') : '';
}

const resultado = computed(() =>
  validarFechaTexto(texto.value, minima, maxima),
);

const error = computed(
  () =>
    resultado.value.estado === 'invalido' ||
    (resultado.value.estado === 'incompleto' && tocado.value),
);

const mensajeError = computed(() =>
  resultado.value.estado === 'invalido'
    ? 'Fecha no válida'
    : 'Completa la fecha como DD/MM/AAAA',
);

const rango = `Entre ${minima.format('DD/MM/YYYY')} y ${maxima.format('DD/MM/YYYY')}`;

watch(
  resultado,
  (r) => {
    emit('update:modelValue', r.iso);
    emit('update:valido', r.estado === 'valido' || r.estado === 'vacio');
  },
  { immediate: true },
);

// Si el padre cambia el valor (por ejemplo al limpiar el formulario), refleja ese valor.
watch(
  () => props.modelValue,
  (iso) => {
    if (iso !== resultado.value.iso) {
      texto.value = aTexto(iso);
      tocado.value = false;
    }
  },
);

function alEscribir(evento: Event) {
  const destino = evento.target as HTMLInputElement;
  texto.value = formatearEntradaFecha(destino.value);
  destino.value = texto.value;
}

function alSalir() {
  tocado.value = true;
}

function fueraDeRango(fecha: Dayjs) {
  return fecha.isBefore(minima, 'day') || fecha.isAfter(maxima, 'day');
}

function alSeleccionarDia(fecha: Dayjs) {
  texto.value = fecha.format('DD/MM/YYYY');
  tocado.value = true;
  abierto.value = false;
}

const valorCalendario = computed(() =>
  resultado.value.iso ? dayjs(resultado.value.iso) : hoy,
);
</script>

<template>
  <div class="flex w-full flex-col gap-1.5">
    <Input
      :id="id"
      :class="error ? 'text-destructive' : undefined"
      :disabled="disabled"
      :maxlength="10"
      :size="size"
      :status="error ? 'error' : undefined"
      :value="texto"
      autocomplete="off"
      inputmode="numeric"
      placeholder="DD/MM/AAAA"
      @blur="alSalir"
      @input="alEscribir"
    >
      <template #suffix>
        <Popover
          v-model:open="abierto"
          placement="bottomRight"
          trigger="click"
        >
          <template #content>
            <Calendar
              :disabled-date="fueraDeRango"
              :fullscreen="false"
              :value="valorCalendario"
              class="w-72"
              @select="alSeleccionarDia"
            />
          </template>
          <button
            :disabled="disabled"
            aria-label="Abrir calendario"
            class="flex items-center text-muted-foreground hover:text-foreground focus-visible:outline-none"
            type="button"
          >
            <IconifyIcon class="size-4" icon="lucide:calendar" />
          </button>
        </Popover>
      </template>
    </Input>
    <p v-if="error" class="text-xs text-destructive" role="alert">
      {{ mensajeError }}
    </p>
    <p v-else class="text-xs font-normal text-muted-foreground">{{ rango }}</p>
  </div>
</template>
