<template>
  <div class="sidebar-logo-container" :class="{ 'collapse': collapse }">
    <transition name="sidebarLogoFade">
      <router-link v-if="collapse" key="collapse" class="sidebar-logo-link" to="/">
        <el-icon class="sidebar-logo-icon"><Platform /></el-icon>
      </router-link>
      <router-link v-else key="expand" class="sidebar-logo-link" to="/">
        <el-icon class="sidebar-logo-icon"><Platform /></el-icon>
        <h1 class="sidebar-title">Agent Law Admin</h1>
      </router-link>
    </transition>
  </div>
</template>

<script setup lang="ts">
defineProps({
  collapse: {
    type: Boolean,
    required: true
  }
})
</script>

<style lang="scss" scoped>
.sidebarLogoFade-enter-active {
  transition: opacity 1.5s;
}

.sidebarLogoFade-enter-from,
.sidebarLogoFade-leave-to {
  opacity: 0;
}

.sidebar-logo-container {
  position: relative;
  width: 100%;
  height: 50px;
  line-height: 50px;
  background: transparent;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  text-align: center;
  overflow: hidden;

  & .sidebar-logo-link {
    height: 100%;
    width: 100%;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;

    & .sidebar-logo-icon {
      font-size: 20px;
      color: #007aff;
      filter: drop-shadow(0 0 8px rgba(0, 122, 255, 0.5));
      vertical-align: middle;
    }

    & .sidebar-title {
      display: inline-block;
      margin: 0;
      background: linear-gradient(135deg, #ffffff 0%, #a1a1a6 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
      font-weight: 600;
      line-height: 50px;
      font-size: 15px;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
      vertical-align: middle;
      letter-spacing: 0.5px;
    }
  }

  &.collapse {
    .sidebar-logo-link {
      padding: 0;
    }
  }
}
</style>
