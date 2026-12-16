<script lang="ts" setup>
import type { UploadFile } from 'ant-design-vue';

import type { ResultadoImportacion } from '#/api/restaurante/importacion';

import { computed, ref } from 'vue';

import { Alert, Button, Card, message, Space, Upload } from 'ant-design-vue';

import * as api from '#/api/restaurante/importacion';
import { useSesionStore } from '#/store/sesion';
import { descargarBlob, intentar, requerir } from '#/utils/restaurante';

defineOptions({ name: 'ImportacionCatalogo' });

const sesion = useSesionStore();
const idSucursal = computed(() => sesion.idSucursal);

const archivo = ref<File | null>(null);
const enviando = ref(false);
const resultado = ref<null | ResultadoImportacion>(null);

function alElegir(file: UploadFile) {
  // Se valida aquí y se envía solo al pulsar "Importar": nada se sube sin confirmación.
  const original = file as unknown as File;
  if (!original.name.toLowerCase().endsWith('.xlsx')) {
    message.warning('Use un archivo Excel .xlsx (la plantilla oficial).');
    return false;
  }
  archivo.value = original;
  resultado.value = null;
  return false;
}

function quitarArchivo() {
  archivo.value = null;
  resultado.value = null;
}

async function descargarPlantilla() {
  const blob = await intentar(() => api.descargarPlantillaImportacion());
  if (blob) descargarBlob(blob, 'plantilla-importacion-restaurante.xlsx');
}

async function importar() {
  if (!archivo.value || idSucursal.value === null) return;
  enviando.value = true;
  const res = await intentar(() =>
    api.importarExcel(requerir(idSucursal.value), requerir(archivo.value)),
  );
  enviando.value = false;
  resultado.value = res ?? null;
  if (res?.aplicado) {
    message.success('Importación aplicada');
    archivo.value = null;
  }
}
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Card title="Importar desde Excel">
      <Alert
        type="info"
        show-icon
        class="mb-4"
        message="Use la plantilla oficial: hojas Menu, Variantes, Recetas y StockInicial."
        description="El sistema revisa todo el archivo antes de escribir. Si hay un error, no se aplica ningún cambio y se muestran las filas a corregir."
      />

      <Space direction="vertical" :size="12">
        <Button @click="descargarPlantilla">Descargar plantilla</Button>

        <Upload
          :before-upload="alElegir"
          :file-list="archivo ? [{ uid: '1', name: archivo.name, status: 'done' }] : []"
          :max-count="1"
          accept=".xlsx"
          :on-remove="quitarArchivo"
        >
          <Button>Elegir archivo .xlsx</Button>
        </Upload>

        <Button type="primary" :disabled="!archivo" :loading="enviando" @click="importar">
          Validar e importar
        </Button>
      </Space>
    </Card>

    <Card v-if="resultado" title="Resultado">
      <Alert
        v-if="resultado.aplicado"
        type="success"
        show-icon
        :message="`Aplicado: ${resultado.productos} productos, ${resultado.variantes} variantes, ${resultado.stocks} líneas de stock inicial.`"
      />
      <Alert
        v-else
        type="error"
        show-icon
        :message="`No se aplicó nada. Corrija ${resultado.errores.length} error(es) y vuelva a subir el archivo.`"
      />
      <ul v-if="resultado.errores.length > 0" class="mt-3">
        <li v-for="(error, i) in resultado.errores" :key="i">{{ error }}</li>
      </ul>
    </Card>
  </Space>
</template>
