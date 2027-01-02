<script setup lang="ts">
import type { Producto } from '#/api/restaurante/catalogo';
import type { Accion, EstadoCocina, Existencia, Operacion, Pendiente, Pieza } from '#/api/restaurante/cocina';

import { computed, ref, watch } from 'vue';

import { IconifyIcon } from '@vben/icons';

import { Alert, AutoComplete, Button, Card, Checkbox, Input, InputNumber, Popconfirm, Segmented, Select, Tag } from 'ant-design-vue';

import { registrarCocina } from '#/api/restaurante/cocina';
import { useSesionStore } from '#/store/sesion';
import { agruparExistencias, agruparPedidos, agruparTandas, fichaReserva, rendimiento, resumirExistencias } from '#/utils/cocina';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { notificarApi, notificarExito } from '#/utils/notificaciones-api';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { formatearFechaHora, intentar } from '#/utils/restaurante';

import DialogoVentas from './DialogoVentas.vue';

const props = defineProps<{
  actualizando: boolean;
  datos: EstadoCocina;
  desactualizada: boolean;
  enVivo?: boolean;
  insumos: Producto[];
  pendientes: boolean;
  productos: Producto[];
  ultimaConsulta: null | number;
}>();
const emit = defineEmits<{
  actualizar: [];
  cobrar: [pedido: Pendiente[]];
  imprimir: [texto: string];
}>();
const pestanaActiva = usePestanaActiva();
const sesion = useSesionStore();
const titulos: Record<Accion,string> = {
  cancelar: 'Cancelar reserva', clasificar: 'Clasificar piezas libres', composicion: 'Presas por plato o combo', conteo: 'Contar piezas',
  despiece: 'Registrar despiece', entregar: 'Entregar', ingreso: 'Ingreso ya preparado',
  lista: 'Tanda lista', plantilla: 'Rendimiento por pollo', reserva: 'Reservar sin cobrar', tanda: 'Registrar tanda',
};
const textosConfirmar: Record<Accion, string> = {
  cancelar: 'Cancelar reserva', clasificar: 'Guardar tamaños', composicion: 'Guardar piezas por plato',
  conteo: 'Registrar conteo', despiece: 'Registrar despiece', entregar: 'Entregar pedido',
  ingreso: 'Registrar ingreso', lista: 'Marcar como lista', plantilla: 'Guardar rendimiento',
  reserva: 'Reservar piezas', tanda: 'Registrar tanda',
};
const accion = ref<Accion>('tanda');
const abierto = ref(false);
const enviando = ref(false);
const formulario = ref<Operacion>({});
const calculadoPara = ref<number>();
const piezas = ref<Pieza[]>([]);
const plantilla = ref<string>();
const filtro = ref('');
const conteo = ref<Existencia>();
const motivo = ref('Conteo verificado');
const buscar = ref('');
const filtroPendientes = ref('todos');
const configuracionVisible = ref(false);
const buscarPieza = ref('');
const filtroTandas = ref('todas');
const formularioInicial = ref('');
const estadoFormulario = computed(() => JSON.stringify([formulario.value, piezas.value, plantilla.value, filtro.value, motivo.value]));
let confirmacionPendiente = '';
function alCerrarDialogo() {
  if (confirmacionPendiente && pestanaActiva.value) {
    notificarExito(confirmacionPendiente, 'ventas-cocina');
    confirmacionPendiente = '';
  }
}
function avisar(mensaje: string) {
  notificarApi({ clave: 'cocina-revision', mensaje, tipo: 'warning', titulo: 'Revisa los datos de cocina' });
}

