<template>
  <div class="dashboard-container">
    <!-- Top Welcome Area -->
    <div class="welcome-header">
      <div class="header-left">
        <span class="date-badge">{{ currentDate }}</span>
        <h1>欢迎回来，{{ userStore.nickname }} ⚖️</h1>
        <p class="subtitle">今天也是高效的一天。以下是平台最新的智能体运行状态与 RAG 知识库监控指标。</p>
      </div>
      <div class="header-right">
        <div class="system-status-indicator">
          <span class="pulse-dot"></span>
          <span class="status-text">系统服务已就绪</span>
        </div>
      </div>
    </div>

    <!-- Stats Row -->
    <el-row :gutter="20" class="stats-row">
      <el-col :xs="24" :sm="12" :md="6" v-for="(stat, index) in stats" :key="index">
        <div class="stat-card">
          <div class="stat-main">
            <div class="stat-info">
              <span class="stat-title">{{ stat.title }}</span>
              <span class="stat-value">{{ stat.value }}</span>
            </div>
            <div class="stat-icon-wrapper" :style="{ backgroundColor: stat.bgColor, color: stat.color }">
              <el-icon><component :is="stat.icon" /></el-icon>
            </div>
          </div>
          <div class="stat-footer">
            <span class="trend-text" :class="stat.trendClass">
              {{ stat.trend }}
            </span>
            <span class="footer-label">较上周同期</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- Main Content Area -->
    <el-row :gutter="20" class="main-grid">
      <!-- Left Column: Monitor & Operations -->
      <el-col :xs="24" :lg="16">
        <!-- Resource Telemetry & Monitor -->
        <el-card shadow="never" class="dashboard-card mb-20">
          <template #header>
            <div class="card-header">
              <div class="header-title">
                <el-icon class="mr-6"><Monitor /></el-icon>
                <span>系统监控与资源看板</span>
              </div>
              <el-tag type="info" effect="plain" size="small">实时刷新</el-tag>
            </div>
          </template>
          <el-row :gutter="30" class="telemetry-wrapper">
            <el-col :xs="24" :sm="8" v-for="(item, idx) in telemetry" :key="idx">
              <div class="telemetry-item">
                <div class="telemetry-info">
                  <span class="telemetry-label">{{ item.label }}</span>
                  <span class="telemetry-val">{{ item.value }}</span>
                </div>
                <el-progress 
                  :percentage="item.percentage" 
                  :color="item.color" 
                  :stroke-width="8"
                  :show-text="false" 
                />
                <span class="telemetry-desc">{{ item.desc }}</span>
              </div>
            </el-col>
          </el-row>
        </el-card>

        <!-- Quick Access Shortcuts -->
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <div class="card-header">
              <div class="header-title">
                <el-icon class="mr-6"><Connection /></el-icon>
                <span>常用功能快捷入口</span>
              </div>
            </div>
          </template>
          <div class="shortcuts-wrapper">
            <router-link :to="item.path" class="shortcut-item" v-for="(item, idx) in shortcuts" :key="idx">
              <div class="shortcut-icon" :style="{ color: item.color, backgroundColor: item.bgColor }">
                <el-icon><component :is="item.icon" /></el-icon>
              </div>
              <div class="shortcut-info">
                <h4>{{ item.title }}</h4>
                <p>{{ item.desc }}</p>
              </div>
            </router-link>
          </div>
        </el-card>
      </el-col>

      <!-- Right Column: Active Agents -->
      <el-col :xs="24" :lg="8">
        <el-card shadow="never" class="dashboard-card height-100">
          <template #header>
            <div class="card-header">
              <div class="header-title">
                <el-icon class="mr-6"><Avatar /></el-icon>
                <span>活跃 AI 智能体状态</span>
              </div>
            </div>
          </template>
          <div class="agents-list">
            <div class="agent-item" v-for="(agent, idx) in activeAgents" :key="idx">
              <div class="agent-avatar" :style="{ background: agent.gradient }">
                {{ agent.name.charAt(0) }}
              </div>
              <div class="agent-info">
                <div class="agent-name-row">
                  <h4>{{ agent.name }}</h4>
                  <span class="status-tag" :class="agent.statusClass">{{ agent.status }}</span>
                </div>
                <p class="agent-model">绑定模型: {{ agent.model }}</p>
              </div>
              <div class="agent-action">
                <el-button size="small" type="primary" link @click="$router.push('/chat/role')">管理</el-button>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- Bottom Row: Tables & Slices -->
    <el-row :gutter="20" class="tables-row mt-20">
      <!-- Left Table: Recent Uploads -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <div class="card-header">
              <div class="header-title">
                <el-icon class="mr-6"><Document /></el-icon>
                <span>最新导入知识文档</span>
              </div>
            </div>
          </template>
          <el-table :data="recentDocs" size="small" style="width: 100%">
            <el-table-column prop="name" label="文件名" min-width="140" show-overflow-tooltip />
            <el-table-column prop="slices" label="切片数" width="80" align="center" />
            <el-table-column prop="status" label="状态" width="100" align="center">
              <template #default="scope">
                <el-tag :type="scope.row.type" size="small" effect="plain">{{ scope.row.status }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <!-- Right Table: Active Chat Log -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="dashboard-card">
          <template #header>
            <div class="card-header">
              <div class="header-title">
                <el-icon class="mr-6"><Clock /></el-icon>
                <span>最近会话历史记录</span>
              </div>
            </div>
          </template>
          <el-table :data="recentChats" size="small" style="width: 100%">
            <el-table-column prop="roleName" label="AI 角色" width="110" />
            <el-table-column prop="preview" label="最后会话摘要" min-width="150" show-overflow-tooltip />
            <el-table-column prop="time" label="会话时间" width="100" align="right" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, shallowRef, computed } from 'vue'
