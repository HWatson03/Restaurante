<script lang="ts" setup>
import type { VbenFormSchema } from '@vben/common-ui';

import { computed, onActivated, ref } from 'vue';
import { RouterLink } from 'vue-router';

import { AuthenticationLogin, z } from '@vben/common-ui';
import { $t } from '@vben/locales';

import { nombreSistema } from '#/nombre-sistema';
import { useAuthStore } from '#/store';

defineOptions({ name: 'Login' });

const authStore = useAuthStore();
const setupDisponible = ref(false);

async function consultarDisponibilidadSetup() {
  try {
    const response = await fetch('/api/v1/auth/initial-admin/status', {
      cache: 'no-store',
    });
    if (response.ok) {
      const status = (await response.json()) as { disponible?: boolean };
      setupDisponible.value = status.disponible === true;
      return;
    }
    setupDisponible.value = false;
  } catch {
    setupDisponible.value = false;
  }
}

// onActivated también corre al montar y al volver a una ruta conservada por KeepAlive.
onActivated(() => void consultarDisponibilidadSetup());

const formSchema = computed((): VbenFormSchema[] => {
  return [
    {
      component: 'VbenInput',
      componentProps: {
        placeholder: $t('authentication.usernameTip'),
      },
      fieldName: 'username',
      label: $t('authentication.username'),
      rules: z.string().min(1, { message: $t('authentication.usernameTip') }),
    },
    {
      component: 'VbenInputPassword',
      componentProps: {
        placeholder: $t('authentication.password'),
      },
      fieldName: 'password',
      label: $t('authentication.password'),
      rules: z.string().min(1, { message: $t('authentication.passwordTip') }),
    },
  ];
});
</script>

<template>
  <div class="w-full">
    <AuthenticationLogin
      :title="`¡Bienvenido a ${nombreSistema}!`"
      submit-button-text="Ingresar"
      sub-title="Ingresa con tu cuenta para comenzar el turno."
      :form-schema="formSchema"
      :loading="authStore.loginLoading"
      :show-code-login="false"
      :show-forget-password="false"
      :show-qrcode-login="false"
      :show-register="false"
      :show-remember-me="false"
      :show-third-party-login="false"
      @submit="authStore.authLogin"
    />
    <div v-if="setupDisponible" class="mt-5 text-center text-sm">
      <RouterLink class="text-primary hover:underline" to="/auth/initial-setup">
        Configurar administrador inicial
      </RouterLink>
    </div>
  </div>
</template>
