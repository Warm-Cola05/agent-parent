<template>
  <div class="login-container">
    <!-- Full Screen Background Image -->
    <div class="login-bg-image"></div>
    
    <!-- Tech Grid Overlay & Color Overlay -->
    <div class="login-overlay"></div>
    <div class="grid-overlay"></div>

    <!-- Glowing Decorative Blobs behind the card -->
    <div class="glow-blob blob-1"></div>
    <div class="glow-blob blob-2"></div>
    
    <!-- Centered Login Card -->
    <div class="login-card-wrapper">
      <div class="glass-login-card">
        <div class="login-header">
          <!-- Logo SVG -->
          <svg class="logo-svg" viewBox="0 0 100 100" fill="none" xmlns="http://www.w3.org/2000/svg">
            <path d="M50 15L85 35V65L50 85L15 65V35L50 15Z" stroke="url(#logoGrad)" stroke-width="4" stroke-linejoin="round" />
            <path d="M50 15V85" stroke="url(#logoGrad)" stroke-width="2" stroke-dasharray="4 4" />
            <circle cx="50" cy="50" r="12" fill="url(#logoGrad)" />
            <defs>
              <linearGradient id="logoGrad" x1="15" y1="15" x2="85" y2="85" gradientUnits="userSpaceOnUse">
                <stop offset="0%" stop-color="#818cf8" />
                <stop offset="100%" stop-color="#c084fc" />
              </linearGradient>
            </defs>
          </svg>
          <h2>Agent Law Admin</h2>
          <p>智能化法律智能体与知识库管理后台</p>
        </div>

        <el-form :model="loginForm" :rules="loginRules" ref="loginFormRef" size="large" class="login-form">
          <el-form-item prop="username">
            <el-input 
              v-model="loginForm.username" 
              placeholder="用户名" 
              prefix-icon="User"
              class="custom-input"
            />
          </el-form-item>
          <el-form-item prop="password">
            <el-input 
              v-model="loginForm.password" 
              type="password" 
              placeholder="密码" 
              prefix-icon="Lock" 
              show-password 
              class="custom-input"
            />
          </el-form-item>
          <el-form-item class="submit-item">
            <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
              <span>登 录</span>
              <el-icon class="btn-arrow"><ArrowRight /></el-icon>
            </el-button>
          </el-form-item>
        </el-form>
        
        <div class="card-footer">
          <p>© 2026 Agent Law Platform. All rights reserved.</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/store/user'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const loginFormRef = ref()
const loading = ref(false)

const loginForm = reactive({
  username: 'admin',
  password: 'admin'
})

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const handleLogin = () => {
  loginFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      loading.value = true
      try {
        await userStore.login(loginForm)
        ElMessage.success('登录成功')
        const redirect = (route.query.redirect as string) || '/'
        router.push(redirect)
      } catch (error) {
        console.error(error)
      } finally {
        loading.value = false
      }
    }
  })
}
</script>

<style lang="scss" scoped>
.login-container {
  position: relative;
  display: flex;
  justify-content: center;
  align-items: center;
  width: 100vw;
  height: 100vh;
  overflow: hidden;
  background-color: #030408;
  font-family: 'Outfit', 'Inter', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
}

/* Full Screen Background Image */
.login-bg-image {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background-image: url('@/assets/legal_agent_hero.jpg');
  background-size: cover;
  background-position: center;
  opacity: 0.55;
  pointer-events: none;
  z-index: 1;
}

/* Radial & Linear gradient overlay to darken image edges and center */
.login-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: radial-gradient(circle at center, rgba(7, 9, 19, 0.2) 0%, rgba(3, 4, 8, 0.9) 100%); /* Lighter center to let image shine, darker vignette edges */
  pointer-events: none;
  z-index: 2;
}

/* Tech Grid Overlay */
.grid-overlay {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background-image: 
    radial-gradient(rgba(99, 102, 241, 0.1) 1px, transparent 1px), 
    radial-gradient(rgba(168, 85, 247, 0.05) 1px, transparent 1px);
  background-size: 40px 40px;
  background-position: 0 0, 20px 20px;
  opacity: 0.6;
  pointer-events: none;
  z-index: 3;
}

/* Floating Decorative Blobs */
.glow-blob {
  position: absolute;
  border-radius: 50%;
  filter: blur(120px);
  pointer-events: none;
  opacity: 0.4;
  z-index: 4;
}

