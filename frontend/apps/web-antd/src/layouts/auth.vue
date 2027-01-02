<script setup lang="ts">
import { ref } from 'vue';

import { Palette } from '@vben/icons';
import {
  AuthenticationLayoutToggle,
  AuthPageLayout,
  LanguageToggle,
  ThemeToggle,
} from '@vben/layouts';
import {
  BUILT_IN_THEME_PRESETS,
  preferences,
  updatePreferences,
} from '@vben/preferences';

import { Popover } from 'ant-design-vue';

import plato from '#/assets/plato.svg';
import logo from '#/assets/sistema.svg';
import { nombreSistema } from '#/nombre-sistema';

const abierta = ref(false);
const nombres: Record<string, string> = {
  default: 'Azul',
  violet: 'Violeta',
  pink: 'Rosa',
  yellow: 'Amarillo',
  'sky-blue': 'Índigo',
  green: 'Verde',
  zinc: 'Zinc',
  'deep-green': 'Verde profundo',
  'deep-blue': 'Azul profundo',
  orange: 'Naranja',
  rose: 'Rojo',
  neutral: 'Neutro',
  slate: 'Pizarra',
  gray: 'Gris',
};
const colores = BUILT_IN_THEME_PRESETS.filter((opcion) => opcion.color);

function elegir(opcion: (typeof colores)[number]) {
  updatePreferences({
    theme: { builtinType: opcion.type, colorPrimary: opcion.color },
  });
  abierta.value = false;
}
</script>

<template>
  <AuthPageLayout
    class="acceso-sistema"
    :app-name="nombreSistema"
    :logo="logo"
    :slogan-image="plato"
    page-title="De la cocina a la mesa"
    page-description="Pedidos, caja y cocina en un solo lugar."
  >
    <template #toolbar>
      <div class="herramientas">
        <Popover v-model:open="abierta" trigger="click" placement="bottomRight">
          <template #content>
            <div class="paleta" role="group" aria-label="Color del sistema">
              <button
                v-for="opcion in colores"
                :key="opcion.type"
                type="button"
                :aria-pressed="preferences.theme.builtinType === opcion.type"
                @click="elegir(opcion)"
              >
                <span :style="{ backgroundColor: opcion.color }"></span>
                {{ nombres[opcion.type] ?? opcion.type }}
              </button>
            </div>
          </template>
          <button type="button" class="selector" aria-label="Elegir color" :aria-expanded="abierta">
            <Palette class="size-5" />
          </button>
        </Popover>
        <AuthenticationLayoutToggle class="hidden md:flex" />
        <LanguageToggle v-if="preferences.widget.languageToggle" />
        <ThemeToggle v-if="preferences.widget.themeToggle" />
      </div>
    </template>
    <template #copyright>
      <span>© {{ new Date().getFullYear() }} {{ nombreSistema }}</span>
    </template>
    <template #logo>
      <div class="firma">
        <img :src="logo" alt="" width="38" height="38" />
        {{ nombreSistema }}
      </div>
    </template>
  </AuthPageLayout>
</template>

<style scoped>
.herramientas {
  position: absolute;
  top: 16px;
  right: 10px;
  z-index: 11;
  display: flex;
  align-items: center;
  padding: 0 8px;
  border-radius: 24px;
  background: hsl(var(--accent));
}

.selector {
  display: grid;
  width: 44px;
  height: 44px;
  place-items: center;
  color: var(--sistema-acento);
}

.paleta {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 4px;
  max-height: 65dvh;
  overflow: auto;
}

.paleta button {
  display: flex;
  gap: 8px;
  align-items: center;
  min-height: 44px;
  padding: 6px;
  border-radius: 8px;
}

.paleta button:is(:hover, [aria-pressed="true"]) {
  background: hsl(var(--muted));
  box-shadow: inset 0 0 0 1px currentColor;
}

.paleta span {
  width: 18px;
  height: 18px;
  border-radius: 50%;
}

.firma {
  position: absolute;
  top: 16px;
  left: 16px;
  z-index: 10;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 14px 4px 4px;
  border-radius: 16px;
  background: var(--sistema-suave);
  color: var(--sistema-acento);
  font-size: 23px;
  font-weight: 900;
  letter-spacing: -0.06em;
}

.acceso-sistema :deep(.side-content) {
  padding: 20px 0;
}

.acceso-sistema :deep(.side-content input) {
  min-height: 44px;
  font-size: 16px;
}

@media (max-width: 480px) {
  .firma {
    left: 8px;
    padding: 2px;
    font-size: 0;
    gap: 0;
  }
}

.acceso-sistema :deep(.bg-background-deep:has(.animate-float)) {
  background:
    linear-gradient(transparent 40%, rgb(0 0 0 / 40%) 66%),
    radial-gradient(ellipse at 50% 32%, var(--sistema-color), var(--sistema-fondo) 65%, #151515);
  --foreground: 0 0% 100%;
  --muted-foreground: 0 0% 96%;
}

.acceso-sistema :deep(.login-background:has(+ div .animate-float)) {
  filter: none;
  background: radial-gradient(#ffffff24 1px, transparent 1.5px) 0 0 / 18px 18px;
}

.acceso-sistema :deep(.animate-float) {
  width: 92%;
  height: min(44vh, 390px);
  animation: none;
}

.acceso-sistema :deep(.mr-20:has(.animate-float)) {
  margin: 0;
  padding: 24px;
}
</style>
