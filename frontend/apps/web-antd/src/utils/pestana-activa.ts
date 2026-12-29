import { onActivated, onDeactivated, ref } from 'vue';

/** Oculta los diálogos de una vista en caché sin descartar sus formularios. */
export function usePestanaActiva() {
  const activa = ref(true);
  onActivated(() => {
    activa.value = true;
  });
  onDeactivated(() => {
    activa.value = false;
  });
  return activa;
}