const ahora = ref(Date.now());
watch(pestanaActiva, (activa, _, limpiar) => {
  if (!activa) return;
  ahora.value = Date.now();
  const reloj = window.setInterval(() => { ahora.value = Date.now(); }, 1000);
  limpiar(() => window.clearInterval(reloj));
}, { immediate: true });
const variantes = computed(() => props.productos.flatMap(p =>
  p.variantes.filter(v => v.activa).map(v => ({ label: `${p.nombre} · ${v.nombre}`, value: v.idVarianteProducto })),
));
const articulos = computed(() => props.insumos.filter(p => props.datos.articulos.includes(p.idProducto)).map(p => ({ label: p.nombre, value: p.idProducto })));
const nombres = computed(() => [...new Set(props.datos.plantillas.map(p => p.nombre))].map(value => ({ label:value,value })));
const resumen = computed(() => resumirExistencias(props.datos.existencias));
const consultaAntigua = computed(() => props.desactualizada || props.ultimaConsulta === null || ahora.value - props.ultimaConsulta > 45_000);
const pedidosAgrupados = computed(() => agruparPedidos(props.datos.pendientes));
const resumenPendientes = computed(() => ({
  cobrar: pedidosAgrupados.value.filter(p => !p.datos.id_venta).length,
  entregar: pedidosAgrupados.value.filter(p => p.datos.id_venta && p.listo).length,
  preparando: pedidosAgrupados.value.filter(p => !p.listo).length,
}));
const normalizar = (texto: string) => texto.normalize('NFD').replaceAll(/[\u0300-\u036f]/g, '').toLocaleLowerCase('es').trim();
const listados = computed(() => pedidosAgrupados.value.filter(({ datos: d, listo }) => {
  if (filtroPendientes.value === 'cobrar' && d.id_venta) return false;
  if (filtroPendientes.value === 'entregar' && (!d.id_venta || !listo)) return false;
  if (filtroPendientes.value === 'preparando' && listo) return false;
  return normalizar(`${d.nombre_referencia} ${d.numero_orden ?? ''} ${d.id_despacho}`).includes(normalizar(buscar.value));
}));
const coincidePieza = (fila: { nombre: string; tamano: string }) => normalizar(`${fila.nombre} ${fila.tamano || 'Sin clasificar'}`).includes(normalizar(buscarPieza.value));
const coincideTanda = (id: number) => normalizar(`tanda ${id} #${id}`).includes(normalizar(buscarPieza.value));
const existenciasVisibles = computed(() => agruparExistencias(props.datos.existencias.filter(fila => coincidePieza(fila) || coincideTanda(fila.id_tanda))));
const tandas = computed(() => agruparTandas(props.datos.existencias));
const tandasVisibles = computed(() => tandas.value.filter(tanda => {
  if (filtroTandas.value === 'preparando' && (tanda.agotada || tanda.cabecera.lista)) return false;
  if (filtroTandas.value === 'listas' && (tanda.agotada || !tanda.cabecera.lista)) return false;
  if (filtroTandas.value === 'revisar' && !tanda.resumen.revisiones) return false;
  return coincideTanda(tanda.cabecera.id_tanda) || tanda.filas.some(coincidePieza);
}));
function limpiarFiltrosCocina() {
  buscarPieza.value = '';
  filtroTandas.value = 'todas';
}
const sugeridas = computed(() => {
  const ids = new Set([...props.datos.composicion.map(c => c.id_producto), ...props.datos.existencias.map(e => e.id_producto)]);
  return articulos.value.filter(a => ids.has(a.value) && !piezas.value.some(p => p.idProducto === a.value));
});
function tamanos(id: number) {
  const filas = [...props.datos.composicion, ...props.datos.existencias];
  const valores = new Set(filas.filter(f => f.id_producto === id && f.tamano).map(f => f.tamano));
  return Array.from(valores,value => ({value}));
}
const requiereTalla = computed(() => ['clasificar','composicion','ingreso','reserva','tanda'].includes(accion.value));
const tiempo = (fecha: null | string) => {
  if (!fecha) return 'Sin tiempo estimado';
  const min = Math.ceil((Date.parse(fecha) - ahora.value) / 60_000);
  return min > 0 ? `Aprox. ${min} min` : 'Consultar a cocina';
};
function agregar(idProducto = 0) {
  piezas.value.push({ cantidad: 1, idProducto, tamano: '' });
}
function aplicarPlantilla() {
  const datos = props.datos.plantillas.filter(p => p.nombre === plantilla.value);
  if (!datos.length) return;
  calculadoPara.value = formulario.value.cantidad;
  formulario.value.nombre = plantilla.value;
  formulario.value.idProducto = datos[0]!.origen;
  piezas.value = rendimiento(datos, accion.value === 'plantilla' ? 1 : formulario.value.cantidad ?? 1);
}
function cargarComposicion() {
  piezas.value = props.datos.composicion.filter(c => c.id_variante_producto === formulario.value.idVarianteProducto)
    .map(c => ({cantidad:c.cantidad,idProducto:c.id_producto,tamano:c.tamano}));
}
function abrir(tipo: Accion, fila?: Existencia) {
  if (enviando.value) return;
  accion.value = tipo;
  piezas.value = [];
  filtro.value = '';
  plantilla.value = undefined;
  conteo.value = fila;
  motivo.value = 'Conteo verificado';
  formulario.value = {};
  if (tipo === 'reserva') formulario.value.canal = 'SALON';
  if (tipo === 'despiece') formulario.value.cantidad = 1;
  if (fila && tipo === 'conteo') {
    const esperado = fila.libres + fila.reservadas;
    formulario.value = { cantidad: esperado, esperado, idPieza: fila.id_pieza };
  } else if (fila) {
    if (tipo === 'clasificar') formulario.value.idPieza = fila.id_pieza;
    agregar(fila.id_producto);
    piezas.value[0]!.tamano = fila.tamano;
  }
  formularioInicial.value = estadoFormulario.value;
  abierto.value = true;
}
let intento = { clave: '', datos: '' };
async function enviar(tipo: Accion, cuerpo: Operacion) {
  const sucursal = sesion.idSucursal;
  if (enviando.value || sucursal === null) return;
  const datos = JSON.stringify([sucursal,tipo,cuerpo]);
  if (intento.datos !== datos) intento = {clave:nuevaClaveIdempotencia(),datos};
  enviando.value = true;
  const resp = await intentar(() => registrarCocina(sucursal,tipo,cuerpo,intento.clave));
  enviando.value = false;
  if (!resp || sucursal !== sesion.idSucursal) return;
  intento.datos = '';
  const eraDialogo = abierto.value;
  abierto.value = false;
  if (tipo === 'reserva' && resp.idDespacho) {
    buscar.value = '';
  }
  const titulo = tipo === 'reserva' ? `Reserva #${resp.idDespacho} pendiente de pago` : 'Cocina actualizada';
  if (eraDialogo) confirmacionPendiente = titulo;
  else notificarExito(titulo, 'ventas-cocina');
  emit('actualizar');
}
function confirmar() {
  const body = {...formulario.value};
  if (accion.value === 'despiece' && plantilla.value && calculadoPara.value !== body.cantidad) {
    avisar('Cambió la cantidad de pollos. Recalcula y revisa las piezas antes de confirmar.');
    return;
  }
  if (accion.value === 'conteo') {
    if (body.cantidad !== body.esperado && motivo.value === 'Conteo verificado') {
      avisar('Indica el motivo de la diferencia o elige pendiente de aclaración.');
      return;
    }
    body.motivo = [motivo.value,filtro.value].filter(Boolean).join(' · ');
  } else {
    if ((!piezas.value.length && accion.value !== 'composicion') || piezas.value.some(p => !p.idProducto || !p.cantidad)) {
      avisar('Selecciona los artículos y sus cantidades.');
      return;
    }
    body.piezas = piezas.value.map(p => ({
      ...p, tamano: tamanos(p.idProducto).find(t => t.value.toLowerCase() === p.tamano?.trim().toLowerCase())?.value ?? p.tamano,
    }));
  }
  void enviar(accion.value,body);
}
</script>

