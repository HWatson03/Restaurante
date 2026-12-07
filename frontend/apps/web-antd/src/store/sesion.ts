import { computed, ref } from 'vue';

import { defineStore } from 'pinia';

import type { Identidad } from '#/api/restaurante/acceso';

/**
 * Identidad de la sesión actual: usuario, sucursal activa (la del token) y
 * permisos efectivos. Los permisos son la única fuente de verdad para menús,
 * rutas y botones; el backend los recalcula en cada petición.
 */
const CLAVE_CAMBIO_PASSWORD = 'restaurante.debeCambiarPassword';

/**
 * El flag de cambio de contraseña no lo devuelve `/acceso/yo`: se guarda en
 * localStorage para que sobreviva a recargas hasta que el usuario lo cambie.
 */
function leerCambioPassword() {
  return globalThis.localStorage?.getItem(CLAVE_CAMBIO_PASSWORD) === 'true';
}

function guardarCambioPassword(valor: boolean) {
  if (valor) {
    globalThis.localStorage?.setItem(CLAVE_CAMBIO_PASSWORD, 'true');
  } else {
    globalThis.localStorage?.removeItem(CLAVE_CAMBIO_PASSWORD);
  }
}

export const useSesionStore = defineStore('sesion', () => {
  const identidad = ref<Identidad | null>(null);
  const debeCambiarPassword = ref(leerCambioPassword());

  const permisos = computed(() => identidad.value?.permisos ?? []);
  const idSucursal = computed(() => identidad.value?.idSucursal ?? null);

  function tiene(codigo: string) {
    return permisos.value.includes(codigo);
  }

  function tieneAlguno(codigos: string[]) {
    return codigos.some((codigo) => tiene(codigo));
  }

  function establecer(nueva: Identidad, cambiar: boolean) {
    identidad.value = nueva;
    debeCambiarPassword.value = cambiar;
    guardarCambioPassword(cambiar);
  }

  function marcarPasswordCambiada() {
    debeCambiarPassword.value = false;
    guardarCambioPassword(false);
  }

  function limpiar() {
    identidad.value = null;
    debeCambiarPassword.value = false;
    guardarCambioPassword(false);
  }

  return {
    debeCambiarPassword,
    establecer,
    identidad,
    idSucursal,
    limpiar,
    marcarPasswordCambiada,
    permisos,
    tiene,
    tieneAlguno,
  };
});
