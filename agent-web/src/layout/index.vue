<template>
  <div :class="classObj" class="app-wrapper">
    <sidebar class="sidebar-container" :is-collapse="isCollapse" />
    <div class="main-container">
      <div>
        <navbar
          :sidebar-collapsed="isCollapse"
          @toggle-sidebar="toggleSidebar"
        />
        <tags-view />
      </div>
      <app-main />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import Sidebar from './components/Sidebar/index.vue'
import Navbar from './components/Navbar.vue'
import TagsView from './components/TagsView/index.vue'
import AppMain from './components/AppMain.vue'

const isCollapse = ref(false)

const classObj = computed(() => {
  return {
    hideSidebar: isCollapse.value,
    openSidebar: !isCollapse.value
  }
})

const toggleSidebar = () => {
  isCollapse.value = !isCollapse.value
}
</script>

<style lang="scss" scoped>
@use "@/assets/styles/variables.scss" as *;

.app-wrapper {
  position: relative;
  height: 100%;
  width: 100%;

  &:after {
    content: "";
    display: table;
    clear: both;
  }
}

.main-container {
  min-height: 100%;
  transition: margin-left .28s;
  margin-left: $sideBarWidth;
  position: relative;
}
</style>
