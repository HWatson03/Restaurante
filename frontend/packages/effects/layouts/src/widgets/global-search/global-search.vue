<script setup lang="ts">
import type { MenuRecordRaw } from '@vben/types';

import { nextTick, ref } from 'vue';

import {
  ArrowDown,
  ArrowUp,
  CornerDownLeft,
  MdiKeyboardEsc,
  Search,
} from '@vben/icons';
import { $t } from '@vben/locales';

import { useVbenModal } from '@vben-core/popup-ui';

import { useEventListener, whenever } from '@vueuse/core';

import SearchPanel from './search-panel.vue';

defineOptions({
  name: 'GlobalSearch',
});

const props = withDefaults(
  defineProps<{
    compact?: boolean;
    enableShortcutKey?: boolean;
    label?: string;
    menus?: MenuRecordRaw[];
  }>(),
  {
    compact: false,
    enableShortcutKey: true,
    label: undefined,
    menus: () => [],
  },
);

const keyword = ref('');
const searchInputRef = ref<HTMLInputElement>();

const [Modal, modalApi] = useVbenModal({
  closeOnPressEscape: true,
  onCancel() {
    modalApi.close();
  },
  onOpenChange(isOpen: boolean) {
    if (!isOpen) {
      keyword.value = '';
    }
  },
});
const open = modalApi.useStore((state) => state.isOpen);

function handleClose() {
  modalApi.close();
  keyword.value = '';
}

whenever(open, () => {
  nextTick(() => {
    searchInputRef.value?.focus();
  });
});

useEventListener('keydown', (event) => {
  if (
    props.enableShortcutKey &&
    event.key.toLowerCase() === 'k' &&
    event.metaKey &&
    !event.altKey &&
    !event.ctrlKey &&
    !event.shiftKey
  ) {
    event.preventDefault();
    modalApi.open();
  }
});
</script>

<template>
  <div>
    <Modal
      :fullscreen-button="false"
      class="w-150"
      header-class="py-2 border-b"
    >
      <template #title>
        <div class="flex items-center">
          <Search class="mr-2 size-4 text-muted-foreground" />
          <input
            ref="searchInputRef"
            v-model="keyword"
            type="search"
            :aria-label="label ?? $t('ui.widgets.search.title')"
            :placeholder="$t('ui.widgets.search.searchNavigate')"
            class="ring-none w-[80%] rounded-md border border-none bg-transparent p-2 pl-0 text-sm font-normal ring-0 ring-offset-transparent outline-hidden placeholder:text-muted-foreground focus-visible:ring-transparent"
          />
        </div>
      </template>

      <SearchPanel
        v-if="open"
        :keyword="keyword"
        :menus="menus"
        @close="handleClose"
      />
      <template #footer>
        <div class="flex w-full justify-start text-xs">
          <div class="mr-2 flex items-center">
            <CornerDownLeft class="mr-1 size-3" />
            {{ $t('ui.widgets.search.select') }}
          </div>
          <div class="mr-2 flex items-center">
            <ArrowUp class="mr-1 size-3" />
            <ArrowDown class="mr-1 size-3" />
            {{ $t('ui.widgets.search.navigate') }}
          </div>
          <div class="flex items-center">
            <MdiKeyboardEsc class="mr-1 size-3" />
            {{ $t('ui.widgets.search.close') }}
          </div>
        </div>
      </template>
    </Modal>
    <button
      type="button"
      :aria-label="label ?? $t('ui.widgets.search.title')"
      :title="label ?? $t('ui.widgets.search.title')"
      :aria-keyshortcuts="enableShortcutKey ? 'Meta+K' : undefined"
      :class="compact ? 'mx-auto size-8 justify-center' : 'h-9 w-full gap-2 px-2'"
      class="flex items-center rounded-lg border border-border bg-accent text-sm text-foreground hover:border-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
      @click="modalApi.open()"
    >
      <Search aria-hidden="true" class="size-4 shrink-0" />
      <span v-if="!compact" class="min-w-0 flex-1 truncate text-left">
        {{ label ?? $t('ui.widgets.search.title') }}
      </span>
      <kbd
        v-if="enableShortcutKey && !compact"
        aria-hidden="true"
        class="hidden shrink-0 rounded border border-border bg-background px-1 py-0.5 text-xs text-muted-foreground xl:inline"
      >
        Win + K
      </kbd>
    </button>
  </div>
</template>
