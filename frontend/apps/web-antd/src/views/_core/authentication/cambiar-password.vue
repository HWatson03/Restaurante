<script lang="ts" setup>
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { resetAllStores, useAccessStore } from '@vben/stores';

import {
  Alert,
  Button,
  Card,
  Form,
  FormItem,
  Input,
  message,
} from 'ant-design-vue';

import * as acceso from '#/api/restaurante/acceso';
import { useSesionStore } from '#/store/sesion';
import { ejecutar } from '#/utils/restaurante';

defineOptions({ name: 'CambiarPassword' });

const router = useRouter();
const accessStore = useAccessStore();
const sesion = useSesionStore();
const guardando = ref(false);
const form = reactive({ actual: '', confirmar: '', nueva: '' });

async function guardar() {
  if (form.nueva.length < 12) {
    message.warning('La nueva contraseña debe tener al menos 12 caracteres.');
    return;
  }
  if (form.nueva !== form.confirmar) {
    message.warning('La confirmación no coincide con la nueva contraseña.');
    return;
  }
  if (form.nueva === form.actual) {
    message.warning('La nueva contraseña debe ser distinta de la temporal.');
    return;
  }
  guardando.value = true;
  const ok = await ejecutar(() =>
    acceso.cambiarPassword(form.actual, form.nueva),
  );
  guardando.value = false;
  if (ok) {
    message.success('Contraseña actualizada. Inicie sesión nuevamente.');
    // El backend revoca todas las sesiones al cambiar la contraseña: se limpia
    // el estado local sin llamar a logout (el token ya no sirve).
    accessStore.setAccessToken(null);
    accessStore.setRefreshToken(null);
    sesion.marcarPasswordCambiada();
    sesion.limpiar();
    resetAllStores();
    await router.replace('/auth/login');
  }
}
</script>

<template>
  <div class="mx-auto max-w-md p-4">
    <Card title="Cambie su contraseña">
      <Alert
        type="warning"
        show-icon
        class="mb-4"
        message="Su contraseña es temporal. Debe cambiarla antes de continuar."
      />
      <Form layout="vertical" @submit.prevent="guardar">
        <FormItem label="Contraseña temporal">
          <Input.Password
            v-model:value="form.actual"
            autocomplete="current-password"
          />
        </FormItem>
        <FormItem label="Nueva contraseña (mínimo 12 caracteres)">
          <Input.Password
            v-model:value="form.nueva"
            :maxlength="72"
            autocomplete="new-password"
          />
        </FormItem>
        <FormItem label="Confirme la nueva contraseña">
          <Input.Password
            v-model:value="form.confirmar"
            :maxlength="72"
            autocomplete="new-password"
          />
        </FormItem>
        <Button type="primary" html-type="submit" block :loading="guardando"
          >Guardar contraseña</Button
        >
      </Form>
    </Card>
  </div>
</template>
