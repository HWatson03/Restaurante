<script lang="ts" setup>
import type { EscalaEdicion } from '#/utils/escala';

import { computed, ref } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Button, Checkbox, Input, InputNumber } from 'ant-design-vue';

import { errorEscala, formatearPuntos, leerNivelesPegados, maximoDe, nuevaClave, PASOS } from '#/utils/escala';

defineOptions({ name: 'SemfaEscalaCriterio' });

/**
 * Cómo califica el jurado un criterio:
 *  - Números: de un mínimo a un máximo, en enteros o con decimales (paso 0,5 / 0,1).
 *  - Niveles: niveles con su descripción, como en las rúbricas de una
 *    convocatoria (5 «Mínima innovación», …, 25 «Disruptivo»). El jurado toca un
 *    nivel y, si se permite, lo afina con decimales.
 */
const props = withDefaults(
  defineProps<{
    deshabilitado?: boolean;
    /** `false` cuando el máximo se edita fuera (p. ej. en la fila del criterio). */
    mostrarMaximo?: boolean;
  }>(),
  { deshabilitado: false, mostrarMaximo: true },
);

const escala = defineModel<EscalaEdicion>({ required: true });

const error = computed(() => errorEscala(escala.value));
const maximo = computed(() => maximoDe(escala.value));

function cambiar<K extends keyof EscalaEdicion>(campo: K, valor: EscalaEdicion[K]) {
  escala.value = { ...escala.value, [campo]: valor };
}

function elegirModo(modo: EscalaEdicion['modo']) {
  if (modo === escala.value.modo) return;
  if (modo === 'niveles' && escala.value.niveles.length === 0) {
    // Propone niveles a partir del máximo actual (p. ej. 20 → 5, 10, 15, 20).
    const max = Number(escala.value.maximo) || 20;
    const salto = max / 4;
    const niveles = [1, 2, 3, 4].map((i) => ({
      clave: nuevaClave(),
      descripcion: '',
      puntos: Math.round(salto * i * 10) / 10,
    }));
    escala.value = { ...escala.value, modo, niveles, soloNiveles: true };
    return;
  }
  cambiar('modo', modo);
}

function cambiarNivel(clave: number, campo: 'descripcion' | 'puntos', valor: number | string | undefined) {
  cambiar(
    'niveles',
    escala.value.niveles.map((n) => (n.clave === clave ? { ...n, [campo]: valor } : n)),
  );
}

function agregarNivel() {
  const ultimo = escala.value.niveles.at(-1)?.puntos;
  cambiar('niveles', [
    ...escala.value.niveles,
    { clave: nuevaClave(), descripcion: '', puntos: ultimo === undefined ? undefined : ultimo + 5 },
  ]);
}

function quitarNivel(clave: number) {
  cambiar(
    'niveles',
    escala.value.niveles.filter((n) => n.clave !== clave),
  );
}

const pegando = ref(false);
const textoPegado = ref('');

function pegarNiveles() {
  const leidos = leerNivelesPegados(textoPegado.value);
  if (leidos.length === 0) return;
  cambiar('niveles', leidos);
  textoPegado.value = '';
  pegando.value = false;
}

/** Ejemplo de lo que verá el jurado. */
const ejemplo = computed(() => {
  const e = escala.value;
  if (e.modo === 'niveles') {
    const n = e.niveles.filter((x) => x.puntos !== undefined).map((x) => formatearPuntos(x.puntos));
    return e.soloNiveles
      ? `Elige uno: ${n.join(' · ')}`
      : `Toca un nivel (${n.join(' · ')}) y afina de ${formatearPuntos(e.paso)} en ${formatearPuntos(e.paso)}`;
  }
  const min = Number(e.minimo);
  const max = Number(e.maximo);
  if (!max) return '';
  return e.paso === 1
    ? `Elige un entero de ${formatearPuntos(min)} a ${formatearPuntos(max)}`
    : `De ${formatearPuntos(min)} a ${formatearPuntos(max)}, de ${formatearPuntos(e.paso)} en ${formatearPuntos(e.paso)} (p. ej. ${formatearPuntos(Math.min(max, min + e.paso * 3))})`;
});
</script>

