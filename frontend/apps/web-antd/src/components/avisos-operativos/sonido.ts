import { onBeforeUnmount, onDeactivated, ref, watch } from 'vue';

/** Solo suenan altas posteriores a la primera fotografía de cada conexión. */
export function detectarAltas() {
  let anteriores: Set<string> | undefined;
  return (claves: null | readonly string[]) => {
    const nuevas = claves && anteriores
      ? claves.some((clave) => !anteriores?.has(clave))
      : false;
    anteriores = claves ? new Set(claves) : undefined;
    return nuevas;
  };
}

export function usarSonido(claves: () => null | readonly string[]) {
  const activo = ref(false);
  const error = ref(false);
  const hayAltas = detectarAltas();
  let audio: AudioContext | undefined;

  function detener() {
    activo.value = false;
    const previo = audio;
    audio = undefined;
    if (previo) void previo.close().catch(() => {});
  }

  function avisar() {
    if (!audio || !activo.value || document.hidden) return;
    try {
      if (audio.state !== 'running') throw new Error();
      const tono = audio.createOscillator();
      const volumen = audio.createGain();
      const ahora = audio.currentTime;
      tono.frequency.value = 740;
      volumen.gain.setValueAtTime(0, ahora);
      volumen.gain.linearRampToValueAtTime(0.09, ahora + 0.01);
      volumen.gain.exponentialRampToValueAtTime(0.001, ahora + 0.24);
      tono.connect(volumen).connect(audio.destination);
      tono.start(ahora);
      tono.stop(ahora + 0.25);
    } catch {
      detener();
      error.value = true;
    }
  }

  async function alternar() {
    if (audio) return detener();
    error.value = false;
    let intento: AudioContext | undefined;
    try {
      intento = new AudioContext();
      audio = intento;
      await intento.resume();
      if (audio !== intento) return;
      activo.value = true;
      avisar();
    } catch {
      if (audio !== intento) return;
      detener();
      error.value = true;
    }
  }

  watch(claves, (actuales) => {
    if (hayAltas(actuales)) avisar();
  }, { immediate: true });
  onBeforeUnmount(detener);
  onDeactivated(detener);
  return { activo, alternar, error };
}