<template>
  <div v-if="!enVivo || desactualizada" class="estado-consulta" :class="{ 'consulta-antigua': consultaAntigua }" role="status">
    <IconifyIcon :icon="consultaAntigua ? 'lucide:clock-alert' : 'lucide:refresh-cw'" class="size-4 shrink-0" aria-hidden="true" />
    <span>{{ actualizando ? 'Actualizando cocina…' : consultaAntigua ? 'Reconectando tiempo real…' : 'Actualización de respaldo activa' }}<span v-if="ultimaConsulta"> · Última consulta: {{ formatearFechaHora(new Date(ultimaConsulta).toISOString()) }}</span></span>
    <span class="text-muted-foreground">Respaldo automático mientras se restablece el tiempo real.</span>
    <Button :loading="actualizando" :disabled="enviando || actualizando" @click="emit('actualizar')">Actualizar</Button>
  </div>
  <div v-if="pendientes" class="space-y-4">
    <div class="resumen">
      <div class="indicador advertencia"><IconifyIcon icon="lucide:banknote" class="size-5" aria-hidden="true" /><strong>{{ resumenPendientes.cobrar }}</strong><span>Por cobrar</span></div>
      <div class="indicador exito"><IconifyIcon icon="lucide:package-check" class="size-5" aria-hidden="true" /><strong>{{ resumenPendientes.entregar }}</strong><span>Listos para entregar</span></div>
      <div class="indicador"><IconifyIcon icon="lucide:chef-hat" class="size-5" aria-hidden="true" /><strong>{{ resumenPendientes.preparando }}</strong><span>En preparación</span></div>
    </div>
    <Card title="Pedidos pendientes">
      <div class="space-y-4">
        <Input v-model:value="buscar" size="large" allow-clear placeholder="Buscar por nombre, orden o reserva…" aria-label="Buscar pedido pendiente"><template #prefix><IconifyIcon icon="lucide:search" class="text-muted-foreground" /></template></Input>
        <div class="overflow-x-auto"><Segmented v-model:value="filtroPendientes" :options="[{ label: 'Todos', value: 'todos' }, { label: 'Por cobrar', value: 'cobrar' }, { label: 'Por entregar', value: 'entregar' }, { label: 'En preparación', value: 'preparando' }]" aria-label="Estado de los pedidos" /></div>
        <div v-if="!listados.length" class="vacio"><IconifyIcon icon="lucide:clipboard-check" class="size-10 text-muted-foreground" aria-hidden="true" /><p>{{ buscar || filtroPendientes !== 'todos' ? 'No hay pedidos que coincidan con estos filtros.' : 'No hay pedidos pendientes en este momento.' }}</p><Button v-if="buscar || filtroPendientes !== 'todos'" @click="buscar = ''; filtroPendientes = 'todos'">Limpiar filtros</Button></div>
        <div v-else class="pedidos">
          <article v-for="{ datos: d, lineas, listo } in listados" :key="d.id_despacho" class="pedido" :class="{ listo, 'por-cobrar': !d.id_venta }">
            <header class="flex items-start justify-between gap-3"><div class="min-w-0"><p class="numero-orden">{{ d.id_venta ? 'Orden' : 'Reserva' }} #{{ d.numero_orden ?? d.id_despacho }}</p><h3 class="mt-1 break-words text-base font-semibold">{{ d.nombre_referencia || 'Sin nombre de referencia' }}</h3></div><Tag :color="d.id_venta ? 'green' : 'orange'">{{ d.id_venta ? 'Pagado' : 'Por cobrar' }}</Tag></header>
            <div class="flex flex-wrap items-center gap-2 text-xs text-muted-foreground"><span>{{ d.para_llevar ? 'Para llevar' : d.canal === 'SALON' ? 'Salón' : 'Delivery' }}</span><span>· {{ formatearFechaHora(d.creado) }}</span></div>
            <div class="piezas-pedido"><p v-for="(linea, i) in lineas" :key="i"><strong>{{ linea.cantidad }} ×</strong> {{ linea.nombre }} {{ linea.tamano }}</p></div>
            <div class="estado-preparacion"><IconifyIcon :icon="listo ? 'lucide:circle-check-big' : 'lucide:clock-3'" class="size-4" aria-hidden="true" />{{ listo ? 'Listo para entregar' : 'En preparación' }}</div>
            <div v-if="sesion.tiene('cocina.despachar')" class="mt-auto space-y-2 border-t border-border pt-3">
              <Button v-if="!d.id_venta && sesion.tiene('ventas.cobrar')" type="primary" block size="large" :disabled="enviando" @click="emit('cobrar', lineas)">Elegir variantes y cobrar</Button>
              <Button v-else-if="d.id_venta" type="primary" block size="large" :disabled="!listo || enviando" :loading="enviando" @click="enviar('entregar', { idDespacho: d.id_despacho })">{{ listo ? 'Entregar pedido' : 'Esperando a cocina' }}</Button>
              <div v-if="!d.id_venta" class="flex flex-wrap justify-between gap-2"><Button :disabled="enviando" @click="emit('imprimir', fichaReserva(lineas))"><template #icon><IconifyIcon icon="lucide:printer" /></template>Ficha</Button><Popconfirm title="¿Cancelar esta reserva y liberar sus piezas?" ok-text="Cancelar reserva" cancel-text="Volver" :disabled="enviando" @confirm="enviar('cancelar', { idDespacho: d.id_despacho })"><Button danger :disabled="enviando">Cancelar reserva</Button></Popconfirm></div>
            </div>
          </article>
        </div>
      </div>
    </Card>
  </div>
  <div v-else class="space-y-4">
    <div class="resumen">
      <div class="indicador exito"><IconifyIcon icon="lucide:circle-check-big" class="size-5" aria-hidden="true" /><strong>{{ resumen.listas }}</strong><span>Piezas listas disponibles</span></div>
      <div class="indicador advertencia"><IconifyIcon icon="lucide:flame" class="size-5" aria-hidden="true" /><strong>{{ resumen.preparando }}</strong><span>En preparación sin apartar</span></div>
      <div class="indicador"><IconifyIcon icon="lucide:bookmark" class="size-5" aria-hidden="true" /><strong>{{ resumen.apartadas }}</strong><span>Piezas apartadas</span></div>
    </div>
    <Alert v-if="resumen.revisiones" class="aviso-revision" type="warning" show-icon message="Hay piezas pendientes de verificar" description="No se incluyen en las cantidades disponibles. Abre las tandas por revisar para consultar el detalle y registrar el conteo si tienes permiso.">
      <template #action><Button class="accion-revision" @click="buscarPieza = ''; filtroTandas = 'revisar'">Ver tandas por revisar</Button></template>
    </Alert>
    <Card title="Disponibilidad por pieza">
      <div class="space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-3"><p class="text-sm text-muted-foreground">{{ buscarPieza ? 'Cantidades que coinciden con la búsqueda.' : 'Cantidades de todas las tandas.' }} Las apartadas ya están descontadas de las disponibles.</p><div class="flex flex-wrap gap-2"><Button v-if="sesion.tiene('cocina.despachar')" size="large" :disabled="enviando" @click="abrir('reserva')">Reservar sin cobrar</Button><Button v-if="sesion.tiene('cocina.preparar')" type="primary" size="large" :disabled="enviando" @click="abrir('tanda')"><template #icon><IconifyIcon icon="lucide:plus" /></template>Registrar tanda</Button></div></div>
        <Input v-model:value="buscarPieza" size="large" allow-clear placeholder="Buscar pieza, tamaño o tanda…" aria-label="Buscar pieza, tamaño o tanda"><template #prefix><IconifyIcon icon="lucide:search" class="text-muted-foreground" /></template></Input>
        <div v-if="existenciasVisibles.length" class="disponibilidad-piezas">
          <article v-for="pieza in existenciasVisibles" :key="pieza.clave" class="disponibilidad-pieza">
            <div class="flex flex-wrap items-start justify-between gap-2"><h3 class="break-words font-semibold">{{ pieza.nombre }}</h3><Tag>{{ pieza.tamano || 'Sin clasificar' }}</Tag></div>
            <dl class="cantidades-pieza">
              <div><dt>Listas disponibles</dt><dd class="text-success">{{ pieza.listas }}</dd></div>
              <div><dt>En preparación</dt><dd>{{ pieza.preparando }}</dd></div>
              <div><dt>Apartadas</dt><dd>{{ pieza.apartadas }}</dd></div>
            </dl>
            <p v-if="pieza.revisiones" class="revision-pieza"><IconifyIcon icon="lucide:triangle-alert" class="size-4 shrink-0" aria-hidden="true" />{{ pieza.porVerificar }} piezas esperadas por verificar</p>
          </article>
        </div>
        <p v-else class="text-sm text-muted-foreground">{{ buscarPieza ? 'No hay piezas que coincidan con la búsqueda.' : 'Todavía no hay piezas registradas.' }}</p>
      </div>
    </Card>
    <div class="space-y-3">
      <h2 class="text-base font-semibold">Detalle por tanda</h2>
      <div class="overflow-x-auto"><Segmented v-model:value="filtroTandas" :options="[{ label: `Todas (${tandas.length})`, value: 'todas' }, { label: 'En preparación', value: 'preparando' }, { label: 'Listas', value: 'listas' }, { label: `Por revisar (${tandas.filter(t => t.resumen.revisiones).length})`, value: 'revisar' }]" aria-label="Filtrar tandas de cocina" /></div>
    </div>
    <div v-if="!tandasVisibles.length" class="vacio rounded-xl border border-dashed border-border"><IconifyIcon icon="lucide:chef-hat" class="size-10 text-muted-foreground" aria-hidden="true" /><p>{{ tandas.length ? 'No hay tandas que coincidan con estos filtros.' : 'Aún no hay tandas registradas.' }}</p><Button v-if="buscarPieza || filtroTandas !== 'todas'" @click="limpiarFiltrosCocina">Limpiar filtros</Button></div>
    <div class="tandas">
      <details v-for="{ cabecera: t, filas, agotada, resumen: cantidades } in tandasVisibles" :key="t.id_tanda" class="tanda" :open="!agotada">
        <summary class="cabecera-tanda"><span class="flex flex-wrap items-center gap-2"><IconifyIcon icon="lucide:chef-hat" class="size-5 text-primary" aria-hidden="true" /><strong>Tanda #{{ t.id_tanda }}</strong><Tag :color="agotada ? undefined : t.lista ? 'green' : 'orange'">{{ agotada ? 'Agotada' : t.lista ? 'Lista' : 'En preparación' }}</Tag><Tag v-if="cantidades.revisiones" color="orange">Por revisar</Tag></span><span class="mt-2 block text-xs text-muted-foreground">{{ agotada ? 'Sin piezas disponibles ni apartadas · Ver detalle' : `${cantidades.listas} listas disponibles · ${cantidades.preparando} en preparación · ${cantidades.apartadas} apartadas` }}</span></summary>
        <div class="contenido-tanda">
        <p v-if="!t.lista && !agotada" class="mb-2 text-sm text-muted-foreground">{{ tiempo(t.estimada) }}</p>
        <p class="mb-3 text-xs text-muted-foreground">Inicio · {{ formatearFechaHora(t.inicio) }}</p>
        <div v-for="pieza in filas" :key="pieza.id_pieza" class="fila-pieza"><div class="min-w-0"><strong class="break-words text-sm">{{ pieza.nombre }} {{ pieza.tamano }}</strong><p v-if="pieza.revisar" class="mt-1 text-xs text-warning">Verificar sobrantes · {{ pieza.libres + pieza.reservadas }} esperadas</p><p v-else class="mt-1 text-xs text-muted-foreground"><strong class="text-foreground">{{ pieza.libres }}</strong> {{ pieza.lista ? 'listas libres' : 'en preparación libres' }} · {{ pieza.reservadas }} apartadas</p></div><div class="flex flex-wrap gap-2"><Button v-if="sesion.tiene('cocina.preparar') && !pieza.tamano && pieza.libres && !pieza.revisar" size="small" :disabled="enviando" @click="abrir('clasificar', pieza)">Tamaños</Button><Button v-if="sesion.tiene('cocina.conciliar')" size="small" :disabled="enviando" @click="abrir('conteo', pieza)">Contar</Button><Button v-if="sesion.tiene('cocina.despachar') && pieza.libres && !pieza.revisar" size="small" :disabled="enviando" @click="abrir('reserva', pieza)">Reservar</Button></div></div>
        <Button v-if="!t.lista && !agotada && sesion.tiene('cocina.preparar')" type="primary" block size="large" class="mt-4" :loading="enviando" :disabled="enviando" @click="enviar('lista', { idTanda: t.id_tanda })"><template #icon><IconifyIcon icon="lucide:check" /></template>Marcar como lista</Button>
        </div>
      </details>
    </div>
    <Card v-if="sesion.tieneAlguno(['cocina.conciliar', 'cocina.configurar']) || (sesion.tiene('cocina.preparar') && sesion.tiene('inventario.entradas'))">
      <button type="button" class="boton-configuracion" :aria-expanded="configuracionVisible" aria-controls="configuracion-cocina" @click="configuracionVisible = !configuracionVisible"><IconifyIcon icon="lucide:settings-2" class="size-4" aria-hidden="true" />Preparación y configuración<IconifyIcon :icon="configuracionVisible ? 'lucide:chevron-up' : 'lucide:chevron-down'" class="ml-auto size-4" aria-hidden="true" /></button>
      <div v-if="configuracionVisible" id="configuracion-cocina" class="configuracion"><div v-if="sesion.tiene('cocina.conciliar') || (sesion.tiene('cocina.preparar') && sesion.tiene('inventario.entradas'))" class="space-y-2"><p class="text-xs font-semibold text-muted-foreground">MOVIMIENTOS ESPECIALES</p><div class="flex flex-wrap gap-2"><Button v-if="sesion.tiene('cocina.conciliar')" :disabled="enviando" @click="abrir('ingreso')">Ingreso ya preparado</Button><Button v-if="sesion.tiene('cocina.preparar') && sesion.tiene('inventario.entradas')" :disabled="enviando" @click="abrir('despiece')">Registrar despiece</Button></div></div><div v-if="sesion.tiene('cocina.configurar')" class="space-y-2"><p class="text-xs font-semibold text-muted-foreground">CONFIGURACIÓN</p><div class="flex flex-wrap gap-2"><Button :disabled="enviando" @click="abrir('plantilla')">Rendimientos por pollo</Button><Button :disabled="enviando" @click="abrir('composicion')">Piezas por plato o combo</Button></div></div></div>
      <Alert v-if="!datos.composicion.length && sesion.tiene('cocina.configurar')" class="mt-4" type="info" show-icon message="Todavía no hay platos vinculados a las piezas de cocina." description="Usa Preparación y configuración → Piezas por plato o combo para configurar las variantes existentes." />
    </Card>
    <Card v-if="sesion.tiene('reportes.consultar')" title="Control de cocina"><details class="detalle-control"><summary>Consumos del turno · {{ datos.consumos.length }} registros agrupados</summary><p v-for="(c, i) in datos.consumos" :key="i" class="py-2 text-sm">{{ c.tipo === 'DUENO' ? 'Dueño' : c.tipo }} · {{ c.beneficiario }} · {{ c.cantidad }} × {{ c.nombre }}</p></details><details class="detalle-control mt-3"><summary>Últimos 100 movimientos</summary><p v-for="(m, i) in datos.movimientos" :key="i" class="py-2 text-sm">{{ formatearFechaHora(m.fecha_creacion) }} · Usuario #{{ m.id_usuario }} · {{ m.tipo }} · {{ m.detalle }}<span v-if="m.contado != null"> · {{ m.nombre }} · {{ m.esperado }} → {{ m.contado }}</span></p></details></Card>
  </div>

  <DialogoVentas :abierto="pestanaActiva && abierto" :titulo="titulos[accion]" :subtitulo="conteo ? `${conteo.nombre} ${conteo.tamano}` : 'Completa las cantidades reales antes de confirmar.'" :ancho="700" :ocupado="enviando" :con-cambios="estadoFormulario !== formularioInicial" :confirmar-texto="accion === 'composicion' && !piezas.length ? 'Desvincular piezas' : textosConfirmar[accion]" :peligro="accion === 'composicion' && !piezas.length" @cerrar="abierto = false" @cerrado="alCerrarDialogo" @confirmar="confirmar">
    <Alert v-if="!articulos.length" type="warning" show-icon message="Registra los pollos y las presas como insumos con una unidad base de tipo Unidad en Catálogo." />
    <template v-if="accion === 'plantilla' || accion === 'despiece'">
      <label class="campo"><span>Plantilla guardada</span><Select v-model:value="plantilla" :disabled="enviando" :options="nombres" placeholder="Elegir plantilla" @change="aplicarPlantilla" /></label>
      <label v-if="accion === 'plantilla'" class="campo"><span>Nombre de la plantilla *</span><Input v-model:value="formulario.nombre" :maxlength="80" placeholder="Ej.: Milanesa · pollo grande" /></label>
      <label class="campo"><span>Insumo de origen *</span><Select v-model:value="formulario.idProducto" :disabled="enviando" show-search option-filter-prop="label" :options="articulos" placeholder="Elegir pollo entero" /></label>
      <div v-if="accion === 'despiece'" class="flex flex-wrap items-end gap-3"><label class="campo"><span>Pollos a despiezar *</span><InputNumber v-model:value="formulario.cantidad" :min="1" :precision="0" /></label><Button :disabled="!plantilla || enviando" @click="aplicarPlantilla">Calcular cantidades</Button></div>
      <details class="detalle-control"><summary>Ayuda sobre {{ accion === 'plantilla' ? 'rendimientos' : 'el despiece' }}</summary><p class="mt-2 text-sm text-muted-foreground">{{ accion === 'plantilla' ? 'Indica el rendimiento real de un pollo. El mismo nombre actualiza la plantilla.' : 'Revisa las cantidades totales reales. El pollo entero se descuenta al confirmar.' }}</p></details>
    </template>
    <template v-if="accion === 'composicion'"><label class="campo"><span>Plato o combo y variante *</span><Select v-model:value="formulario.idVarianteProducto" :disabled="enviando" show-search option-filter-prop="label" :options="variantes" placeholder="Buscar una variante" @change="cargarComposicion" /></label><p class="text-sm text-muted-foreground">Indica las piezas por unidad. Usa el mismo insumo que en la receta para descontarlo solo al preparar.</p></template>
    <template v-if="accion === 'reserva'"><label class="campo"><span>Nombre o distintivo · opcional</span><Input v-model:value="formulario.nombre" :maxlength="60" placeholder="Nombre del cliente o mesa" /></label><Checkbox v-model:checked="formulario.paraLlevar">Para llevar</Checkbox><details class="detalle-control"><summary>Cómo funciona la reserva</summary><p class="mt-2 text-sm text-muted-foreground">Deja el tamaño vacío si cocina aún no lo confirmó. El cierre libera las reservas sin pago.</p></details></template>
    <template v-if="accion === 'conteo'"><div class="rounded-lg bg-muted/50 p-3 text-sm">Cantidad esperada: <strong>{{ formulario.esperado }}</strong></div><label class="campo"><span>Conteo real, incluidas las apartadas *</span><InputNumber v-model:value="formulario.cantidad" :precision="0" :min="0" style="width: 100%" /></label><label class="campo"><span>Motivo *</span><Select v-model:value="motivo" :disabled="enviando" :options="['Conteo verificado','Retiro del dueño','Ingreso del dueño','Merma','Consumo interno','Error de conteo','Pendiente de aclaración'].map(value => ({ value, label: value }))" /></label><label class="campo"><span>Observación · opcional</span><Input v-model:value="filtro" :maxlength="180" /></label></template>
    <template v-else>
      <label v-if="accion === 'ingreso'" class="campo"><span>Motivo del ingreso externo *</span><Input v-model:value="formulario.motivo" :maxlength="240" placeholder="Explica el ingreso; no descuenta crudos" /></label>
      <label v-if="accion === 'tanda'" class="campo"><span>Tiempo de preparación · opcional</span><InputNumber v-model:value="formulario.minutos" :min="1" :precision="0" placeholder="Minutos" style="width: 100%" /></label>
      <p v-if="accion === 'clasificar'" class="text-sm text-muted-foreground">Hay {{ conteo?.libres }} piezas libres. Las que no clasifiques podrán recibir tamaño al vender.</p>
      <div v-if="requiereTalla && accion !== 'clasificar' && sugeridas.length" class="flex flex-wrap gap-2"><Button v-for="a in sugeridas" :key="a.value" :disabled="enviando" @click="agregar(a.value)">+ {{ a.label }}</Button></div>
      <div v-for="(pieza, i) in piezas" :key="i" class="editor-pieza"><div class="mb-3 flex items-center justify-between gap-2"><strong class="text-sm">{{ articulos.find(a => a.value === pieza.idProducto)?.label || `Artículo ${i + 1}` }}</strong><Button danger size="small" :disabled="enviando" :aria-label="`Quitar artículo ${i + 1}`" @click="piezas.splice(i, 1)">Quitar</Button></div><div class="grid gap-3 sm:grid-cols-3"><label class="campo"><span>Artículo *</span><Select :disabled="accion === 'clasificar' || enviando" :value="pieza.idProducto || undefined" :options="articulos" show-search option-filter-prop="label" placeholder="Buscar insumo" @change="v => pieza.idProducto = Number(v)" /></label><label v-if="requiereTalla" class="campo"><span>{{ accion === 'clasificar' ? 'Tamaño *' : 'Tamaño · opcional' }}</span><AutoComplete v-model:value="pieza.tamano" :disabled="enviando" :options="tamanos(pieza.idProducto)" placeholder="Elegir o escribir" /></label><label class="campo"><span>Cantidad *</span><InputNumber v-model:value="pieza.cantidad" :min="1" :precision="0" style="width: 100%" /></label></div></div>
      <Button block :disabled="enviando" @click="agregar(accion === 'clasificar' ? conteo?.id_producto : 0)"><template #icon><IconifyIcon icon="lucide:plus" /></template>Agregar artículo</Button>
    </template>
    <template #nota>Revisa los datos antes de registrar.</template>
  </DialogoVentas>