import { useUserStore } from '@/store/user'
import { 
  User, Avatar, Cpu, Document, Monitor, Connection, 
  Clock, Promotion, Key 
} from '@element-plus/icons-vue'

const userStore = useUserStore()

// Current formatted date
const currentDate = computed(() => {
  const date = new Date()
  const options: Intl.DateTimeFormatOptions = { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' }
  return date.toLocaleDateString('zh-CN', options)
})

// Statistics metadata
const stats = shallowRef([
  { title: '平台用户总数', value: '1,248 人', icon: User, color: '#007aff', bgColor: 'rgba(0, 122, 255, 0.1)', trend: '↑ 12.5%', trendClass: 'up' },
  { title: '活跃 AI 角色', value: '32 个', icon: Avatar, color: '#34c759', bgColor: 'rgba(52, 199, 89, 0.1)', trend: '↑ 4.2%', trendClass: 'up' },
  { title: '已注册大模型', value: '12 款', icon: Cpu, color: '#ff9500', bgColor: 'rgba(255, 149, 0, 0.1)', trend: '持平', trendClass: 'flat' },
  { title: '切片知识文档', value: '542 页', icon: Document, color: '#ff2d55', bgColor: 'rgba(255, 45, 85, 0.1)', trend: '↑ 18.9%', trendClass: 'up' }
])

// Telemetry/System monitoring
const telemetry = ref([
  { label: '大模型 API 调用频次 (QPS)', value: '32 / 100', percentage: 32, color: '#007aff', desc: '平台实时 QPS 正常，请求延时稳定' },
  { label: 'Qdrant 向量知识存储', value: '45,612 条', percentage: 65, color: '#af52de', desc: '已用容量 65%，索引构建通畅' },
  { label: '服务器系统内存占用', value: '7.8G / 16G', percentage: 48, color: '#34c759', desc: '负载 48.7%，微服务容器健康运行' }
])

// Shortcuts config
const shortcuts = shallowRef([
  { title: '模型接入', desc: '注册底层 LLM 的密钥 API-Key 与代理域名', icon: Key, color: '#007aff', bgColor: '#f2f8ff', path: '/chat/model' },
  { title: '管理知识库', desc: '新建行业知识库并配置向量维度', icon: Document, color: '#af52de', bgColor: '#fcf3ff', path: '/knowledge/base' },
  { title: '知识库导入', desc: '批量上传本地 PDF/TXT 并配置分片参数', icon: Promotion, color: '#ff2d55', bgColor: '#fff1f3', path: '/knowledge/document' },
  { title: '创建智能体', desc: '设置助理性格与人设，绑定工具与底层模型', icon: Avatar, color: '#34c759', bgColor: '#f1fcf4', path: '/chat/role' }
])

// Active agents profiles
const activeAgents = ref([
  { name: '智能法律顾问', status: '在线中', statusClass: 'online', model: 'GPT-4o (OpenAI)', gradient: 'linear-gradient(135deg, #007aff, #00c7ff)' },
  { name: '企业财税助手', status: '在线中', statusClass: 'online', model: 'DeepSeek-Chat', gradient: 'linear-gradient(135deg, #af52de, #ff2d55)' },
  { name: '政务客服专家', status: '就绪', statusClass: 'ready', model: 'Qwen-Plus (阿里)', gradient: 'linear-gradient(135deg, #ff9500, #ffcc00)' },
  { name: '合同自检专家', status: '在线中', statusClass: 'online', model: 'GLM-4 (智谱)', gradient: 'linear-gradient(135deg, #34c759, #007aff)' }
])

// Recent upload mock table
const recentDocs = ref([
  { name: '2026年企业劳动纠纷管理规范.pdf', slices: 184, status: '解析成功', type: 'success' },
  { name: '中华人民共和国民法典合同编解读.docx', slices: 456, status: '解析成功', type: 'success' },
  { name: '知识库测试用例样例表.xlsx', slices: 12, status: '解析成功', type: 'success' },
  { name: '上海地区职工最低工资及赔偿基数指引.md', slices: 56, status: '解析成功', type: 'success' }
])

// Recent conversations logs
const recentChats = ref([
  { roleName: '智能法律顾问', preview: '根据劳动合同法第19条规定，三年以上合同试用期最长为...', time: '10分钟前' },
  { roleName: '企业财税助手', preview: '您申报的专项扣除项目中，赡养老人可每月免征税额...', time: '30分钟前' },
  { roleName: '政务客服专家', preview: '关于上海公积金提取的申请流程，您需要先准备...', time: '1小时前' },
  { roleName: '智能法律顾问', preview: '民间借贷借款本金20万元，利息超出LPR的4倍部分不予...', time: '2小时前' }
])
</script>

<style lang="scss" scoped>
.dashboard-container {
  padding: 24px;
  background-color: #f5f5f7; // Apple Signature Light Gray background
  min-height: calc(100vh - 84px);
  color: #1d1d1f; // Apple typography color
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
}

// Typography spacing
.mb-20 { margin-bottom: 20px; }
.mt-20 { margin-top: 20px; }
.mr-6 { margin-right: 6px; }

// Welcome Header
.welcome-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 28px;
  
  .date-badge {
    font-size: 11px;
    font-weight: 700;
    color: #8e8e93;
    text-transform: uppercase;
    letter-spacing: 0.8px;
    display: block;
    margin-bottom: 6px;
  }

  h1 {
    font-size: 28px;
    font-weight: 700;
    color: #1d1d1f;
    margin: 0 0 6px 0;
    letter-spacing: -0.5px;
  }

  .subtitle {
    font-size: 14px;
    color: #8e8e93;
    margin: 0;
  }

  .system-status-indicator {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 6px 14px;
    border-radius: 20px;
    background: #ffffff;
    border: 1px solid rgba(0, 0, 0, 0.05);
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
    
    .pulse-dot {
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: #34c759;
      box-shadow: 0 0 8px #34c759;
      animation: pulse 2.5s infinite;
    }

    .status-text {
      font-size: 12px;
      font-weight: 600;
      color: #34c759;
    }
  }
}

