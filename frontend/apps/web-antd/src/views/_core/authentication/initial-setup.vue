<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';
import { RouterLink } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { useClipboard } from '@vueuse/core';
import { message } from 'ant-design-vue';
import Swal from 'sweetalert2';

import SelectorFecha from '#/components/formulario/selector-fecha.vue';
import SelectorSexo from '#/components/formulario/selector-sexo.vue';
import {
  apellidosSonValidos,
  ciEsValido,
  correoEsValido,
  fechaNacimientoEsValida,
  nombresSonValidos,
  telefonoEsValido,
} from '#/utils/persona-validacion';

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
const fechaValida = ref(true);
const tipoSexo = ref('');
const nombreUsuario = ref('');
const nombreSucursal = ref('');
const password = ref('');
const mostrarPassword = ref(false);
const credenciales = ref<null | { password: string; username: string }>(null);
const mensajeError = ref('');
const camposTocados = ref(new Set<string>());
const intentoEnvio = ref(false);
const { copy } = useClipboard({ legacy: true });

const erroresPersona = computed(() => ({
  ci: ciEsValido(ci.value) ? '' : 'Use solo dígitos y guiones.',
  nombres: nombresSonValidos(nombres.value)
    ? ''
    : 'Use solo letras y espacios entre palabras.',
  paterno: apellidosSonValidos(paterno.value, materno.value)
    ? ''
    : 'Indique al menos un apellido.',
  materno: apellidosSonValidos(paterno.value, materno.value)
    ? ''
    : 'Indique al menos un apellido.',
  email: correoEsValido(email.value) ? '' : 'Debe terminar en @gmail.com.',
  telefono: telefonoEsValido(telefono.value)
    ? ''
    : 'Use entre 8 y 40 dígitos.',
}));

function marcarTocado(campo: string) {
  camposTocados.value.add(campo);
}

function errorVisible(campo: keyof typeof erroresPersona.value) {
  const esApellido = campo === 'paterno' || campo === 'materno';
  return (intentoEnvio.value || camposTocados.value.has(campo) ||
    (esApellido && (camposTocados.value.has('paterno') || camposTocados.value.has('materno'))))
    ? erroresPersona.value[campo]
    : '';
}

function claseDato(campo: keyof typeof erroresPersona.value) {
  return errorVisible(campo) ? 'border-red-600 text-red-600 focus:border-red-600' : '';
}

function errorFechaNacimiento() {
  return intentoEnvio.value &&
    (!fechaValida.value || !fechaNacimientoEsValida(fecNacimiento.value))
    ? 'Use una fecha entre hoy y hace 90 años.'
    : '';
}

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
  intentoEnvio.value = true;
  const camposInvalidos = Object.entries(erroresPersona.value)
    .filter(([, error]) => error)
    .map(([campo]) => campo);
  if (!fechaValida.value || !fechaNacimientoEsValida(fecNacimiento.value)) {
    camposInvalidos.push('fechaNacimiento');
  }
  if (!nombreUsuario.value.trim()) camposInvalidos.push('nombreUsuario');
  if (password.value.length < 12) camposInvalidos.push('password');
  if (!nombreSucursal.value.trim()) camposInvalidos.push('nombreSucursal');
  const etiquetas: Record<string, string> = {
    ci: 'CI',
    nombres: 'nombres',
    paterno: 'apellido paterno',
    materno: 'apellido materno',
    email: 'correo',
    telefono: 'teléfono',
    fechaNacimiento: 'fecha de nacimiento',
    nombreUsuario: 'nombre de usuario',
    password: 'contraseña',
    nombreSucursal: 'sucursal principal',
  };
  if (camposInvalidos.length > 0) {
    await Swal.fire({
      icon: 'error',
      title: 'Revisa los datos de la persona',
      text: `Corrige estos campos: ${camposInvalidos.map((campo) => etiquetas[campo] ?? campo).join(', ')}.`,
    });
    return;
  }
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

const claseEtiqueta = 'flex flex-col gap-1.5 text-sm font-medium';
const claseCampo =
  'h-11 w-full rounded-lg border border-border bg-background px-3 text-sm font-normal outline-none transition-colors placeholder:text-muted-foreground focus:border-primary focus:ring-2 focus:ring-primary/20';
</script>