.blob-1 {
  top: 20%;
  left: 30%;
  width: 400px;
  height: 400px;
  background: rgba(99, 102, 241, 0.25);
}

.blob-2 {
  bottom: 20%;
  right: 30%;
  width: 450px;
  height: 450px;
  background: rgba(168, 85, 247, 0.2);
}

/* Card Wrapper Centering */
.login-card-wrapper {
  position: relative;
  z-index: 10;
  width: 100%;
  max-width: 440px;
  padding: 24px;
}

/* Glassmorphic Login Card */
.glass-login-card {
  width: 100%;
  background: rgba(9, 11, 20, 0.6);
  backdrop-filter: blur(30px);
  -webkit-backdrop-filter: blur(30px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 24px;
  padding: 40px 35px;
  box-shadow: 
    0 30px 60px rgba(0, 0, 0, 0.5),
    inset 0 1px 0 rgba(255, 255, 255, 0.1),
    0 0 100px rgba(99, 102, 241, 0.1);
  transition: border-color 0.3s, box-shadow 0.3s;

  &:hover {
    border-color: rgba(99, 102, 241, 0.2);
    box-shadow: 
      0 30px 60px rgba(0, 0, 0, 0.6),
      0 0 50px rgba(99, 102, 241, 0.15),
      inset 0 1px 0 rgba(255, 255, 255, 0.1);
  }
}

.login-header {
  text-align: center;
  margin-bottom: 35px;

  .logo-svg {
    width: 64px;
    height: 64px;
    margin: 0 auto 20px;
    filter: drop-shadow(0 0 8px rgba(99, 102, 241, 0.4));
  }

  h2 {
    margin: 0 0 10px;
    font-size: 26px;
    font-weight: 700;
    letter-spacing: 0.5px;
    background: linear-gradient(135deg, #fff 0%, #e2e8f0 50%, #94a3b8 100%);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
  }

  p {
    margin: 0;
    font-size: 14px;
    color: #94a3b8;
  }
}

.login-form {
  :deep(.el-form-item) {
    margin-bottom: 24px;
  }
}

/* Custom Input Wrapper */
.custom-input {
  :deep(.el-input__wrapper) {
    background-color: rgba(15, 17, 28, 0.75) !important;
    border: 1px solid rgba(255, 255, 255, 0.08) !important;
    box-shadow: none !important;
    border-radius: 12px;
    padding: 12px 16px;
    transition: all 0.3s ease;

    &:hover {
      border-color: rgba(99, 102, 241, 0.3) !important;
      background-color: rgba(15, 17, 28, 0.9) !important;
    }

    &.is-focus {
      border-color: #6366f1 !important;
      box-shadow: 0 0 0 1px #6366f1, 0 0 14px rgba(99, 102, 241, 0.3) !important;
      background-color: rgba(9, 10, 17, 0.95) !important;
    }

    .el-input__inner {
      color: #ffffff !important;
      font-size: 15px;
      height: 24px;
      line-height: 24px;

      &::placeholder {
        color: #64748b !important;
      }
    }

    .el-input__prefix-inner {
      color: #94a3b8 !important;
      font-size: 18px;
      margin-right: 8px;
    }

    .el-input__suffix-inner {
      font-size: 16px;
      color: #94a3b8 !important;
      
      .el-input__icon {
        cursor: pointer;
        &:hover {
          color: #6366f1 !important;
        }
      }
    }
  }
}

.submit-item {
  margin-top: 10px;
}

.login-btn {
  width: 100%;
  height: 50px;
  border-radius: 12px;
  border: none;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 2px;
  background: linear-gradient(135deg, #6366f1 0%, #4f46e5 50%, #c084fc 100%);
  background-size: 200% auto;
  color: #ffffff;
  box-shadow: 0 4px 20px rgba(99, 102, 241, 0.3);
  transition: all 0.4s ease;
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 8px;

  &:hover {
    background-position: right center;
    box-shadow: 0 4px 30px rgba(168, 85, 247, 0.4);
    transform: translateY(-2px);
  }

  &:active {
    transform: translateY(0);
  }

  .btn-arrow {
    transition: transform 0.3s ease;
    font-size: 14px;
  }

  &:hover .btn-arrow {
    transform: translateX(4px);
  }
}

.card-footer {
  margin-top: 35px;
  text-align: center;
  
  p {
    font-size: 12px;
    color: #475569;
    margin: 0;
  }
}
</style>
