<template>
  <router-view />
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useTheme } from '@/utils/useTheme'

const { initTheme } = useTheme()

onMounted(() => {
  initTheme()
})
</script>