<template>
  <div class="min-h-screen w-full bg-background text-foreground">
    <div class="grid min-h-screen grid-cols-1 lg:grid-cols-12">
      <aside
        class="border-b border-border px-6 py-10 lg:sticky lg:top-0 lg:col-span-4 lg:h-screen lg:border-r lg:border-b-0 lg:px-12 lg:py-16 xl:col-span-3"
      >
        <h1 class="text-3xl font-semibold tracking-tight">
          Configuración inicial
        </h1>
        <p class="mt-3 max-w-sm text-sm leading-relaxed text-muted-foreground">
          Crea el administrador y la sucursal principal. Esta opción se desactiva
          después del primer registro.
        </p>
        <RouterLink
          class="mt-8 inline-block text-sm text-primary underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30"
          to="/auth/login"
        >
          Volver al inicio de sesión
        </RouterLink>
      </aside>

      <main class="px-6 py-10 lg:col-span-8 lg:px-12 lg:py-16 xl:col-span-9">
        <div
          v-if="credenciales"
          class="max-w-2xl space-y-5 rounded-xl border border-green-600/30 bg-green-600/5 p-6"
        >
          <div>
            <h2 class="text-lg font-semibold text-green-700 dark:text-green-500">
              Administrador creado
            </h2>
            <p class="mt-1 text-sm text-muted-foreground">
              Copia y guarda estos datos ahora; la contraseña no volverá a
              mostrarse.
            </p>
          </div>
          <div class="space-y-3">
            <div
              class="flex items-center justify-between gap-3 rounded-lg border border-border bg-card p-4"
            >
              <div class="min-w-0">
                <div class="text-xs text-muted-foreground">Usuario</div>
                <div class="truncate font-mono">{{ credenciales.username }}</div>
              </div>
              <button
                class="shrink-0 rounded-md border border-border px-3 py-1.5 text-sm hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30"
                type="button"
                @click="copiar(credenciales.username, 'Usuario')"
              >
                Copiar usuario
              </button>
            </div>
            <div
              class="flex items-center justify-between gap-3 rounded-lg border border-border bg-card p-4"
            >
              <div class="min-w-0">
                <div class="text-xs text-muted-foreground">Contraseña</div>
                <div class="break-all font-mono">{{ credenciales.password }}</div>
              </div>
              <button
                class="shrink-0 rounded-md border border-border px-3 py-1.5 text-sm hover:bg-muted focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30"
                type="button"
                @click="copiar(credenciales.password, 'Contraseña')"
              >
                Copiar contraseña
              </button>
            </div>
          </div>
          <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
            <button
              class="h-11 rounded-lg bg-primary px-6 text-sm font-medium text-primary-foreground hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30"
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
            <RouterLink
              class="text-center text-sm text-primary hover:underline"
              to="/auth/login"
            >
              Ir al inicio de sesión
            </RouterLink>
          </div>
        </div>

        <div
          v-else-if="!disponible"
          class="max-w-2xl rounded-lg border border-border p-5 text-sm"
        >
          La configuración inicial ya se completó o el servidor no está
          disponible.
          <RouterLink class="ml-1 text-primary hover:underline" to="/auth/login">
            Volver al inicio de sesión
          </RouterLink>
        </div>

        <form
          v-else
          class="max-w-5xl space-y-10"
          novalidate
          @submit.prevent="crearAdministrador"
        >
          <fieldset class="space-y-5">
            <legend
              class="mb-5 w-full border-b border-border pb-2 text-sm font-semibold"
            >
              Datos personales
            </legend>
            <div class="grid grid-cols-1 gap-x-6 gap-y-5 md:grid-cols-2 xl:grid-cols-2">
              <label :class="claseEtiqueta">
                <span>Carnet de identidad</span>
                <input
                  v-model="ci"
                  :class="[claseCampo, claseDato('ci')]"
                  maxlength="30"
                  @blur="marcarTocado('ci')"
                  @input="marcarTocado('ci')"
                />
                <span v-if="errorVisible('ci')" class="text-xs text-red-600">{{ errorVisible('ci') }}</span>
              </label>
              <label :class="claseEtiqueta">
                <span>Nombres</span>
                <input
                  v-model="nombres"
                  autocomplete="given-name"
                  :class="[claseCampo, claseDato('nombres')]"
                  maxlength="120"
                  @blur="marcarTocado('nombres')"
                  @input="marcarTocado('nombres')"
                />
                <span v-if="errorVisible('nombres')" class="text-xs text-red-600">{{ errorVisible('nombres') }}</span>
              </label>
              <label :class="claseEtiqueta">
                <span>Apellido paterno</span>
                <input
                  v-model="paterno"
                  autocomplete="family-name"
                  :class="[claseCampo, claseDato('paterno')]"
                  maxlength="80"
                  @blur="marcarTocado('paterno')"
                  @input="marcarTocado('paterno')"
                />
                <span v-if="errorVisible('paterno')" class="text-xs text-red-600">{{ errorVisible('paterno') }}</span>
              </label>
              <label :class="claseEtiqueta">
                <span>Apellido materno</span>
                <input v-model="materno" :class="[claseCampo, claseDato('materno')]" maxlength="80" @blur="marcarTocado('materno')" @input="marcarTocado('materno')" />
                <span v-if="errorVisible('materno')" class="text-xs text-red-600">{{ errorVisible('materno') }}</span>
              </label>
              <label :class="claseEtiqueta">
                <span>Correo electrónico</span>
                <input
                  v-model="email"
                  autocomplete="email"
                  :class="[claseCampo, claseDato(erroresPersona.email)]"
                  maxlength="160"
                  type="text"
                  @blur="marcarTocado('email')"
                  @input="marcarTocado('email')"
                />
                <span v-if="errorVisible('email')" class="text-xs text-red-600">{{ errorVisible('email') }}</span>
              </label>
              <label :class="claseEtiqueta">
                <span>Teléfono</span>
                <input
                  v-model="telefono"
                  autocomplete="tel"
                  :class="[claseCampo, claseDato(erroresPersona.telefono)]"
                  maxlength="40"
                  type="tel"
                  @blur="marcarTocado('telefono')"
                  @input="marcarTocado('telefono')"
                />
                <span v-if="errorVisible('telefono')" class="text-xs text-red-600">{{ errorVisible('telefono') }}</span>
              </label>
              <div :class="claseEtiqueta">
                <label for="fecha-nacimiento">Fecha de nacimiento</label>
                <SelectorFecha
                  id="fecha-nacimiento"
                  v-model="fecNacimiento"
                  v-model:valido="fechaValida"
                />
                <span v-if="errorFechaNacimiento()" class="text-xs text-red-600">{{ errorFechaNacimiento() }}</span>
              </div>
              <div :class="claseEtiqueta">
                <label for="tipo-sexo">Sexo</label>
                <SelectorSexo id="tipo-sexo" v-model="tipoSexo" />
              </div>
              <label class="md:col-span-2 xl:col-span-1" :class="[claseEtiqueta]">
                <span>Dirección</span>
                <input
                  v-model="direccion"
                  autocomplete="street-address"
                  :class="claseCampo"
                  maxlength="300"
                />
              </label>
            </div>
          </fieldset>

          <fieldset class="space-y-5">
            <legend
              class="mb-5 w-full border-b border-border pb-2 text-sm font-semibold"
            >
              Acceso y sucursal
            </legend>
            <div class="grid grid-cols-1 gap-x-6 gap-y-5 md:grid-cols-2 xl:grid-cols-3">
              <label :class="claseEtiqueta">
                <span>Nombre de usuario</span>
                <input
                  v-model="nombreUsuario"
                  autocomplete="username"
                  :class="claseCampo"
                  maxlength="80"
                  required
                />
              </label>
              <label :class="claseEtiqueta">
                <span>Contraseña (mínimo 12 caracteres)</span>
                <span class="relative block">
                  <input
                    v-model="password"
                    autocomplete="new-password"
                    class="pr-11" :class="[claseCampo]"
                    minlength="12"
                    maxlength="72"
                    required
                    :type="mostrarPassword ? 'text' : 'password'"
                  />
                  <button
                    class="absolute inset-y-0 right-0 flex items-center px-3 text-muted-foreground hover:text-foreground focus-visible:outline-none"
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
              <label :class="claseEtiqueta">
                <span>Sucursal principal</span>
                <input
                  v-model="nombreSucursal"
                  :class="claseCampo"
                  maxlength="120"
                  required
                />
              </label>
            </div>
          </fieldset>

          <div
            class="flex flex-col-reverse gap-4 border-t border-border pt-6 sm:flex-row sm:items-center sm:justify-end"
          >
            <p
              v-if="mensajeError"
              class="mr-auto text-sm text-destructive"
              role="alert"
            >
              {{ mensajeError }}
            </p>
            <button
              class="h-11 rounded-lg bg-primary px-8 text-sm font-medium text-primary-foreground transition-opacity hover:opacity-90 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary/30 disabled:opacity-60"
              :disabled="loading"
              type="submit"
            >
              {{ loading ? 'Creando…' : 'Crear administrador' }}
            </button>
          </div>
        </form>
      </main>
    </div>
  </div>
</template>