</template>

<style scoped>
.estado-consulta { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 12px; padding: 12px 16px; border: 1px solid hsl(var(--border)); border-radius: 12px; color: hsl(var(--muted-foreground)); font-size: 12px; }
.estado-consulta > :deep(.ant-btn) { margin-left: auto; }
.consulta-antigua { border-color: hsl(var(--warning) / 50%); color: hsl(var(--foreground)); background: hsl(var(--warning) / 8%); }
.disponibilidad-piezas { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 280px), 1fr)); gap: 12px; }
.disponibilidad-pieza { min-width: 0; padding: 16px; border: 1px solid hsl(var(--border)); border-radius: 12px; background: hsl(var(--muted) / 15%); }
.cantidades-pieza { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin-top: 16px; }
.cantidades-pieza dt { min-height: 36px; color: hsl(var(--muted-foreground)); font-size: 12px; }
.cantidades-pieza dd { margin: 4px 0 0; font-size: 24px; font-weight: 600; line-height: 1.2; }
.revision-pieza { display: flex; align-items: center; gap: 8px; margin-top: 12px; padding: 8px; border: 1px solid hsl(var(--warning) / 50%); border-radius: 8px; background: hsl(var(--warning) / 8%); font-size: 12px; }
.accion-revision { border-color: hsl(var(--warning) / 65%); color: hsl(var(--foreground)); background: hsl(var(--warning) / 12%); }
.aviso-revision { flex-wrap: wrap; row-gap: 12px; }
.tanda { min-width: 0; overflow: hidden; border: 1px solid hsl(var(--border)); border-radius: 12px; background: hsl(var(--card)); }
.cabecera-tanda { position: relative; padding: 16px 40px 16px 16px; cursor: pointer; list-style: none; }
.cabecera-tanda::-webkit-details-marker { display: none; }
.cabecera-tanda::after { position: absolute; top: 20px; right: 18px; width: 8px; height: 8px; border-right: 2px solid currentColor; border-bottom: 2px solid currentColor; content: ''; transform: rotate(45deg); }
.tanda[open] > .cabecera-tanda::after { top: 24px; transform: rotate(225deg); }
.contenido-tanda { padding: 16px; border-top: 1px solid hsl(var(--border)); background: hsl(var(--muted) / 10%); }
.fila-pieza :deep(.ant-btn) { min-height: 44px; padding-right: 12px; padding-left: 12px; }
.resumen { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.indicador { display: flex; min-width: 0; flex-direction: column; align-items: flex-start; gap: 8px; padding: 16px; border: 1px solid hsl(var(--primary) / 20%); border-radius: 12px; color: hsl(var(--primary)); background: hsl(var(--primary) / 5%); }
.indicador strong { color: hsl(var(--foreground)); font-size: 34px; font-weight: 800; line-height: 1; }
.indicador span { overflow-wrap: anywhere; color: hsl(var(--muted-foreground)); font-size: 14px; }
.indicador.exito { border-color: hsl(var(--success) / 25%); color: hsl(var(--success)); background: hsl(var(--success) / 5%); }
.indicador.advertencia { border-color: hsl(var(--warning) / 25%); color: hsl(var(--warning)); background: hsl(var(--warning) / 5%); }
.pedidos, .tandas { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 320px), 1fr)); align-items: start; gap: 16px; }
.pedido { display: flex; min-width: 0; height: 100%; flex-direction: column; gap: 12px; padding: 16px; border: 1px solid hsl(var(--border)); border-radius: 12px; background: hsl(var(--muted) / 15%); }
.pedido {
  border-top: 5px solid #e09019;
  box-shadow: var(--sistema-sombra);
}