// Stats Cards (Apple Light minimalist style)
.stats-row {
  margin-bottom: 24px;
}

.stat-card {
  background: #ffffff;
  border-radius: 16px;
  padding: 20px;
  border: 1px solid rgba(0, 0, 0, 0.05);
  box-shadow: 0 4px 18px rgba(0, 0, 0, 0.02);
  transition: all 0.25s ease;
  cursor: default;

  &:hover {
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(0, 0, 0, 0.05);
    border-color: rgba(0, 0, 0, 0.1);
  }

  .stat-main {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 12px;
  }

  .stat-info {
    display: flex;
    flex-direction: column;

    .stat-title {
      font-size: 13px;
      color: #8e8e93;
      margin-bottom: 4px;
      font-weight: 500;
    }

    .stat-value {
      font-size: 24px;
      font-weight: 700;
      color: #1d1d1f;
      letter-spacing: -0.5px;
    }
  }

  .stat-icon-wrapper {
    width: 42px;
    height: 42px;
    border-radius: 12px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 20px;
  }

  .stat-footer {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 12px;

    .trend-text {
      font-weight: 600;
      
      &.up { color: #34c759; }
      &.flat { color: #8e8e93; }
      &.down { color: #ff3b30; }
    }

    .footer-label {
      color: #c7c7cc;
    }
  }
}

// Apple minimalist Dashboard Card
.dashboard-card {
  background: #ffffff !important;
  border-radius: 16px !important;
  border: 1px solid rgba(0, 0, 0, 0.05) !important;
  box-shadow: 0 4px 18px rgba(0, 0, 0, 0.02) !important;
  
  :deep(.el-card__header) {
    border-bottom: 1px solid rgba(0, 0, 0, 0.04);
    padding: 18px 20px;
  }

  .card-header {
    display: flex;
    justify-content: space-between;
    align-items: center;

    .header-title {
      display: flex;
      align-items: center;
      font-size: 15px;
      font-weight: 600;
      color: #1d1d1f;
    }
  }
}

// Telemetry Monitor
.telemetry-wrapper {
  padding: 8px 0;

  .telemetry-item {
    display: flex;
    flex-direction: column;
    gap: 8px;

    .telemetry-info {
      display: flex;
      justify-content: space-between;
      align-items: baseline;

      .telemetry-label {
        font-size: 13px;
        color: #8e8e93;
        font-weight: 500;
      }

      .telemetry-val {
        font-size: 15px;
        font-weight: 600;
        color: #1d1d1f;
      }
    }

    .telemetry-desc {
      font-size: 11px;
      color: #c7c7cc;
      line-height: 1.4;
    }
  }
}

// Shortcuts Wrapper
.shortcuts-wrapper {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 15px;
  padding: 5px 0;

  .shortcut-item {
    display: flex;
    align-items: center;
    gap: 15px;
    padding: 16px;
    background: #f5f5f7;
    border-radius: 12px;
    border: 1px solid transparent;
    transition: all 0.25s ease;

    &:hover {
      background: #ffffff;
      border-color: rgba(0, 0, 0, 0.06);
      box-shadow: 0 4px 15px rgba(0, 0, 0, 0.03);
      transform: translateY(-1px);
    }

    .shortcut-icon {
      width: 44px;
      height: 44px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 22px;
      flex-shrink: 0;
    }

    .shortcut-info {
      h4 {
        margin: 0 0 4px 0;
        font-size: 14px;
        font-weight: 600;
        color: #1d1d1f;
      }

      p {
        margin: 0;
        font-size: 12px;
        color: #8e8e93;
        line-height: 1.4;
      }
    }
  }
}

// Active Agents
.agents-list {
  display: flex;
  flex-direction: column;
  gap: 16px;

  .agent-item {
    display: flex;
    align-items: center;
    gap: 15px;
    padding: 10px 0;
    border-bottom: 1px solid rgba(0, 0, 0, 0.03);

    &:last-child {
      border-bottom: none;
      padding-bottom: 0;
    }

    .agent-avatar {
      width: 40px;
      height: 40px;
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      color: #ffffff;
      font-weight: bold;
      font-size: 16px;
      flex-shrink: 0;
    }

    .agent-info {
      flex-grow: 1;

      .agent-name-row {
        display: flex;
        align-items: center;
        gap: 8px;
        margin-bottom: 4px;

        h4 {
          margin: 0;
          font-size: 14px;
          font-weight: 600;
          color: #1d1d1f;
        }

        .status-tag {
          font-size: 10px;
          padding: 2px 8px;
          border-radius: 10px;
          font-weight: 600;
          
          &.online {
            background: rgba(52, 199, 89, 0.1);
            color: #34c759;
          }
          &.ready {
            background: rgba(0, 122, 255, 0.1);
            color: #007aff;
          }
        }
      }

      .agent-model {
        margin: 0;
        font-size: 11px;
        color: #8e8e93;
      }
    }
  }
}

// Tables styling
:deep(.el-table) {
  --el-table-header-bg-color: #f5f5f7;
  --el-table-tr-bg-color: #ffffff;
  color: #1d1d1f;

  thead th {
    font-weight: 600;
    color: #1d1d1f;
  }
}

// Pulse keyframes
@keyframes pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(52, 199, 89, 0.4);
  }
  70% {
    box-shadow: 0 0 0 8px rgba(52, 199, 89, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(52, 199, 89, 0);
  }
}
</style>
