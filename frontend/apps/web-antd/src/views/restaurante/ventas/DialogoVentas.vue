<script lang="ts" setup>
import { nextTick, ref, useId, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Button, Modal } from 'ant-design-vue';

const props = withDefaults(defineProps<{
  abierto: boolean;
  ancho?: number | string;
  conCambios?: boolean;
  confirmarDeshabilitado?: boolean;
  confirmarTexto?: string;
  ocupado?: boolean;
  peligro?: boolean;
  subtitulo?: string;
  titulo: string;
}>(), { ancho: 620, confirmarTexto: 'Confirmar' });
const emit = defineEmits<{ cerrado: []; cerrar: []; confirmar: [] }>();
const idFormulario = `dialogo-ventas-${useId()}`;
const contenido = ref<HTMLElement>();
const confirmarSalida = ref(false);
let disparador: HTMLElement | undefined;

function enfocar() {
  void nextTick(() => contenido.value?.querySelector<HTMLElement>('input:not([type="hidden"]):not(:disabled), textarea:not(:disabled), button:not(:disabled)')?.focus({ preventScroll: true }));
}
watch(() => props.abierto, (abierto) => {
  if (abierto) {
    disparador = document.activeElement instanceof HTMLElement ? document.activeElement : undefined;
    confirmarSalida.value = false;
    enfocar();
  }
});
watch(contenido, () => { if (props.abierto) enfocar(); });

function cerrar() {
  if (props.ocupado) return;
  if (props.conCambios) {
    confirmarSalida.value = true;
    void nextTick(() => document.getElementById(`${idFormulario}-seguir`)?.focus());
  } else emit('cerrar');
}
function continuar() {
  confirmarSalida.value = false;
  enfocar();
}
function confirmar() {
  if (!props.ocupado && !props.confirmarDeshabilitado && !confirmarSalida.value) emit('confirmar');
}
function alCerrar() {
  if (props.abierto) return;
  if (disparador?.isConnected) disparador.focus({ preventScroll: true });
  emit('cerrado');
}
</script>

<template>
  <Modal :open="abierto" :width="ancho" :closable="false" :mask-closable="false" :keyboard="!ocupado" :after-close="alCerrar" wrap-class-name="dialogo-ventas" centered @cancel="cerrar">
    <template #title>
      <div class="flex items-start justify-between gap-4">
        <div class="min-w-0">
          <h2 class="text-base font-semibold">{{ titulo }}</h2>
          <p v-if="subtitulo" class="mt-1 text-sm font-normal text-muted-foreground">{{ subtitulo }}</p>
        </div>
        <button type="button" class="cerrar-dialogo" aria-label="Cerrar" :disabled="ocupado" @click="cerrar"><IconifyIcon icon="lucide:x" class="size-5" aria-hidden="true" /></button>
      </div>
    </template>
    <form :id="idFormulario" ref="contenido" @submit.prevent="confirmar">
      <fieldset :disabled="ocupado || confirmarSalida" class="min-w-0 space-y-4"><slot /></fieldset>
    </form>
    <template #footer>
      <div v-if="confirmarSalida" class="space-y-3 text-left" role="alert">
        <p>Hay cambios sin guardar. ¿Quieres descartarlos y cerrar?</p>
        <div class="flex flex-wrap justify-end gap-2">
          <Button :id="`${idFormulario}-seguir`" @click="continuar">Seguir editando</Button>
          <Button danger @click="emit('cerrar')">Descartar cambios</Button>
        </div>
      </div>
      <div v-else class="flex flex-wrap items-center justify-between gap-3">
        <span class="text-left text-xs text-muted-foreground"><slot name="nota" /></span>
        <Button type="primary" :danger="peligro" html-type="submit" :form="idFormulario" :loading="ocupado" :disabled="confirmarDeshabilitado">{{ confirmarTexto }}</Button>
      </div>
    </template>
  </Modal>
</template>

<style scoped>
:global(.dialogo-ventas .ant-modal-content) { display: flex; flex-direction: column; max-height: calc(100dvh - 32px); padding: 0; overflow: hidden; }
:global(.dialogo-ventas .ant-modal-header) { flex-shrink: 0; margin: 0; padding: 18px 24px; border-bottom: 1px solid hsl(var(--border)); background: hsl(var(--accent)); }
:global(.dialogo-ventas .ant-modal-body) { min-height: 0; padding: 20px 24px; overflow-y: auto; }
:global(.dialogo-ventas .ant-modal-footer) { flex-shrink: 0; margin: 0; padding: 14px 24px; border-top: 1px solid hsl(var(--border)); }
.cerrar-dialogo { display: flex; flex-shrink: 0; align-items: center; justify-content: center; width: 32px; height: 32px; border: 1px solid hsl(var(--destructive) / 50%); border-radius: 8px; color: hsl(var(--destructive)); background: hsl(var(--destructive) / 8%); }
.cerrar-dialogo:focus-visible { outline: 2px solid hsl(var(--destructive)); outline-offset: 2px; }
.cerrar-dialogo:disabled { cursor: not-allowed; opacity: 0.5; }
@media (max-width: 575px) { :global(.dialogo-ventas .ant-modal-header), :global(.dialogo-ventas .ant-modal-body), :global(.dialogo-ventas .ant-modal-footer) { padding: 14px; } }
</style>
