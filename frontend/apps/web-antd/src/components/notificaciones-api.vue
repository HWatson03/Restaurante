<script lang="ts" setup>
import type { AvisoApi } from '#/utils/notificaciones-api';

import { h, onBeforeUnmount, onMounted } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Button, notification } from 'ant-design-vue';

import { claveAvisoApi, registrarNotificacionesApi } from '#/utils/notificaciones-api';

const [notificaciones, Notificaciones] = notification.useNotification({
  placement: 'topRight',
  top: 104,
});
const iconos = {
  error: 'lucide:circle-x',
  success: 'lucide:circle-check-big',
  warning: 'lucide:triangle-alert',
};
const DURACION_AVISO_MS = 5000;
const versiones = new Map<string, { detener: () => void; version: number }>();
let siguienteVersion = 0;

function mostrar(aviso: AvisoApi) {
  const clave = claveAvisoApi(aviso);
  versiones.get(clave)?.detener();
  const version = ++siguienteVersion;
  const persistente = aviso.persistente ?? (aviso.tipo === 'warning');
  const pausas = new Set<'cursor' | 'foco'>();
  let restante = DURACION_AVISO_MS;
  let inicio = 0;
  let temporizador: number | undefined;
  let tarjeta: HTMLElement | undefined;
  let detenido = false;

  function iniciar() {
    if (persistente || detenido || pausas.size || temporizador !== undefined) return;
    inicio = performance.now();
    temporizador = window.setTimeout(cerrar, restante);
  }
  function pausar(motivo: 'cursor' | 'foco') {
    pausas.add(motivo);
    if (temporizador === undefined) return;
    restante = Math.max(0, restante - (performance.now() - inicio));
    window.clearTimeout(temporizador);
    temporizador = undefined;
  }
  function reanudar(motivo: 'cursor' | 'foco') {
    pausas.delete(motivo);
    iniciar();
  }
  const entrarCursor = () => pausar('cursor');
  const salirCursor = () => reanudar('cursor');
  const entrarFoco = () => pausar('foco');
  const salirFoco = (evento: FocusEvent) => {
    if (evento.relatedTarget instanceof Node && tarjeta?.contains(evento.relatedTarget)) return;
    reanudar('foco');
  };
  function detener() {
    detenido = true;
    window.clearTimeout(temporizador);
    temporizador = undefined;
    tarjeta?.removeEventListener('mouseenter', entrarCursor);
    tarjeta?.removeEventListener('mouseleave', salirCursor);
    tarjeta?.removeEventListener('focusin', entrarFoco);
    tarjeta?.removeEventListener('focusout', salirFoco);
  }
  function cerrar() {
    if (versiones.get(clave)?.version !== version) return;
    detener();
    versiones.delete(clave);
    notificaciones.destroy(clave);
  }
  versiones.set(clave, { detener, version });
  notificaciones.open({
    class: `notificacion-api notificacion-api--${aviso.tipo}`,
    duration: 0,
    key: clave,
    message: () => h('div', {
      class: 'notificacion-api__contenido',
      key: version,
      onVnodeMounted: (nodo) => {
        if (detenido || versiones.get(clave)?.version !== version || !(nodo.el instanceof HTMLElement)) return;
        tarjeta = nodo.el.closest<HTMLElement>('.notificacion-api') ?? nodo.el;
        tarjeta.addEventListener('mouseenter', entrarCursor);
        tarjeta.addEventListener('mouseleave', salirCursor);
        tarjeta.addEventListener('focusin', entrarFoco);
        tarjeta.addEventListener('focusout', salirFoco);
        if (tarjeta.matches(':hover')) pausar('cursor');
        if (tarjeta.contains(document.activeElement)) pausar('foco');
        iniciar();
      },
      onVnodeBeforeUnmount: detener,
    }, [
      h('span', { 'aria-hidden': 'true', class: 'notificacion-api__icono' }, [
        h(IconifyIcon, { class: 'size-5', icon: iconos[aviso.tipo] }),
      ]),
      h('div', { class: 'notificacion-api__texto' }, [
        h('p', { class: 'notificacion-api__titulo' }, aviso.titulo),
        aviso.mensaje ? h('p', { class: 'notificacion-api__descripcion' }, aviso.mensaje) : null,
        h(Button, { class: 'notificacion-api__cerrar', onClick: cerrar, size: 'small' }, () => 'Cerrar'),
      ]),
      !persistente ? h('span', {
        'aria-hidden': 'true',
        class: 'notificacion-api__progreso',
        key: version,
        style: { animationDuration: `${DURACION_AVISO_MS}ms` },
      }) : null,
    ]),
    onClose: () => {
      if (versiones.get(clave)?.version !== version) return;
      detener();
      versiones.delete(clave);
    },
  });
}

let desconectar: (() => void) | undefined;
onMounted(() => {
  desconectar = registrarNotificacionesApi(mostrar);
});
onBeforeUnmount(() => {
  desconectar?.();
  for (const control of versiones.values()) control.detener();
  notificaciones.destroy();
  versiones.clear();
});
</script>

<template>
  <Notificaciones />
</template>

<style scoped>
:global(.ant-notification-notice.notificacion-api) {
  --notificacion-tono: var(--destructive);

  width: min(400px, calc(100vw - 48px));
  padding: 14px 18px 14px 16px;
  overflow: hidden;
  border: 1px solid hsl(var(--border));
  border-inline-start: 4px solid hsl(var(--notificacion-tono));
  border-radius: 12px;
  box-shadow: 0 6px 24px hsl(var(--foreground) / 12%);
}
:global(.ant-notification-notice.notificacion-api--success) {
  --notificacion-tono: var(--success);
}
:global(.ant-notification-notice.notificacion-api--warning) {
  --notificacion-tono: var(--warning);
}
:global(.notificacion-api .ant-notification-notice-message) {
  margin: 0;
  padding: 0;
}
:global(.notificacion-api__contenido) {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
:global(.notificacion-api__icono) {
  display: flex;
  flex: 0 0 36px;
  align-items: center;
  justify-content: center;
  height: 36px;
  border-radius: 10px;
  color: hsl(var(--notificacion-tono));
  background: hsl(var(--notificacion-tono) / 12%);
}
:global(.notificacion-api__texto) {
  flex: 1;
  min-width: 0;
  padding-inline-end: 20px;
}
:global(.notificacion-api__titulo) {
  margin: 0;
  color: hsl(var(--foreground));
  font-size: 14px;
  font-weight: 600;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
:global(.notificacion-api__descripcion) {
  margin: 4px 0 0;
  color: hsl(var(--muted-foreground));
  font-size: 13px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
:global(.notificacion-api__cerrar) {
  margin-top: 8px;
}
:global(.notificacion-api__progreso) {
  position: absolute;
  inset: auto 0 0;
  height: 3px;
  background: hsl(var(--notificacion-tono));
  animation: notificacion-api-tiempo linear forwards;
  transform-origin: left;
}
:global(.notificacion-api:hover .notificacion-api__progreso),
:global(.notificacion-api:focus-within .notificacion-api__progreso) {
  animation-play-state: paused;
}
@media (prefers-reduced-motion: reduce) {
  :global(.notificacion-api__progreso) {
    animation: none;
  }
}
@keyframes notificacion-api-tiempo {
  to { transform: scaleX(0); }
}
</style>
