import {
  defineOverridesPreferences,
  definePreferencesExtension,
} from '@vben/preferences';

import marca from '#/assets/sistema.svg';
import { nombreSistema } from '#/nombre-sistema';

interface WebAntdPreferencesExtension {
  defaultTableSize: number;
  enableFormFullscreen: boolean;
  reportTitle: string;
  tenantMode: 'multi' | 'single';
}

/**
 * @description 项目配置文件
 * 只需要覆盖项目中的一部分配置，不需要的配置不用覆盖，会自动使用默认配置
 * !!! 更改配置后请清空缓存，否则可能不生效
 */
export const overridesPreferences = defineOverridesPreferences({
  // overrides
  app: {
    name: nombreSistema,
    // Rutas y menús se declaran en `src/router/routes/modules`, filtrados por
    // los permisos efectivos de la sucursal activa (`/api/v1/acceso/yo`).
    accessMode: 'frontend',
    locale: 'es-ES',
    defaultHomePath: '/inicio',
    // El backend emite un JWT sin refresh token.
    enableRefreshToken: false,
    // El engranaje flotante tapaba contenido en el celular (p. ej. los botones
    // de puntaje del jurado): va en la barra superior.
    preferencesButtonPosition: 'header',
  },
  logo: {
    source: marca,
    sourceDark: marca,
  },
  theme: {
    builtinType: 'orange',
    colorPrimary: 'hsl(18 89% 40%)',
    mode: 'light',
    radius: '0.75',
  },
  copyright: {
    companyName: nombreSistema,
    companySiteLink: '',
    date: '2026',
    enable: true,
    icp: '',
    icpLink: '',
    settingShow: true,
  },
});

export const preferencesExtension =
  definePreferencesExtension<WebAntdPreferencesExtension>({
    tabLabel: 'preferences.antd.tabLabel',
    title: 'preferences.antd.title',
    fields: [
      {
        component: 'switch',
        defaultValue: true,
        key: 'enableFormFullscreen',
        label: 'preferences.antd.fields.enableFormFullscreen.label',
        tip: 'preferences.antd.fields.enableFormFullscreen.tip',
      },
      {
        component: 'select',
        defaultValue: 'single',
        key: 'tenantMode',
        label: 'preferences.antd.fields.tenantMode.label',
        options: [
          {
            label: 'preferences.antd.fields.tenantMode.options.single.label',
            value: 'single',
          },
          {
            label: 'preferences.antd.fields.tenantMode.options.multi.label',
            value: 'multi',
          },
        ],
      },
      {
        component: 'number',
        componentProps: {
          max: 200,
          min: 10,
          step: 10,
        },
        defaultValue: 20,
        key: 'defaultTableSize',
        label: 'preferences.antd.fields.defaultTableSize.label',
      },
      {
        component: 'input',
        defaultValue: '',
        key: 'reportTitle',
        label: 'preferences.antd.fields.reportTitle.label',
        placeholder: 'preferences.antd.fields.reportTitle.placeholder',
      },
    ],
  });
