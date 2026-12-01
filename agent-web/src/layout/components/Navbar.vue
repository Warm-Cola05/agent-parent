<template>
  <div class="navbar">
    <!-- Collapse toggle button -->
    <div class="hamburger-container" @click="toggleSideBar">
      <el-icon :class="{ 'is-active': sidebarCollapsed }">
        <Expand v-if="sidebarCollapsed" />
        <Fold v-else />
      </el-icon>
    </div>

    <!-- Breadcrumbs -->
    <el-breadcrumb class="breadcrumb-container" separator="/">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item v-for="(item, index) in breadcrumbs" :key="index">
        {{ item.meta?.title }}
      </el-breadcrumb-item>
    </el-breadcrumb>

    <!-- User settings dropdown -->
    <div class="right-menu">
      <el-tooltip content="进入全屏 AI 智能体工作台" placement="bottom">
        <el-button
          class="chat-screen-btn"
          size="small"
          round
          @click="openChatScreen"
        >
          <el-icon class="mr-4"><Platform /></el-icon>
          AI 助手大屏
        </el-button>
      </el-tooltip>

      <el-dropdown class="avatar-container" trigger="click">
        <div class="avatar-wrapper">
          <el-avatar :size="32" :src="userStore.avatar" />
          <span class="user-nickname">{{ userStore.nickname }}</span>
          <el-icon class="el-icon--right"><CaretBottom /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu class="user-dropdown">
            <router-link to="/">
              <el-dropdown-item>首页</el-dropdown-item>
            </router-link>
            <el-dropdown-item divided @click="handleLogout">
              <span>退出登录</span>
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ElMessageBox, ElMessage } from 'element-plus'

const props = defineProps({
  sidebarCollapsed: {
    type: Boolean,
    required: true
  }
})

const emit = defineEmits(['toggle-sidebar'])

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const toggleSideBar = () => {
  emit('toggle-sidebar')
}

// Compute breadcrumb path list
const breadcrumbs = computed(() => {
  const matched = route.matched.filter(item => item.meta && item.meta.title)
  // Remove dashboard if it is redundant
  if (matched[0] && matched[0].path === '/') {
    matched.shift()
  }
  return matched
})

const handleLogout = () => {
  ElMessageBox.confirm('确定注销并退出系统吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await userStore.logout()
    ElMessage.success('登出成功')
    router.push(`/login?redirect=${route.fullPath}`)
  }).catch(() => {})
}

const openChatScreen = () => {
  window.open('/index', '_blank')
}
</script>

<style lang="scss" scoped>
.navbar {
  height: 50px;
  overflow: hidden;
  position: relative;
  background: #fff;
  box-shadow: 0 1px 4px rgba(0,21,41,.08);

  .hamburger-container {
    line-height: 46px;
    height: 100%;
    float: left;
    cursor: pointer;
    transition: background .3s;
    -webkit-tap-highlight-color:transparent;
    padding: 0 15px;
    display: flex;
    align-items: center;

    &:hover {
      background: rgba(0, 0, 0, .025)
    }

    .el-icon {
      font-size: 20px;
      color: #303133;
    }
  }

  .breadcrumb-container {
    float: left;
    font-size: 14px;
    line-height: 50px;
    margin-left: 8px;
  }

  .right-menu {
    float: right;
    height: 100%;
    line-height: 50px;
    display: flex;
    align-items: center;
    gap: 16px;
    padding-right: 20px;

    .chat-screen-btn {
      background: linear-gradient(135deg, rgba(37, 99, 235, 0.08) 0%, rgba(59, 130, 246, 0.15) 100%);
      color: #2563eb;
      border: 1px solid rgba(37, 99, 235, 0.2);
      font-weight: 500;
      transition: all 0.2s ease;

      &:hover {
        background: #2563eb;
        color: #fff;
        border-color: #2563eb;
        box-shadow: 0 2px 8px rgba(37, 99, 235, 0.3);
      }
    }

    .avatar-container {
      margin-right: 5px;

      .avatar-wrapper {
        display: flex;
        align-items: center;
        gap: 8px;
        cursor: pointer;

        .user-nickname {
          font-size: 14px;
          color: #303133;
          font-weight: 500;
        }
      }
    }
  }
}
</style>
