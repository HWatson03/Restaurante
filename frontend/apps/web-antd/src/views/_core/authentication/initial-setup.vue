<script lang="ts" setup>
import { onMounted, ref } from 'vue';
import { RouterLink } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { useClipboard } from '@vueuse/core';
import { message } from 'ant-design-vue';

defineOptions({ name: 'InitialSetup' });

const loading = ref(false);
const disponible = ref(false);
const ci = ref('');
const nombres = ref('');
const paterno = ref('');
const materno = ref('');
const email = ref('');
const telefono = ref('');
const direccion = ref('');
const fecNacimiento = ref('');
const tipoSexo = ref('');
const nombreUsuario = ref('');
const nombreSucursal = ref('');
const password = ref('');
const mostrarPassword = ref(false);
const credenciales = ref<null | { password: string; username: string }>(null);
const mensajeError = ref('');
const { copy } = useClipboard({ legacy: true });

onMounted(async () => {
  try {
    const response = await fetch('/api/v1/auth/initial-admin/status');
    const status = (await response.json()) as { disponible?: boolean };
    disponible.value = response.ok && status.disponible === true;
  } catch {
    disponible.value = false;
  }
});

async function crearAdministrador() {
  mensajeError.value = '';
  loading.value = true;
  try {
    const response = await fetch('/api/v1/auth/initial-admin', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        persona: {
          ci: ci.value.trim(),
          nombres: nombres.value.trim(),
          paterno: paterno.value.trim() || null,
          materno: materno.value.trim() || null,
          email: email.value.trim() || null,
          telefono: telefono.value.trim() || null,
          direccion: direccion.value.trim() || null,
          fecNacimiento: fecNacimiento.value || null,
          tipoSexo: tipoSexo.value || null,
        },
        nombreUsuario: nombreUsuario.value.trim(),
        nombreSucursal: nombreSucursal.value.trim(),
        password: password.value,
      }),
    });
    if (!response.ok) {
      const body = (await response.json().catch(() => ({}))) as {
        detail?: string;
        message?: string;
      };
      throw new Error(
        body.detail || body.message || 'No se pudo crear el administrador.',
      );
    }
    credenciales.value = {
      password: password.value,
      username: nombreUsuario.value.trim(),
    };
    disponible.value = false;
    message.success('Administrador creado. Guarda estas credenciales.');
  } catch (error) {
    mensajeError.value =
      error instanceof Error
        ? error.message
        : 'No se pudo conectar con el servidor.';
  } finally {
    loading.value = false;
  }
}

async function copiar(texto: string, campo: string) {
  try {
    await copy(texto);
    message.success(`${campo} copiado al portapapeles.`);
  } catch {
    message.error(
      'No se pudo copiar. Selecciona y copia el texto manualmente.',
    );
  }
}
</script>