.pedido.listo {
  border-top-color: #21835b;
}

.numero-orden {
  font-size: 22px;
  font-weight: 800;
  line-height: 1.1;
  letter-spacing: -0.03em;
}

.estado-preparacion {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border-radius: 10px;
  background: #ffedc9;
  color: #793809;
  font-weight: 700;
}

.listo .estado-preparacion {
  color: #145539;
  background: #d6f5e4;
}

.pedido.por-cobrar :deep(.ant-tag) {
  font-weight: 700;
}
.piezas-pedido { display: grid; gap: 6px; padding: 12px; border-radius: 8px; font-size: 16px; background: hsl(var(--muted) / 50%); }
.vacio { display: flex; min-height: 180px; flex-direction: column; align-items: center; justify-content: center; gap: 12px; padding: 24px; color: hsl(var(--muted-foreground)); text-align: center; }
.boton-configuracion { display: flex; width: 100%; min-height: 44px; align-items: center; gap: 8px; color: hsl(var(--foreground)); font-size: 13px; text-align: left; }
.configuracion { display: grid; gap: 16px; margin-top: 12px; padding: 16px; border: 1px solid hsl(var(--border)); border-radius: 10px; background: hsl(var(--muted) / 30%); }
.fila-pieza { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 12px; padding: 14px 0; border-top: 1px solid hsl(var(--border)); }
.detalle-control { padding: 12px; border: 1px solid hsl(var(--border)); border-radius: 10px; background: hsl(var(--muted) / 25%); }
.detalle-control summary { cursor: pointer; font-size: 13px; font-weight: 600; }
.campo { display: grid; min-width: 0; gap: 7px; font-size: 13px; }
.campo > span { font-weight: 500; }
.editor-pieza { padding: 14px; border: 1px solid hsl(var(--primary) / 25%); border-radius: 10px; background: hsl(var(--primary) / 4%); }
button:focus-visible, summary:focus-visible { outline: 2px solid hsl(var(--primary)); outline-offset: 2px; }
.cabecera-tanda:focus-visible { outline-offset: -3px; }
@media (max-width: 480px) { .resumen { gap: 8px; } .indicador { padding: 12px 10px; } .indicador strong { font-size: 24px; } }
</style>
