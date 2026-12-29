<script setup lang="ts">
import type { Producto } from '#/api/restaurante/catalogo';
import type { Accion, EstadoCocina, Existencia, Operacion, Pendiente, Pieza } from '#/api/restaurante/cocina';

import { computed, ref, watch } from 'vue';

import { Alert, AutoComplete, Button, Card, Checkbox, Input, InputNumber, message, Modal, Popconfirm, Select, Space, Tag } from 'ant-design-vue';

import { registrarCocina } from '#/api/restaurante/cocina';
import { useSesionStore } from '#/store/sesion';
import { agruparPedidos, fichaReserva, rendimiento } from '#/utils/cocina';
import { nuevaClaveIdempotencia } from '#/utils/idempotencia';
import { usePestanaActiva } from '#/utils/pestana-activa';
import { formatearFechaHora, intentar } from '#/utils/restaurante';

const props = defineProps<{
  datos: EstadoCocina;
  insumos: Producto[];
  pendientes: boolean;
  productos: Producto[];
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
  lista: 'Tanda lista', plantilla: 'Rendimiento por pollo', reserva: 'Reservar sin cobrar', tanda: 'Nueva tanda',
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
const resumen = computed(() => {
  const filas = props.datos.existencias.filter(p => !p.revisar);
  return {
    listas:filas.filter(p => p.lista).reduce((n,p) => n+p.libres,0),
    preparando:filas.filter(p => !p.lista).reduce((n,p) => n+p.libres,0),
    reservadas:filas.reduce((n,p) => n+p.reservadas,0),
  };
});
const listados = computed(() => agruparPedidos(props.datos.pendientes).filter(({datos:d}) =>
  `${d.nombre_referencia} ${d.numero_orden ?? ''} ${d.id_despacho}`.toLowerCase().includes(buscar.value.trim().toLowerCase()),
));
const tandas = computed(() => {
  const ids = new Set(props.datos.existencias.map(p => p.id_tanda));
  return Array.from(ids, id => {
    const filas = props.datos.existencias.filter(p => p.id_tanda === id);
    return { cabecera: filas[0]!, filas };
  });
});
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
  abierto.value = false;
  if (tipo === 'reserva' && resp.idDespacho) {
    buscar.value = '';
  }
  message.success(tipo === 'reserva' ? `Reserva #${resp.idDespacho} pendiente de pago` : 'Cocina actualizada');
  emit('actualizar');
}
function confirmar() {
  const body = {...formulario.value};
  if (accion.value === 'despiece' && plantilla.value && calculadoPara.value !== body.cantidad) {
    message.warning('Cambió la cantidad de pollos. Recalcula y revisa las piezas antes de confirmar.');
    return;
  }
  if (accion.value === 'conteo') {
    if (body.cantidad !== body.esperado && motivo.value === 'Conteo verificado') {
      message.warning('Indica el motivo de la diferencia o elige pendiente de aclaración.');
      return;
    }
    body.motivo = [motivo.value,filtro.value].filter(Boolean).join(' · ');
  } else {
    if ((!piezas.value.length && accion.value !== 'composicion') || piezas.value.some(p => !p.idProducto || !p.cantidad)) {
      message.warning('Selecciona los artículos y sus cantidades.');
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
  <Card v-if="pendientes" title="Pendientes de entrega">
    <template #extra><Button @click="emit('actualizar')">Actualizar</Button></template>
    <Input v-model:value="buscar" allow-clear placeholder="Nombre, orden o reserva" />
    <p v-if="!listados.length" class="my-4">Sin pedidos pendientes para mostrar.</p>
    <article v-for="{datos:d,lineas,listo} in listados" :key="d.id_despacho" class="fila">
      <div>
        <strong class="text-lg">{{ d.nombre_referencia || 'Sin nombre' }} · {{ d.id_venta ? 'Orden' : 'Reserva' }} #{{ d.numero_orden ?? d.id_despacho }}</strong>
        <p>{{ d.para_llevar ? 'Para llevar' : d.canal }} · {{ formatearFechaHora(d.creado) }}</p>
        <Tag :color="d.id_venta ? 'green' : 'orange'">{{ d.id_venta ? 'Pagado' : 'Por cobrar' }}</Tag>
        <Tag>{{ listo ? 'Listo' : 'En preparación' }}</Tag>
        <div v-for="(l,i) in lineas" :key="i">{{ l.cantidad }} × {{ l.nombre }} {{ l.tamano }} · Tanda #{{ l.id_tanda }}</div>
      </div>
      <Space v-if="sesion.tiene('cocina.despachar')" wrap>
        <template v-if="!d.id_venta">
          <Button @click="emit('imprimir',fichaReserva(lineas))">Ficha</Button>
          <Popconfirm title="¿Liberar las piezas de la reserva?" @confirm="enviar('cancelar',{idDespacho:d.id_despacho})">
            <Button danger>Cancelar</Button>
          </Popconfirm>
          <Button v-if="sesion.tiene('ventas.cobrar')" type="primary" @click="emit('cobrar',lineas)">Elegir tamaño y cobrar</Button>
        </template>
        <Button v-else type="primary" :disabled="!listo || enviando" @click="enviar('entregar',{idDespacho:d.id_despacho})">Entregar</Button>
      </Space>
    </article>
  </Card>
  <div v-else class="space-y-4">
    <div class="resumen">
      <div><strong>{{ resumen.listas }}</strong>Listas para vender</div>
      <div><strong>{{ resumen.preparando }}</strong>En preparación libres</div>
      <div><strong>{{ resumen.reservadas }}</strong>Apartadas</div>
    </div>
    <Card title="Cocina en vivo">
      <template #extra><Button @click="emit('actualizar')">Actualizar</Button></template>
      <Space wrap>
        <Button v-if="sesion.tiene('cocina.preparar')" type="primary" size="large" @click="abrir('tanda')">+ Nueva tanda</Button>
        <Button v-if="sesion.tiene('cocina.despachar')" size="large" @click="abrir('reserva')">Reservar sin cobrar</Button>
        <Button v-if="sesion.tiene('cocina.conciliar')" @click="abrir('ingreso')">Ingreso ya preparado</Button>
        <Button v-if="sesion.tiene('cocina.preparar') && sesion.tiene('inventario.entradas')" @click="abrir('despiece')">Despiece</Button>
        <template v-if="sesion.tiene('cocina.configurar')">
          <Button @click="abrir('plantilla')">Plantillas por pollo</Button>
          <Button @click="abrir('composicion')">Platos y combos</Button>
        </template>
      </Space>
      <Alert v-if="!datos.composicion.length" class="mt-4" type="info" message="Vincula las variantes de la carta con sus piezas en Platos y combos. Solo las variantes vinculadas usan el saldo de cocina." />
      <p v-if="!tandas.length" class="mt-4">Aún no hay piezas en cocina.</p>
    </Card>
    <div class="tandas">
      <Card v-for="{cabecera:t,filas} in tandas" :key="t.id_tanda" :title="`Tanda #${ t.id_tanda}`">
        <template #extra><Tag :color="t.lista ? 'green' : 'orange'">{{ t.lista ? 'Lista' : tiempo(t.estimada) }}</Tag></template>
        <small>Inicio · {{ formatearFechaHora(t.inicio) }}</small>
        <div v-for="p in filas" :key="p.id_pieza" class="fila">
          <div>
            <strong>{{ p.nombre }} {{ p.tamano }}</strong>
            <p v-if="p.revisar" class="text-orange-600">Verificar sobrantes · {{ p.libres + p.reservadas }} esperadas</p>
            <p v-else>{{ p.libres }} {{ p.lista ? 'listas libres' : 'en espera libres' }} · {{ p.reservadas }} reservadas</p>
          </div>
          <Space wrap>
            <Button v-if="sesion.tiene('cocina.preparar') && !p.tamano && p.libres && !p.revisar" @click="abrir('clasificar',p)">Tamaños</Button>
            <Button v-if="sesion.tiene('cocina.conciliar')" @click="abrir('conteo',p)">Contar</Button>
            <Button v-if="sesion.tiene('cocina.despachar') && p.libres && !p.revisar" @click="abrir('reserva',p)">Reservar</Button>
          </Space>
        </div>
        <Button v-if="!t.lista && sesion.tiene('cocina.preparar')" type="primary" block size="large" class="mt-3" :loading="enviando" @click="enviar('lista',{idTanda:t.id_tanda})">Marcar tanda lista</Button>
      </Card>
    </div>
    <Card v-if="sesion.tiene('reportes.consultar')" title="Control de cocina">
      <details>
        <summary>Consumos del turno · {{ datos.consumos.length }} registros agrupados</summary>
        <p v-for="(c,i) in datos.consumos" :key="i">{{ c.tipo === 'DUENO' ? 'Dueño' : c.tipo }} · {{ c.beneficiario }} · {{ c.cantidad }} × {{ c.nombre }}</p>
      </details>
      <details class="mt-3">
        <summary>Últimos 100 movimientos</summary>
        <p v-for="(m,i) in datos.movimientos" :key="i" class="py-2">
          {{ formatearFechaHora(m.fecha_creacion) }} · Usuario #{{ m.id_usuario }} · {{ m.tipo }} · {{ m.detalle }}
          <span v-if="m.contado != null">{{ m.nombre }} · {{ m.esperado }} → {{ m.contado }}</span>
        </p>
      </details>
    </Card>
  </div>
  <Modal
      :open="pestanaActiva && abierto"
      @update:open="abierto = $event"
      :title="titulos[accion]" :width="660" :confirm-loading="enviando"
    :mask-closable="false" cancel-text="Cerrar" :ok-text="accion === 'composicion' && !piezas.length ? 'Desvincular' : 'Confirmar'" @ok="confirmar"
>
    <div class="space-y-3 py-3">
      <Alert v-if="!articulos.length" type="warning" message="Registra los pollos y las presas como insumos con una unidad base de tipo Unidad en Catálogo." />
      <template v-if="accion === 'plantilla' || accion === 'despiece'">
        <Select v-model:value="plantilla" :options="nombres" class="w-full" placeholder="Elegir plantilla guardada" @change="aplicarPlantilla" />
        <Input v-if="accion === 'plantilla'" v-model:value="formulario.nombre" :maxlength="80" placeholder="Ej. Milanesa · pollo grande" />
        <Select v-model:value="formulario.idProducto" show-search option-filter-prop="label" :options="articulos" class="w-full" placeholder="Insumo de origen · pollo entero" />
        <label v-if="accion === 'despiece'">Pollos a despiezar
          <InputNumber v-model:value="formulario.cantidad" :min="1" :precision="0" />
          <Button :disabled="!plantilla" @click="aplicarPlantilla">Calcular cantidades</Button>
        </label>
        <Alert type="info" :message="accion === 'plantilla' ? 'Indica el rendimiento de un pollo. El mismo nombre actualiza la plantilla.' : 'Revisa y corrige las cantidades totales reales. El pollo entero se descuenta al confirmar.'" />
      </template>
      <template v-if="accion === 'composicion'">
        <Select v-model:value="formulario.idVarianteProducto" show-search option-filter-prop="label" :options="variantes" class="w-full" placeholder="Selecciona un plato o combo y su variante" @change="cargarComposicion" />
        <p>Indica las piezas por unidad. Usa el mismo insumo que en la receta para descontarlo solo al preparar.</p>
      </template>
      <template v-if="accion === 'reserva'">
        <Input v-model:value="formulario.nombre" :maxlength="60" placeholder="Nombre o distintivo opcional" />
        <Checkbox v-model:checked="formulario.paraLlevar">Para llevar</Checkbox>
        <p>Deja el tamaño vacío si cocina aún no lo confirmó. El cierre libera las reservas sin pago.</p>
      </template>
      <template v-if="accion === 'conteo'">
        <strong>{{ conteo?.nombre }} {{ conteo?.tamano }} · Esperado {{ formulario.esperado }}</strong>
        <div>Conteo real, incluidas las reservadas <InputNumber v-model:value="formulario.cantidad" :precision="0" :min="0" /></div>
        <Select v-model:value="motivo" class="w-full" :options="['Conteo verificado','Retiro del dueño','Ingreso del dueño','Merma','Consumo interno','Error de conteo','Pendiente de aclaración'].map(value => ({value,label:value}))" />
        <Input v-model:value="filtro" :maxlength="180" placeholder="Observación opcional" />
      </template>
      <template v-else>
        <Input v-if="accion === 'ingreso'" v-model:value="formulario.motivo" placeholder="Motivo del ingreso externo, sin descontar crudos" :maxlength="240" />
        <Space v-if="accion === 'tanda'" wrap>
          <span>Tiempo opcional</span><InputNumber v-model:value="formulario.minutos" :min="1" :precision="0" placeholder="Minutos" />
        </Space>
        <p v-if="accion === 'clasificar'">Hay {{ conteo?.libres }} libres. Las que no clasifiques podrán recibir tamaño al vender.</p>
        <Space v-if="requiereTalla && accion !== 'clasificar'" wrap>
          <Button v-for="a in sugeridas" :key="a.value" @click="agregar(a.value)">+ {{ a.label }}</Button>
        </Space>
        <div v-for="(p,i) in piezas" :key="i" class="linea">
          <Select :disabled="accion === 'clasificar'" :value="p.idProducto || undefined" :options="articulos" show-search option-filter-prop="label" placeholder="Artículo" style="flex:2;min-width:130px" @change="v => p.idProducto = Number(v)" />
          <AutoComplete v-if="requiereTalla" v-model:value="p.tamano" :options="tamanos(p.idProducto)" :placeholder="accion === 'clasificar' ? 'Tamaño' : 'Tamaño opcional'" style="flex:1;min-width:110px" />
          <InputNumber v-model:value="p.cantidad" :min="1" :precision="0" aria-label="Cantidad" />
          <Button danger aria-label="Quitar pieza" @click="piezas.splice(i,1)">×</Button>
        </div>
        <Button block @click="agregar(accion === 'clasificar' ? conteo?.id_producto : 0)">+ Agregar artículo</Button>
      </template>
    </div>
  </Modal>
</template>

<style scoped>
.resumen { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:10px; }
.resumen > div { background:rgb(100 116 139 / 10%); padding:14px; border-radius:12px; border-bottom:3px solid #19936d; }
.resumen > div:nth-child(2) { border-color:#d4871d; }
.resumen > div:nth-child(3) { border-color:#3987c1; }
.resumen strong { display:block; font-size:26px; }
.tandas { display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,360px),1fr)); gap:16px; }
.fila,.linea { display:flex; flex-wrap:wrap; gap:10px; align-items:center; justify-content:space-between; }
.fila { padding:16px 0; border-bottom:1px solid rgb(125 135 145 / 22%); }
summary { cursor:pointer; font-weight:600; }
</style>