<template>
  <div class="semfa-escala flex flex-col gap-2 text-sm">
    <div class="flex flex-wrap items-center gap-2">
      <span class="text-xs font-medium text-muted-foreground">Escala:</span>
      <button
        :class="{ 'is-activo': escala.modo === 'numeros' }"
        :disabled="props.deshabilitado"
        class="semfa-chip !py-0.5 !text-xs"
        type="button"
        @click="elegirModo('numeros')"
      >
        <IconifyIcon class="size-3.5" icon="lucide:hash" />
        Números
      </button>
      <button
        :class="{ 'is-activo': escala.modo === 'niveles' }"
        :disabled="props.deshabilitado"
        class="semfa-chip !py-0.5 !text-xs"
        type="button"
        @click="elegirModo('niveles')"
      >
        <IconifyIcon class="size-3.5" icon="lucide:list-ordered" />
        Niveles con descripción
      </button>
      <span class="ml-auto text-xs text-muted-foreground">Máx. <b class="text-foreground">{{ formatearPuntos(maximo) }}</b> pts</span>
    </div>

    <!-- Números: mínimo, máximo y paso -->
    <div v-if="escala.modo === 'numeros'" class="flex flex-wrap items-center gap-2">
      <span class="text-xs text-muted-foreground">De</span>
      <InputNumber
        :disabled="props.deshabilitado"
        :max="99"
        :min="0"
        :value="escala.minimo"
        class="w-20"
        size="small"
        @update:value="(v) => cambiar('minimo', v === null ? undefined : Number(v))"
      />
      <template v-if="props.mostrarMaximo">
        <span class="text-xs text-muted-foreground">a</span>
        <InputNumber
          :disabled="props.deshabilitado"
          :max="100"
          :min="1"
          :value="escala.maximo"
          class="w-20"
          size="small"
          @update:value="(v) => cambiar('maximo', v === null ? undefined : Number(v))"
        />
      </template>
      <span class="ml-2 text-xs text-muted-foreground">Paso:</span>
      <button
        v-for="p in PASOS"
        :key="p.valor"
        :class="{ 'is-activo': escala.paso === p.valor }"
        :disabled="props.deshabilitado"
        class="semfa-chip !px-2 !py-0 !text-xs"
        type="button"
        @click="cambiar('paso', p.valor)"
      >
        {{ p.etiqueta }}
      </button>
    </div>

    <!-- Niveles: puntos + descripción -->
    <template v-else>
      <div
        v-for="n in escala.niveles"
        :key="n.clave"
        class="flex items-center gap-2"
      >
        <InputNumber
          :disabled="props.deshabilitado"
          :max="100"
          :min="0"
          :value="n.puntos"
          addon-after="pts"
          class="w-28 shrink-0"
          size="small"
          @update:value="(v) => cambiarNivel(n.clave, 'puntos', v === null ? undefined : Number(v))"
        />
        <Input
          :disabled="props.deshabilitado"
          :maxlength="255"
          :value="n.descripcion"
          placeholder="Qué significa este nivel. Ej. Innovación moderada, mejora significativa"
          size="small"
          @update:value="(v) => cambiarNivel(n.clave, 'descripcion', String(v ?? ''))"
          @keydown.enter.stop.prevent="agregarNivel"
        />
        <Button :disabled="props.deshabilitado" size="small" title="Quitar nivel" type="text" @click="quitarNivel(n.clave)">
          <IconifyIcon class="size-4 text-muted-foreground" icon="lucide:x" />
        </Button>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <Button :disabled="props.deshabilitado || escala.niveles.length >= 10" size="small" @click="agregarNivel">
          <IconifyIcon class="mr-1 inline size-3.5" icon="lucide:plus" />
          Nivel
        </Button>
        <Button :disabled="props.deshabilitado" size="small" type="link" @click="pegando = !pegando">
          <IconifyIcon class="mr-1 inline size-3.5" icon="lucide:clipboard-paste" />
          Pegar niveles
        </Button>
        <Checkbox
          :checked="!escala.soloNiveles"
          :disabled="props.deshabilitado"
          class="ml-auto text-xs"
          @update:checked="(v) => cambiar('soloNiveles', !v)"
        >
          Permitir valores intermedios
        </Checkbox>
        <template v-if="!escala.soloNiveles">
          <button
            v-for="p in PASOS"
            :key="p.valor"
            :class="{ 'is-activo': escala.paso === p.valor }"
            :disabled="props.deshabilitado"
            class="semfa-chip !px-2 !py-0 !text-xs"
            type="button"
            @click="cambiar('paso', p.valor)"
          >
            {{ p.etiqueta }}
          </button>
        </template>
      </div>
      <div v-if="pegando" class="rounded-lg border border-dashed border-primary/40 p-2">
        <Input.TextArea
          v-model:value="textoPegado"
          :auto-size="{ minRows: 3, maxRows: 7 }"
          placeholder="Una línea por nivel, con los puntos al inicio o al final:&#10;Mínima o ninguna innovación.  5&#10;Poca innovación, cambios menores.  10&#10;15 | Innovación moderada"
        />
        <div class="mt-1.5 flex justify-end gap-2">
          <Button size="small" @click="pegando = false">Cancelar</Button>
          <Button :disabled="!textoPegado.trim()" class="semfa-btn semfa-btn--primario" size="small" @click="pegarNiveles">
            Usar estos niveles
          </Button>
        </div>
      </div>
    </template>

    <div :class="error ? 'text-red-600' : 'text-muted-foreground'" class="text-xs">
      <IconifyIcon :icon="error ? 'lucide:circle-alert' : 'lucide:eye'" class="mr-1 inline size-3.5" />
      {{ error || `El jurado: ${ejemplo}` }}
    </div>
  </div>
</template>
