<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';

import { Card, Col, Row, Space, Tag, Typography } from 'ant-design-vue';

import * as acceso from '#/api/restaurante/acceso';
import { useSesionStore } from '#/store/sesion';
import { intentar } from '#/utils/restaurante';

defineOptions({ name: 'Inicio' });

const router = useRouter();
const sesion = useSesionStore();
const sucursales = ref<acceso.SucursalRespuesta[]>([]);
const catalogo = ref<acceso.PermisoVista[]>([]);

const nombreSucursal = computed(
  () =>
    sucursales.value.find((s) => s.idSucursal === sesion.idSucursal)?.nombre ??
    `Sucursal #${sesion.idSucursal ?? '—'}`,
);

/** Accesos rápidos: solo los que el usuario puede abrir. */
const ACCESOS = [
  { titulo: 'Ventas (POS)', ruta: '/ventas', permisos: ['ventas.consultar'] },
  {
    titulo: 'Inventario',
    ruta: '/inventario',
    permisos: ['inventario.consultar'],
  },
  {
    titulo: 'Caja y gastos',
    ruta: '/caja',
    permisos: ['caja.abrir', 'caja.cerrar', 'caja.retiros', 'gastos.consultar'],
  },
  {
    titulo: 'Productos y menú',
    ruta: '/catalogo/productos',
    permisos: ['menu.consultar'],
  },
  { titulo: 'Reportes', ruta: '/reportes', permisos: ['reportes.consultar'] },
  {
    titulo: 'Usuarios',
    ruta: '/administracion/usuarios',
    permisos: ['usuarios.consultar'],
  },
  {
    titulo: 'Roles y permisos',
    ruta: '/administracion/roles',
    permisos: ['roles.administrar'],
  },
];

const accesosVisibles = computed(() =>
  ACCESOS.filter((a) => sesion.tieneAlguno(a.permisos)),
);

/** Permisos efectivos agrupados por módulo, con su nombre legible del catálogo. */
const permisosPorModulo = computed(() => {
  const nombres = new Map(catalogo.value.map((p) => [p.codigo, p.nombre]));
  const grupos = new Map<string, string[]>();
  for (const codigo of sesion.permisos) {
    const modulo = codigo.split('.')[0] ?? codigo;
    const lista = grupos.get(modulo) ?? [];
    lista.push(nombres.get(codigo) ?? codigo);
    grupos.set(modulo, lista);
  }
  return [...grupos.entries()];
});

onMounted(async () => {
  if (sesion.tiene('sucursales.administrar')) {
    sucursales.value = (await intentar(acceso.listarSucursales)) ?? [];
  }
  catalogo.value = (await intentar(acceso.catalogoPermisos)) ?? [];
});
</script>

<template>
  <Space direction="vertical" :size="16" style="width: 100%">
    <Card>
      <Typography.Title :level="4" style="margin: 0">
        Bienvenido, {{ sesion.identidad?.nombreUsuario ?? '' }}
      </Typography.Title>
      <Typography.Text type="secondary"
        >Sucursal activa: {{ nombreSucursal }}</Typography.Text
      >
    </Card>

    <Row :gutter="[16, 16]">
      <Col
        v-for="acceso in accesosVisibles"
        :key="acceso.ruta"
        :xs="24"
        :sm="12"
        :lg="8"
      >
        <Card hoverable @click="router.push(acceso.ruta)">
          <Typography.Title :level="5" style="margin: 0">{{
            acceso.titulo
          }}</Typography.Title>
        </Card>
      </Col>
    </Row>

    <Card title="Sus permisos en esta sucursal">
      <span v-if="!sesion.permisos.length" class="text-gray-400">
        No tiene permisos asignados en esta sucursal. Consulte con un
        administrador.
      </span>
      <div
        v-for="[modulo, nombres] in permisosPorModulo"
        :key="modulo"
        class="mb-3"
      >
        <Typography.Text strong class="capitalize">{{
          modulo
        }}</Typography.Text>
        <div>
          <Tag v-for="nombre in nombres" :key="nombre">{{ nombre }}</Tag>
        </div>
      </div>
    </Card>
  </Space>
</template>
