<script lang="ts" setup>
import { Select } from 'ant-design-vue';

withDefaults(
  defineProps<{
    disabled?: boolean;
    modelValue?: string;
    placeholder?: string;
    size?: 'large' | 'middle' | 'small';
  }>(),
  { modelValue: '', placeholder: undefined, size: 'large' },
);

const emit = defineEmits<{
  'update:modelValue': [valor: string];
}>();

const opciones = [
  { label: 'Prefiero no especificar', value: '' },
  { label: 'Femenino', value: 'FEMENINO' },
  { label: 'Masculino', value: 'MASCULINO' },
  { label: 'Otro', value: 'OTRO' },
];
</script>

<template>
  <Select
    :disabled="disabled"
    :options="opciones"
    :placeholder="placeholder"
    :size="size"
    :value="modelValue"
    style="width: 100%"
    @update:value="
      emit('update:modelValue', typeof $event === 'string' ? $event : '')
    "
  />
</template>
