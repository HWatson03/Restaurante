<script lang="ts" setup>
import type { AnchoPapel, DocumentoImpresion } from './ticket';

import { computed, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Alert, Button } from 'ant-design-vue';

import { prepararPapel, textoTicket, titulos } from './ticket';

const props = withDefaults(defineProps<{
  anchoInicial?: AnchoPapel;
  documento: DocumentoImpresion;
}>(), { anchoInicial: 80 });
const ancho = ref<AnchoPapel>(props.anchoInicial);
const opciones: AnchoPapel[] = [58, 80];
const marco = ref<HTMLIFrameElement>();
const error = ref(false);
const ocupado = ref(false);
const texto = computed(() => textoTicket(props.documento));
const titulo = computed(() => titulos[props.documento.tipo]);

watch([texto, ancho], () => {
  error.value = false;
  marco.value?.contentDocument?.body.replaceChildren();
});

function imprimir() {
  if (ocupado.value || !texto.value) return;
  error.value = false;
  ocupado.value = true;
  try {
    const ventana = marco.value?.contentWindow;
    if (!ventana) throw new Error();
    prepararPapel(ventana.document, texto.value, ancho.value, titulo.value);
    ventana.print();
  } catch {
    error.value = true;
  } finally {
    ocupado.value = false;
  }
}
</script>

<template>
  <section class="impresion" :aria-label="titulo">
    <div class="barra">
      <h3>{{ titulo }}</h3>
      <div role="group" aria-label="Ancho del papel">
        <button
          v-for="mm in opciones" :key="mm" type="button"
          :aria-pressed="mm === ancho" @click="ancho = mm"
        >{{ mm }} mm</button>
      </div>
    </div>
    <div v-if="texto" class="vista" tabindex="0" role="region" aria-label="Vista previa">
      <pre :style="{ width: ancho + 'mm', fontSize: ancho === 58 ? '8pt' : '10pt' }">{{ texto }}</pre>
    </div>
    <Alert v-else type="warning" show-icon message="Faltan datos para imprimir el documento." />
    <Alert v-if="error" type="error" show-icon message="No se pudo abrir la impresión. Reintenta desde aquí." />
    <p>Selecciona el rollo de {{ ancho }} mm en la impresora y desactiva encabezados y pies de página.</p>
    <Button size="large" type="primary" :disabled="!texto" :loading="ocupado" @click="imprimir">
      <template #icon><IconifyIcon icon="lucide:printer" aria-hidden="true" /></template>
      {{ error ? 'Reintentar impresión' : 'Imprimir' }}
    </Button>
    <iframe ref="marco" :title="titulo" aria-hidden="true" tabindex="-1"></iframe>
  </section>
</template>

<style scoped>
.impresion { display: grid; min-width: 0; gap: 12px; }
.barra { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px; }
h3 { margin: 0; font-size: 18px; font-weight: 700; }
.barra button { min-height: 44px; padding: 8px 12px; border-radius: 10px; }
.barra button[aria-pressed='true'] { background: hsl(var(--primary)); color: var(--sistema-contraste, hsl(var(--primary-foreground))); }
.vista { min-width: 0; max-height: 48dvh; overflow: auto; padding: 16px; background: hsl(var(--muted)); border-radius: 14px; }
pre {
  box-sizing: border-box;
  margin: auto;
  padding: 3mm;
  background: white;
  color: black;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font: 10pt/1.4 monospace;
  box-shadow: 0 3px 12px #0001;
}
p { margin: 0; font-size: 13px; color: hsl(var(--muted-foreground)); }
iframe { position: absolute; width: 1px; height: 1px; border: none; opacity: 0; pointer-events: none; }
</style>