<template>
  <div class="mx-auto w-full max-w-md px-2 py-4">
    <h1 class="mb-2 text-2xl font-semibold">Configuración inicial</h1>
    <p class="mb-6 text-sm text-muted-foreground">
      Crea el administrador y la sucursal principal. Esta opción se desactiva
      después del primer registro.
    </p>

    <div
      v-if="credenciales"
      class="space-y-4 rounded-xl border border-green-600/30 bg-green-600/5 p-4"
    >
      <div>
        <h2 class="font-semibold text-green-700 dark:text-green-500">
          Administrador creado
        </h2>
        <p class="mt-1 text-sm text-muted-foreground">
          Copia y guarda estos datos ahora; la contraseña no volverá a
          mostrarse.
        </p>
      </div>
      <div class="space-y-3">
        <div
          class="flex items-center justify-between gap-3 rounded-md bg-card p-3"
        >
          <div class="min-w-0">
            <div class="text-xs text-muted-foreground">Usuario</div>
            <div class="truncate font-mono">{{ credenciales.username }}</div>
          </div>
          <button
            class="shrink-0 rounded-md border px-3 py-1.5 text-sm hover:bg-muted"
            type="button"
            @click="copiar(credenciales.username, 'Usuario')"
          >
            Copiar usuario
          </button>
        </div>
        <div
          class="flex items-center justify-between gap-3 rounded-md bg-card p-3"
        >
          <div class="min-w-0">
            <div class="text-xs text-muted-foreground">Contraseña</div>
            <div class="break-all font-mono">{{ credenciales.password }}</div>
          </div>
          <button
            class="shrink-0 rounded-md border px-3 py-1.5 text-sm hover:bg-muted"
            type="button"
            @click="copiar(credenciales.password, 'Contraseña')"
          >
            Copiar contraseña
          </button>
        </div>
      </div>
      <button
        class="w-full rounded-md bg-primary px-4 py-2 font-medium text-primary-foreground"
        type="button"
        @click="
          copiar(
            `Usuario: ${credenciales.username}\nContraseña: ${credenciales.password}`,
            'Credenciales',
          )
        "
      >
        Copiar ambas credenciales
      </button>
      <div class="text-center text-sm">
        <RouterLink class="text-primary hover:underline" to="/auth/login">
          Ir al inicio de sesión
        </RouterLink>
      </div>
    </div>

    <div v-else-if="!disponible" class="rounded-md border p-4 text-sm">
      La configuración inicial ya se completó o el servidor no está disponible.
      <RouterLink class="ml-1 text-primary hover:underline" to="/auth/login">
        Volver al inicio de sesión
      </RouterLink>
    </div>

    <form v-else class="space-y-4" @submit.prevent="crearAdministrador">
      <label class="block text-sm font-medium">
        Carnet de identidad
        <input
          v-model="ci"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="30"
          required
        />
      </label>
      <label class="block text-sm font-medium">
        Nombres
        <input
          v-model="nombres"
          autocomplete="given-name"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="160"
          required
        />
      </label>
      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <label class="block text-sm font-medium">
          Apellido paterno
          <input
            v-model="paterno"
            autocomplete="family-name"
            class="mt-1 w-full rounded-md border bg-background px-3 py-2"
            maxlength="80"
          />
        </label>
        <label class="block text-sm font-medium">
          Apellido materno
          <input
            v-model="materno"
            class="mt-1 w-full rounded-md border bg-background px-3 py-2"
            maxlength="80"
          />
        </label>
      </div>
      <label class="block text-sm font-medium">
        Correo electrónico
        <input
          v-model="email"
          autocomplete="email"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="160"
          type="email"
        />
      </label>
      <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <label class="block text-sm font-medium">
          Teléfono
          <input
            v-model="telefono"
            autocomplete="tel"
            class="mt-1 w-full rounded-md border bg-background px-3 py-2"
            maxlength="40"
            type="tel"
          />
        </label>
        <label class="block text-sm font-medium">
          Fecha de nacimiento
          <input
            v-model="fecNacimiento"
            class="mt-1 w-full rounded-md border bg-background px-3 py-2"
            type="date"
          />
        </label>
      </div>
      <label class="block text-sm font-medium">
        Dirección
        <input
          v-model="direccion"
          autocomplete="street-address"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="300"
        />
      </label>
      <label class="block text-sm font-medium">
        Sexo
        <select
          v-model="tipoSexo"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
        >
          <option value="">Prefiero no especificar</option>
          <option value="FEMENINO">Femenino</option>
          <option value="MASCULINO">Masculino</option>
          <option value="OTRO">Otro</option>
        </select>
      </label>
      <label class="block text-sm font-medium">
        Nombre de usuario
        <input
          v-model="nombreUsuario"
          autocomplete="username"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="80"
          required
        />
      </label>
      <label class="block text-sm font-medium">
        Sucursal principal
        <input
          v-model="nombreSucursal"
          class="mt-1 w-full rounded-md border bg-background px-3 py-2"
          maxlength="120"
          required
        />
      </label>
      <label class="block text-sm font-medium">
        Contraseña (mínimo 12 caracteres)
        <span class="relative mt-1 block">
          <input
            v-model="password"
            autocomplete="new-password"
            class="w-full rounded-md border bg-background px-3 py-2 pr-11"
            minlength="12"
            maxlength="72"
            required
            :type="mostrarPassword ? 'text' : 'password'"
          />
          <button
            class="absolute inset-y-0 right-0 flex items-center px-3 text-muted-foreground hover:text-foreground"
            :aria-label="
              mostrarPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'
            "
            :aria-pressed="mostrarPassword"
            type="button"
            @click="mostrarPassword = !mostrarPassword"
          >
            <IconifyIcon
              class="size-4"
              :icon="mostrarPassword ? 'lucide:eye-off' : 'lucide:eye'"
            />
          </button>
        </span>
      </label>
      <p v-if="mensajeError" class="text-sm text-destructive" role="alert">
        {{ mensajeError }}
      </p>
      <button
        class="w-full rounded-md bg-primary px-4 py-2 font-medium text-primary-foreground disabled:opacity-60"
        :disabled="loading"
        type="submit"
      >
        {{ loading ? 'Creando…' : 'Crear administrador' }}
      </button>
      <div class="text-center text-sm">
        <RouterLink class="text-primary hover:underline" to="/auth/login">
          Volver al inicio de sesión
        </RouterLink>
      </div>
    </form>
  </div>
</template>
