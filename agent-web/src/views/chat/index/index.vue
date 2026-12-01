<template>
  <div class="chat-fullscreen-layout" :class="{ 'dark-theme': isDark }">
    <!-- Top Header Navigation Bar -->
    <header class="chat-top-header">
      <div class="header-left">
        <button
          class="icon-btn sidebar-toggle-btn"
          :title="sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'"
          @click="sidebarCollapsed = !sidebarCollapsed"
        >
          <el-icon><Fold v-if="!sidebarCollapsed" /><Expand v-else /></el-icon>
        </button>

        <div class="header-logo" @click="goHome">
          <div class="logo-mark">
            <el-icon><Cpu /></el-icon>
          </div>
          <div class="logo-info">
            <span class="logo-title">智能体工作台</span>
            <span class="logo-tag">Agent OS</span>
          </div>
        </div>

        <div v-if="activeConv" class="active-conv-pill">
          <span class="dot"></span>
          <span class="conv-title">{{ activeConv.title || '新会话' }}</span>
          <span class="conv-model-badge">{{ activeConv.model || '标准大模型' }}</span>
        </div>
      </div>

      <div class="header-right">
        <!-- Theme Controls -->
        <div class="theme-tools">
          <!-- Light / Dark Toggle -->
          <button class="icon-btn" :title="isDark ? '切换浅色模式' : '切换暗黑模式'" @click="toggleDarkMode">
            <el-icon><Sunny v-if="isDark" /><Moon v-else /></el-icon>
          </button>

          <!-- Theme Palette Customizer -->
          <el-popover placement="bottom-end" :width="240" trigger="click">
            <template #reference>
              <button class="icon-btn" title="自定义主题色">
                <el-icon><Brush /></el-icon>
              </button>
            </template>
            <div class="theme-palette-popover">
              <div class="popover-title">预设主题色</div>
              <div class="preset-colors">
                <div
                  v-for="preset in themePresets"
                  :key="preset.key"
                  class="color-dot"
                  :style="{ backgroundColor: preset.color }"
                  :class="{ active: currentThemeColor === preset.color }"
                  :title="preset.name"
                  @click="setPrimaryColor(preset.color)"
                ></div>
              </div>
              <div class="custom-color-row">
                <span>自定义：</span>
                <el-color-picker
                  v-model="customColorVal"
                  size="small"
                  @change="handleCustomColorChange"
                />
              </div>
            </div>
          </el-popover>
        </div>

        <!-- Back to Admin Panel Link -->
        <el-button
          class="admin-link-btn"
          size="small"
          round
          @click="openAdminPanel"
        >
          <el-icon class="mr-4"><Setting /></el-icon>
          管理控制台
        </el-button>

        <!-- User / Guest Profile -->
        <div class="user-status-section">
          <template v-if="!isLoggedIn">
            <span class="guest-quota-badge">
              访客体验 {{ 3 - guestChatCount }}/3
            </span>
            <el-button
              type="primary"
              size="small"
              round
              class="login-trigger-btn"
              @click="showLoginDialog = true"
            >
              登录
            </el-button>
          </template>
          <template v-else>
            <div class="user-chip">
              <el-avatar :size="28" class="user-avatar">{{ (loggedInUser || 'U').charAt(0) }}</el-avatar>
              <span class="user-name">{{ loggedInUser }}</span>
            </div>
          </template>
        </div>
      </div>
    </header>

    <!-- Main Workspace Frame -->
    <div class="chat-main-frame">
      <!-- Left Sidebar: Conversations list -->
      <aside class="chat-sidebar" :class="{ collapsed: sidebarCollapsed }">
        <div class="sidebar-header">
          <button class="new-conversation-btn" @click="createNewChat">
            <el-icon class="btn-icon"><Plus /></el-icon>
            <span class="btn-text">开启新对话</span>
          </button>
          <div class="search-box">
            <el-input
              v-model="searchQuery"
              placeholder="搜索历史会话..."
              :prefix-icon="Search"
              clearable
              size="small"
              class="sidebar-search-input"
            />
          </div>
        </div>

        <div v-loading="sidebarLoading" class="conversation-list-container">
          <!-- Pinned conversations -->
          <div v-if="pinnedConversations.length > 0" class="conv-group">
            <div class="group-title">
              <el-icon><StarFilled /></el-icon>
              <span>置顶会话</span>
            </div>
            <div
              v-for="item in pinnedConversations"
              :key="item.id"
              class="conversation-item"
              :class="{ active: activeId === item.id }"
              @click="selectConversation(item, $event)"
            >
              <div class="item-avatar" :style="{ background: getRoleGradient(item.roleId) }">
                {{ getRoleInitial(item.roleId) }}
              </div>
              <div class="item-content">
                <div class="item-title-row">
                  <span class="item-title" :title="item.title">{{ item.title || '新对话' }}</span>
                </div>
                <div class="item-meta-row">
                  <span class="model-tag">{{ item.model || '通用模型' }}</span>
                </div>
              </div>

              <!-- Context Actions -->
              <div class="item-actions">
                <el-dropdown trigger="click" @command="(cmd: any) => handleCommand(cmd, item)">
                  <span class="more-btn" @click.stop><el-icon><MoreFilled /></el-icon></span>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="pin">取消置顶</el-dropdown-item>
                      <el-dropdown-item command="rename">重命名</el-dropdown-item>
                      <el-dropdown-item command="delete" divided class="text-danger">删除会话</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
          </div>

          <!-- Unpinned regular conversations -->
          <div v-if="unpinnedConversations.length > 0" class="conv-group">
            <div class="group-title">
              <span>最近对话</span>
            </div>
            <div
              v-for="item in unpinnedConversations"
              :key="item.id"
              class="conversation-item"
              :class="{ active: activeId === item.id }"
              @click="selectConversation(item, $event)"
            >
              <div class="item-avatar" :style="{ background: getRoleGradient(item.roleId) }">
                {{ getRoleInitial(item.roleId) }}
              </div>
              <div class="item-content">
                <div class="item-title-row">
                  <span class="item-title" :title="item.title">{{ item.title || '新对话' }}</span>
                </div>
                <div class="item-meta-row">
                  <span class="model-tag">{{ item.model || '通用模型' }}</span>
                </div>
              </div>

              <!-- Context Actions -->
              <div class="item-actions">
                <el-dropdown trigger="click" @command="(cmd: any) => handleCommand(cmd, item)">
                  <span class="more-btn" @click.stop><el-icon><MoreFilled /></el-icon></span>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item command="pin">置顶会话</el-dropdown-item>
                      <el-dropdown-item command="rename">重命名</el-dropdown-item>
                      <el-dropdown-item command="delete" divided class="text-danger">删除会话</el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
          </div>

          <div v-if="filteredConversations.length === 0" class="empty-conversations">
            <el-empty description="暂无历史对话" :image-size="48" />
          </div>
        </div>
      </aside>

      <!-- Right Workspace: Chat main area -->
      <main class="chat-workspace">
        <!-- 1. Landing View: ChatGPT / DeepSeek minimal centered stream -->
        <div v-if="!activeId" class="landing-view">
          <div class="landing-content-box">
            <div class="landing-hero-badge">
              <span class="pulse-indicator"></span>
              <span>Next-Gen Agent Ecosystem</span>
            </div>

            <h1 class="landing-headline">
              {{ greetingText }}
            </h1>
            <p class="landing-subhead">
              随时在此开启深度思考、RAG 向量知识库检索与多步自主任务规划。
            </p>

            <!-- Centered Hero Input Dock -->
            <div class="hero-dock-card">
              <div class="hero-dock-toggles">
                <button
                  class="pill-toggle-btn"
                  :class="{ active: useSearch }"
                  @click="useSearch = !useSearch"
                >
                  <el-icon><Search /></el-icon>
                  <span>联网搜索</span>
                </button>
                <button
                  class="pill-toggle-btn"
                  :class="{ active: useReasoning }"
                  @click="useReasoning = !useReasoning"
                >
                  <el-icon><Opportunity /></el-icon>
                  <span>深度思考</span>
                </button>
                <button
                  class="pill-toggle-btn"
                  :class="{ active: usePlan }"
                  @click="usePlan = !usePlan"
                >
                  <el-icon><Cpu /></el-icon>
                  <span>自主规划</span>
                </button>

                <el-popover
                  placement="top-start"
                  :width="260"
                  trigger="click"
                >
                  <template #reference>
                    <button
                      class="pill-toggle-btn"
                      :class="{ active: selectedGraphId !== undefined }"
                      type="button"
                    >
                      <el-icon><Connection /></el-icon>
                      <span>{{ selectedGraphName || '工作流' }}</span>
                      <el-icon
                        v-if="selectedGraphId !== undefined"
                        class="clear-workflow-icon"
                        @click.stop="clearSelectedGraph"
                      ><Close /></el-icon>
                    </button>
                  </template>
                  <div class="workflow-selector-popover">
                    <div class="popover-title">选择挂载的有环工作流</div>
                    <el-select
                      v-model="selectedGraphId"
                      placeholder="请选择工作流"
                      clearable
                      filterable
                      style="width: 100%"
                    >
                      <el-option
                        v-for="g in graphList"
                        :key="g.id"
                        :label="g.name"
                        :value="g.id"
                      >
                        <div style="display: flex; justify-content: space-between; align-items: center">
                          <span>{{ g.name }}</span>
                          <span style="font-size: 11px; color: #909399; margin-left: 8px">{{ g.code }}</span>
                        </div>
                      </el-option>
                    </el-select>
                    <div class="workflow-hint">
                      💡 提示：无论是否开启自主规划，选择工作流后，系统将由工作流状态机驱动多节点执行。
                    </div>
                  </div>
                </el-popover>
              </div>

              <div class="hero-input-wrapper">
                <textarea
                  v-model="heroInput"
                  placeholder="向 AI 智能体提问，或描述您想要解决的任务目标..."
                  class="hero-textarea"
                  rows="3"
                  @keydown="handleHeroEnterKey"
                ></textarea>

                <div class="hero-dock-bottom">
                  <div class="dock-role-selector">
                    <span class="selector-label">执行角色：</span>
                    <el-select
                      v-model="selectedRoleId"
                      placeholder="选择角色"
                      size="small"
                      class="role-select"
                    >
                      <el-option
                        v-for="r in roleList"
                        :key="r.id"
                        :label="r.name"
                        :value="r.id"
                      />
                    </el-select>
                  </div>

                  <button
                    class="send-hero-btn"
                    :disabled="!heroInput.trim()"
                    @click="handleHeroSend"
                  >
                    <el-icon><Top /></el-icon>
                  </button>
                </div>
              </div>
            </div>

            <!-- Role Quick Pick Cards -->
            <div class="role-cards-section">
              <div class="section-label">或选择专属智能体开启动态协同：</div>
              <div v-loading="rolesLoading" class="role-cards-grid">
                <div
                  v-for="role in roleList.slice(0, 4)"
                  :key="role.id"
                  class="role-card"
                  @click="startChatWithRole(role)"
                >
                  <div class="role-card-header">
                    <div class="role-card-avatar" :style="{ background: getRoleGradient(role.id) }">
                      {{ (role.name || '智').charAt(0) }}
                    </div>
                    <div class="role-card-name-block">
                      <span class="role-card-name">{{ role.name }}</span>
                      <span class="role-card-cat">{{ role.category || '通用助理' }}</span>
                    </div>
                  </div>
                  <p class="role-card-desc">{{ role.description || '具备专业领域知识和工具链调用的智能体' }}</p>
                  <div class="role-card-footer">
                    <span class="action-hint">开启会话 &rarr;</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 2. Active Conversation Stream View -->
        <div v-else class="active-chat-view">
          <!-- Conversation Sub-Header Toolbar -->
          <div class="chat-sub-header">
            <div class="sub-header-left">
              <div class="current-role-avatar" :style="{ background: getRoleGradient(activeConv?.roleId) }">
                {{ getRoleInitial(activeConv?.roleId) }}
              </div>
              <div class="current-role-details">
                <div class="role-name-row">
                  <span class="role-name">{{ getActiveRoleName() }}</span>
                  <span class="model-badge-sub">{{ activeConv?.model || '已就绪' }}</span>
                </div>
                <span class="role-desc-preview">{{ getActiveRoleDesc() }}</span>
              </div>
            </div>

            <div class="sub-header-right">
              <el-tooltip content="导出对话纪要" placement="bottom">
                <button class="action-icon-btn" @click="exportConversation">
                  <el-icon><Download /></el-icon>
                </button>
              </el-tooltip>
            </div>
          </div>

          <!-- Message History Stream Container -->
          <div ref="messageContainerRef" class="messages-scroll-area" @scroll="handleScroll">
            <div class="messages-inner-wrapper">
              <div
                v-for="msg in messages"
                :key="msg.id"
                class="message-row"
                :class="msg.type === 'user' ? 'message-user' : 'message-assistant'"
              >
                <!-- Assistant Avatar -->
                <div v-if="msg.type === 'assistant'" class="msg-avatar assistant-avatar" :style="{ background: getRoleGradient(activeConv?.roleId) }">
                  <el-icon><Cpu /></el-icon>
                </div>

                <div class="message-bubble-wrapper">
                  <!-- User Message Bubble -->
                  <div v-if="msg.type === 'user'" class="user-bubble">
                    <div class="bubble-text">{{ msg.content }}</div>
                  </div>

                  <!-- Assistant Message Wrapper -->
                  <div v-else class="assistant-content-card">
                    <!-- DeepSeek Style Collapsible Reasoning Box with Dynamic Thinking Animations -->
                    <div
                      v-if="msg.reasoningContent || (generating && !msg.content)"
                      class="reasoning-box"
                      :class="{ expanded: msg.showReasoning, 'is-thinking': (generating && !msg.content) }"
                    >
                      <div class="reasoning-header" @click="msg.showReasoning = !msg.showReasoning">
                        <div class="reasoning-label">
                          <template v-if="generating && !msg.content">
                            <span class="thinking-aura-ring">
                              <span class="aura-spinner"></span>
                            </span>
                            <span class="label-text active-thinking-text">
                              正在深度思考
                              <span class="animated-dots">
                                <span>.</span><span>.</span><span>.</span>
                              </span>
                            </span>
                            <span class="live-timer-badge">{{ currentThinkingTime }}s</span>
                          </template>
                          <template v-else>
                            <el-icon class="done-icon"><Opportunity /></el-icon>
                            <span class="label-text">已完成深度思考</span>
                            <span v-if="msg.thinkingDuration" class="duration-badge">
                              耗时 {{ msg.thinkingDuration }} 秒
                            </span>
                          </template>
                        </div>
                        <el-icon class="toggle-arrow" :class="{ rotated: msg.showReasoning }">
                          <ArrowRight />
                        </el-icon>
                      </div>

                      <div v-show="msg.showReasoning" class="reasoning-body">
                        <!-- Dynamic Shimmer Animation when reasoning is starting -->
                        <div v-if="!msg.reasoningContent && generating" class="thinking-live-anim">
                          <div class="anim-shimmer-bar"></div>
                          <div class="anim-shimmer-bar short"></div>
                          <div class="anim-status-row">
                            <span class="sparkle-icon">✨</span>
                            <span>智能体正在调用知识网络、推演多步事实依据...</span>
                          </div>
                        </div>

                        <!-- Render reasoning text when available -->
                        <div v-else class="reasoning-inner-text">
                          {{ msg.reasoningContent }}
                          <span v-if="generating && !msg.content" class="thinking-cursor"></span>
                        </div>
                      </div>
                    </div>

                    <!-- Main Markdown Response Content -->
                    <div
                      class="markdown-content"
                      v-html="renderMarkdown(msg.content)"
                      @click="handleContentClick"
                    ></div>

                    <!-- Knowledge Segments Citations -->
                    <div v-if="msg.segments && msg.segments.length > 0" class="citations-block">
                      <div class="citations-header">
                        <el-icon><Document /></el-icon>
                        <span>RAG 知识库检索参考 ({{ msg.segments.length }})</span>
                      </div>
                      <div class="citation-pills">
                        <el-popover
                          v-for="(seg, idx) in msg.segments"
                          :key="idx"
                          placement="top"
                          :width="320"
                          trigger="hover"
                        >
                          <template #reference>
                            <span class="citation-pill">
                              {{ seg.documentName || `分段 #${Number(idx) + 1}` }}
                            </span>
                          </template>
                          <div class="citation-preview-content">
                            <div class="citation-popover-title">{{ seg.documentName || '知识片段' }}</div>
                            <div class="citation-popover-body">{{ seg.content }}</div>
                          </div>
                        </el-popover>
                      </div>
                    </div>

                    <!-- Web Search Pages Citations -->
                    <div v-if="msg.webSearchPages && msg.webSearchPages.length > 0" class="citations-block">
                      <div class="citations-header">
                        <el-icon><Search /></el-icon>
                        <span>联网搜索来源 ({{ msg.webSearchPages.length }})</span>
                      </div>
                      <div class="citation-pills">
                        <a
                          v-for="(web, idx) in msg.webSearchPages"
                          :key="idx"
                          :href="web.url"
                          target="_blank"
                          class="citation-pill search-pill"
                        >
                          {{ web.title || `网页来源 #${Number(idx) + 1}` }}
                        </a>
                      </div>
                    </div>
                  </div>
                </div>

                <!-- User Avatar -->
                <div v-if="msg.type === 'user'" class="msg-avatar user-avatar">
                  {{ (loggedInUser || 'U').charAt(0) }}
                </div>
              </div>

              <!-- Bottom breathing spacer to prevent dock overlap -->
              <div class="bottom-scroll-spacer"></div>
            </div>
          </div>

          <!-- Bottom Floating Input Dock -->
          <div class="chat-bottom-dock">
            <div class="dock-container">
              <!-- Textarea Row on Top -->
              <div class="dock-input-row">
                <textarea
                  v-model="inputMessage"
                  placeholder="向 AI 提问... (Shift + Enter 换行，Enter 发送)"
                  class="dock-textarea"
                  rows="2"
                  @keydown="handleEnterKey"
                ></textarea>
              </div>

              <!-- Bottom Control Bar: Feature Pills on Left, Actions on Right -->
              <div class="dock-bottom-row">
                <div class="dock-toggles-bar">
                  <button
                    class="pill-toggle-btn"
                    :class="{ active: useContext }"
                    @click="useContext = !useContext"
                  >
                    <el-icon><ChatDotRound /></el-icon>
                    <span>携带历史</span>
                  </button>
                  <button
                    class="pill-toggle-btn"
                    :class="{ active: useSearch }"
                    @click="useSearch = !useSearch"
                  >
                    <el-icon><Search /></el-icon>
                    <span>联网搜索</span>
                  </button>
                  <button
                    class="pill-toggle-btn"
                    :class="{ active: useReasoning }"
                    @click="useReasoning = !useReasoning"
                  >
                    <el-icon><Opportunity /></el-icon>
                    <span>深度思考</span>
                  </button>
                  <button
                    class="pill-toggle-btn"
                    :class="{ active: usePlan }"
                    @click="usePlan = !usePlan"
                  >
                    <el-icon><Cpu /></el-icon>
                    <span>自主规划</span>
                  </button>

                  <el-popover
                    placement="top-start"
                    :width="260"
                    trigger="click"
                  >
                    <template #reference>
                      <button
                        class="pill-toggle-btn"
                        :class="{ active: selectedGraphId !== undefined }"
                        type="button"
                      >
                        <el-icon><Connection /></el-icon>
                        <span>{{ selectedGraphName || '工作流' }}</span>
                        <el-icon
                          v-if="selectedGraphId !== undefined"
                          class="clear-workflow-icon"
                          @click.stop="clearSelectedGraph"
                        ><Close /></el-icon>
                      </button>
                    </template>
                    <div class="workflow-selector-popover">
                      <div class="popover-title">选择挂载的有环工作流</div>
                      <el-select
                        v-model="selectedGraphId"
                        placeholder="请选择工作流"
                        clearable
                        filterable
                        style="width: 100%"
                      >
                        <el-option
                          v-for="g in graphList"
                          :key="g.id"
                          :label="g.name"
                          :value="g.id"
                        >
                          <div style="display: flex; justify-content: space-between; align-items: center">
                            <span>{{ g.name }}</span>
                            <span style="font-size: 11px; color: #909399; margin-left: 8px">{{ g.code }}</span>
                          </div>
                        </el-option>
                      </el-select>
                      <div class="workflow-hint">
                        💡 提示：无论是否开启自主规划，选择工作流后，系统将由工作流状态机驱动多节点执行。
                      </div>
                    </div>
                  </el-popover>
                </div>

                <div class="dock-disclaimer">
                  智能体生成的内容可能存在偶然误差，重要决策请结合实际场景审核核验。
                </div>

                <div class="dock-actions">
                  <button
                    v-if="generating"
                    class="stop-btn"
                    title="停止生成"
                    @click="stopGenerating"
                  >
                    <el-icon><VideoPause /></el-icon>
                  </button>
                  <button
                    v-else
                    class="send-btn"
                    :disabled="!inputMessage.trim()"
                    title="发送消息"
                    @click="sendChatMessage"
                  >
                    <el-icon><Top /></el-icon>
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      </main>
    </div>

    <!-- Login Modal Dialog -->
    <el-dialog
      v-model="showLoginDialog"
      title="登录智能体系统"
      width="360px"
      append-to-body
      destroy-on-close
      class="clean-dialog"
    >
      <div class="login-dialog-form">
        <el-input
          v-model="loginForm.username"
          placeholder="用户名"
          :prefix-icon="User"
          class="mb-16"
        />
        <el-input
          v-model="loginForm.password"
          type="password"
          placeholder="密码"
          show-password
          :prefix-icon="Lock"
          class="mb-20"
          @keyup.enter="submitLogin"
        />
        <el-button
          type="primary"
          class="w-full"
          :loading="loginLoading"
          @click="submitLogin"
        >
          立即登录
        </el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue'
import {
  Fold, Expand, Plus, Search, StarFilled, MoreFilled, Sunny, Moon, Brush, Setting,
  Cpu, Top, Opportunity, VideoPause, ChatDotRound, Document, ArrowRight, User, Lock,
  Connection, Close
} from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { marked } from 'marked'

import {
  getConversationList,
  createConversation,
  updateConversationTitle,
  updateConversationPinned,
  deleteConversation
} from '@/api/conversation'
import { getMessagePage } from '@/api/message'
import { getChatRolePage } from '@/api/role'
import { getGraphTemplateList } from '@/api/graph'
import { login, loginGuest } from '@/api/auth'
import { useTheme } from '@/utils/useTheme'

const {
  isDark,
  currentThemeColor,
  themePresets,
  toggleDarkMode,
  setPrimaryColor
} = useTheme()

// State
const sidebarCollapsed = ref(false)
const searchQuery = ref('')
const activeId = ref<number | null>(null)
const conversations = ref<any[]>([])
const messages = ref<any[]>([])
const roleList = ref<any[]>([])
const selectedRoleId = ref<number | null>(null)

// Inputs
const inputMessage = ref('')
const heroInput = ref('')

// Toggles
const useContext = ref(true)
const useSearch = ref(false)
const useReasoning = ref(true)
const usePlan = ref(false)
const graphList = ref<any[]>([])
const selectedGraphId = ref<number | undefined>(undefined)
const selectedGraphName = computed(() => {
  if (!selectedGraphId.value) return ''
  const g = graphList.value.find((item: any) => item.id === selectedGraphId.value)
  return g ? g.name : ''
})
const clearSelectedGraph = () => {
  selectedGraphId.value = undefined
}
const generating = ref(false)
const currentThinkingTime = ref('0.0')
let thinkingTimer: any = null

// Loadings
const sidebarLoading = ref(false)
const rolesLoading = ref(false)
const messageContainerRef = ref<HTMLElement | null>(null)

// Auth
const isLoggedIn = ref(false)
const loggedInUser = ref('')
const guestChatCount = ref(0)
const showLoginDialog = ref(false)
const loginLoading = ref(false)
const loginForm = ref({ username: '', password: '' })
const customColorVal = ref(currentThemeColor.value)

let abortController: AbortController | null = null

// Smart Greeting computed
const greetingText = computed(() => {
  const hour = new Date().getHours()
  if (hour < 12) return '早上好，今天有什么可以帮您？'
  if (hour < 18) return '下午好，准备好开启智能探索了吗？'
  return '晚上好，随时为您提供深度推理与支持。'
})

// Filtered conversations
const filteredConversations = computed(() => {
  let list = conversations.value
  if (searchQuery.value.trim()) {
    const q = searchQuery.value.trim().toLowerCase()
    list = list.filter(c => c.title && c.title.toLowerCase().includes(q))
  }
  return list
})

const pinnedConversations = computed(() => {
  return filteredConversations.value.filter(c => c.pinned)
})

const unpinnedConversations = computed(() => {
  return filteredConversations.value.filter(c => !c.pinned)
})

const activeConv = computed(() => {
  return conversations.value.find(c => c.id === activeId.value)
})

const loadWorkflows = async () => {
  try {
    const res: any = await getGraphTemplateList()
    graphList.value = res.data || []
  } catch (e) {
    console.error('Failed to load workflows', e)
  }
}

// Lifecycle
onMounted(async () => {
  await checkAuthAndInit()
  await Promise.all([loadRoles(), loadConversations(), loadWorkflows()])
})

const checkAuthAndInit = async () => {
  const token = localStorage.getItem('admin_token')
  if (token) {
    isLoggedIn.value = true
    loggedInUser.value = localStorage.getItem('admin_username') || '管理员'
  } else {
    isLoggedIn.value = false
    const guestToken = localStorage.getItem('guest_token')
    if (!guestToken) {
      try {
        const res = await loginGuest() as any
        if (res.code === 0 && res.data?.token) {
          localStorage.setItem('guest_token', res.data.token)
        }
      } catch (err) {
        console.error('获取游客凭证失败', err)
      }
    }
    const countStr = localStorage.getItem('guest_chat_count') || '0'
    guestChatCount.value = parseInt(countStr, 10)
  }
}

const loadRoles = async () => {
  rolesLoading.value = true
  try {
    const res = await getChatRolePage({ pageNo: 1, pageSize: 100 }) as any
    const list = (res.data?.list || []).filter((r: any) => r.status === 'ENABLE' || r.status === 0 || r.status === '正常')
    roleList.value = list
    if (list.length > 0 && !selectedRoleId.value) {
      selectedRoleId.value = list[0].id
    }
  } catch (err) {
    console.error(err)
  } finally {
    rolesLoading.value = false
  }
}

const loadConversations = async () => {
  sidebarLoading.value = true
  try {
    const res = await getConversationList() as any
    conversations.value = res.data || []
  } catch (err) {
    console.error(err)
  } finally {
    sidebarLoading.value = false
  }
}

const getActiveRoleName = () => {
  if (!activeConv.value) return 'AI 智能体'
  const role = roleList.value.find(r => r.id === activeConv.value.roleId)
  return role?.name || activeConv.value.title || '智能助手'
}

const getActiveRoleDesc = () => {
  if (!activeConv.value) return ''
  const role = roleList.value.find(r => r.id === activeConv.value.roleId)
  return role?.description || '专业智能体，支持工具链调用与自主规划'
}

const getRoleInitial = (roleId?: number) => {
  const role = roleList.value.find(r => r.id === roleId)
  return (role?.name || 'AI').charAt(0)
}

const getRoleGradient = (roleId?: number) => {
  const gradients = [
    'linear-gradient(135deg, #2563eb 0%, #3b82f6 100%)',
    'linear-gradient(135deg, #0d9488 0%, #14b8a6 100%)',
    'linear-gradient(135deg, #7c3aed 0%, #8b5cf6 100%)',
    'linear-gradient(135deg, #ea580c 0%, #f97316 100%)',
    'linear-gradient(135deg, #4f46e5 0%, #6366f1 100%)'
  ]
  const idx = Math.abs(Number(roleId || 0)) % gradients.length
  return gradients[idx]
}

const selectConversation = async (item: any, event?: Event) => {
  if (event && (event.target as HTMLElement).closest('.item-actions')) {
    return
  }
  if (generating.value) {
    ElMessage.warning('请等待当前对话生成结束')
    return
  }
  activeId.value = item.id
  messages.value = []

  try {
    const res = await getMessagePage({
      conversationId: item.id,
      pageNo: 1,
      pageSize: 100
    }) as any
    const list = res.data?.list || []
    list.reverse()

    messages.value = list.map((m: any) => ({
      id: m.id,
      type: m.type === 1 || m.type === 'assistant' ? 'assistant' : 'user',
      content: m.content || '',
      reasoningContent: m.reasoningContent || '',
      showReasoning: true,
      segments: m.segments || [],
      webSearchPages: m.webSearchPages || []
    }))

    scrollToBottom(false)
  } catch (err) {
    console.error(err)
  }
}

// Create new chat
const createNewChat = async () => {
  if (roleList.value.length === 0) {
    ElMessage.warning('暂无可用的 AI 角色，请先进入后台创建角色')
    return
  }
  const defaultRole = roleList.value.find(r => r.id === selectedRoleId.value) || roleList.value[0]
  await startChatWithRole(defaultRole)
}

const startChatWithRole = async (role: any) => {
  if (generating.value) {
    ElMessage.warning('请等待当前对话生成结束')
    return
  }
  try {
    const res = await createConversation({
      roleId: role.id,
      modelId: role.modelId,
      model: role.model || role.modelName,
      title: `与 ${role.name} 的对话`
    }) as any

    if (res.code === 0 && res.data) {
      const newId = res.data
      await loadConversations()
      activeId.value = newId
      const newConv = conversations.value.find(c => c.id === newId)
      if (newConv) {
        selectConversation(newConv)
      }
    }
  } catch (err) {
    console.error(err)
  }
}

// Hero Send Handler
const handleHeroEnterKey = (e: KeyboardEvent) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleHeroSend()
  }
}

const handleHeroSend = async () => {
  const text = heroInput.value.trim()
  if (!text) return

  if (roleList.value.length === 0) {
    ElMessage.warning('暂无可用角色，请在后台配置')
    return
  }
  const targetRole = roleList.value.find(r => r.id === selectedRoleId.value) || roleList.value[0]

  try {
    const res = await createConversation({
      roleId: targetRole.id,
      modelId: targetRole.modelId,
      model: targetRole.model || targetRole.modelName,
      title: text.slice(0, 15)
    }) as any

    if (res.code === 0 && res.data) {
      const newId = res.data
      await loadConversations()
      activeId.value = newId
      const newConv = conversations.value.find(c => c.id === newId)
      if (newConv) {
        activeId.value = newId
        messages.value = []
        heroInput.value = ''
        inputMessage.value = text
        await sendChatMessage()
      }
    }
  } catch (err) {
    console.error(err)
  }
}

// Conversation context menu commands
const handleCommand = async (command: string, item: any) => {
  if (command === 'pin') {
    try {
      await updateConversationPinned({ id: item.id, pinned: !item.pinned })
      ElMessage.success(item.pinned ? '取消置顶' : '置顶成功')
      loadConversations()
    } catch (err) {
      console.error(err)
    }
  } else if (command === 'rename') {
    ElMessageBox.prompt('请输入新的会话名称', '重命名会话', {
      confirmButtonText: '保存',
      cancelButtonText: '取消',
      inputValue: item.title,
      inputPattern: /\S+/,
      inputErrorMessage: '名称不能为空'
    }).then(async ({ value }) => {
      try {
        await updateConversationTitle({ id: item.id, title: value })
        ElMessage.success('已重命名')
        loadConversations()
      } catch (err) {
        console.error(err)
      }
    }).catch(() => {})
  } else if (command === 'delete') {
    ElMessageBox.confirm('确定删除该会话及其全部历史记录吗？', '提示', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    }).then(async () => {
      try {
        await deleteConversation(item.id)
        ElMessage.success('删除成功')
        if (activeId.value === item.id) {
          activeId.value = null
          messages.value = []
        }
        loadConversations()
      } catch (err) {
        console.error(err)
      }
    }).catch(() => {})
  }
}

// Send chat message
const handleEnterKey = (e: KeyboardEvent) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    sendChatMessage()
  }
}

const sendChatMessage = async () => {
  if (!inputMessage.value.trim() || generating.value || !activeId.value) return

  if (!isLoggedIn.value && guestChatCount.value >= 3) {
    showLoginDialog.value = true
    return
  }

  const text = inputMessage.value.trim()
  inputMessage.value = ''
  generating.value = true

  messages.value.push({
    id: Date.now(),
    type: 'user',
    content: text
  })
  scrollToBottom(true)

  const aiMessageIdx = messages.value.push({
    id: Date.now() + 1,
    type: 'assistant',
    content: '',
    reasoningContent: '',
    showReasoning: true,
    segments: [],
    webSearchPages: []
  }) - 1

  abortController = new AbortController()
  const token = localStorage.getItem('admin_token') || localStorage.getItem('guest_token') || ''

  // 启动思考计时器 (秒级精度)
  const thinkingStartTime = Date.now()
  currentThinkingTime.value = '0'
  if (thinkingTimer) clearInterval(thinkingTimer)
  thinkingTimer = setInterval(() => {
    currentThinkingTime.value = String(Math.max(1, Math.floor((Date.now() - thinkingStartTime) / 1000)))
  }, 500)

  try {
    const response = await fetch('/api/chat/message/send-stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + token
      },
      body: JSON.stringify({
        conversationId: activeId.value,
        content: text,
        useContext: useContext.value,
        useSearch: useSearch.value,
        useReasoning: useReasoning.value,
        usePlan: usePlan.value,
        graphId: selectedGraphId.value || undefined
      }),
      signal: abortController.signal
    })

    if (!response.ok) {
      throw new Error(`HTTP error! status: ${response.status}`)
    }

    const reader = response.body?.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''

    if (!reader) throw new Error('ReadableStream not supported')

    while (true) {
      const { value, done } = await reader.read()
      if (done) break

      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      buffer = lines.pop() || ''

      for (const line of lines) {
        const cleanLine = line.trim()
        if (!cleanLine || !cleanLine.startsWith('data:')) continue

        const jsonStr = cleanLine.substring(5).trim()
        if (!jsonStr) continue

        try {
          const parsed = JSON.parse(jsonStr)
          if (parsed.code === 0 && parsed.data) {
            const resp = parsed.data
            if (resp.receive) {
              const aiMsg = messages.value[aiMessageIdx]
              if (resp.receive.content) {
                // 正式回复文本到达时，停止思考计时并锁定秒级思考用时
                if (thinkingTimer) {
                  clearInterval(thinkingTimer)
                  thinkingTimer = null
                  aiMsg.thinkingDuration = String(Math.max(1, Math.round((Date.now() - thinkingStartTime) / 1000)))
                }
                aiMsg.content += resp.receive.content
              }
              if (resp.receive.reasoningContent) {
                aiMsg.reasoningContent += resp.receive.reasoningContent
              }
              if (resp.receive.segments && resp.receive.segments.length > 0) {
                aiMsg.segments = resp.receive.segments
              }
              if (resp.receive.webSearchPages && resp.receive.webSearchPages.length > 0) {
                aiMsg.webSearchPages = resp.receive.webSearchPages
              }
              scrollToBottom(true)
            }
          }
        } catch (e) {
          // ignore stream parse errors
        }
      }
    }

    if (!isLoggedIn.value) {
      guestChatCount.value++
      localStorage.setItem('guest_chat_count', guestChatCount.value.toString())
    }
  } catch (err: any) {
    if (err.name === 'AbortError') {
      ElMessage.info('已停止生成')
    } else {
      console.error(err)
      ElMessage.error('对话生成中断，请稍后重试')
    }
  } finally {
    if (thinkingTimer) {
      clearInterval(thinkingTimer)
      thinkingTimer = null
      const aiMsg = messages.value[aiMessageIdx]
      if (aiMsg && !aiMsg.thinkingDuration) {
        aiMsg.thinkingDuration = String(Math.max(1, Math.round((Date.now() - thinkingStartTime) / 1000)))
      }
    }
    generating.value = false
    abortController = null
  }
}

const stopGenerating = () => {
  if (thinkingTimer) {
    clearInterval(thinkingTimer)
    thinkingTimer = null
  }
  if (abortController) {
    abortController.abort()
  }
}


const exportConversation = () => {
  if (messages.value.length === 0) {
    ElMessage.warning('当前暂无可导出的消息')
    return
  }
  let md = `# 会话纪要: ${activeConv.value?.title || '新会话'}\n\n`
  messages.value.forEach(m => {
    md += `### ${m.type === 'user' ? '用户' : 'AI 智能体'}\n`
    if (m.reasoningContent) {
      md += `> **深度思考**: \n> ${m.reasoningContent.replace(/\n/g, '\n> ')}\n\n`
    }
    md += `${m.content}\n\n---\n\n`
  })

  const blob = new Blob([md], { type: 'text/markdown;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `${activeConv.value?.title || '会话记录'}_${Date.now()}.md`
  a.click()
  URL.revokeObjectURL(url)
  ElMessage.success('已导出 Markdown 文件')
}

// Markdown rendering & Code block copy
const renderMarkdown = (text: string) => {
  if (!text) return ''
  try {
    return marked.parse(text) as string
  } catch (e) {
    return text
  }
}

const handleContentClick = (e: MouseEvent) => {
  const target = e.target as HTMLElement
  if (target.classList.contains('copy-code-btn')) {
    const codeBlock = target.closest('pre')?.querySelector('code')
    if (codeBlock) {
      navigator.clipboard.writeText(codeBlock.innerText).then(() => {
        ElMessage.success('代码已复制到剪贴板')
      })
    }
  }
}

const scrollToBottom = (smooth = true) => {
  nextTick(() => {
    if (messageContainerRef.value) {
      messageContainerRef.value.scrollTo({
        top: messageContainerRef.value.scrollHeight,
        behavior: smooth ? 'smooth' : 'auto'
      })
    }
  })
}

const handleScroll = () => {}

// Helpers
const openAdminPanel = () => {
  window.open('/', '_blank')
}

const goHome = () => {
  activeId.value = null
  messages.value = []
}

const handleCustomColorChange = (val: string | null) => {
  if (val) setPrimaryColor(val)
}

const submitLogin = async () => {
  if (!loginForm.value.username || !loginForm.value.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loginLoading.value = true
  try {
    const res = await login({
      username: loginForm.value.username,
      password: loginForm.value.password
    }) as any

    if (res.code === 0 && res.data?.token) {
      ElMessage.success('登录成功')
      localStorage.setItem('admin_token', res.data.token)
      localStorage.setItem('admin_username', res.data.username || loginForm.value.username)
      isLoggedIn.value = true
      loggedInUser.value = res.data.username || loginForm.value.username
      showLoginDialog.value = false
      loginForm.value.username = ''
      loginForm.value.password = ''
      await loadConversations()
    }
  } catch (err) {
    console.error(err)
  } finally {
    loginLoading.value = false
  }
}
</script>

<style lang="scss" scoped>
/* ==========================================================================
   Full Screen Layout & Container
   ========================================================================== */
.chat-fullscreen-layout {
  height: 100vh;
  width: 100vw;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background-color: var(--bg-canvas, #f8fafc);
  color: var(--text-primary, #0f172a);
  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  transition: background-color 0.25s ease, color 0.25s ease;
}

/* ==========================================================================
   Top Header Navigation Bar
   ========================================================================== */
.chat-top-header {
  height: 56px;
  min-height: 56px;
  background-color: var(--bg-surface-glass, rgba(255, 255, 255, 0.85));
  backdrop-filter: blur(16px);
  border-bottom: 1px solid var(--border-subtle);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  z-index: 100;

  .header-left {
    display: flex;
    align-items: center;
    gap: 16px;

    .sidebar-toggle-btn {
      color: var(--text-secondary);
    }

    .header-logo {
      display: flex;
      align-items: center;
      gap: 10px;
      cursor: pointer;
      user-select: none;

      .logo-mark {
        width: 32px;
        height: 32px;
        border-radius: var(--radius-sm, 8px);
        background: var(--theme-primary-gradient);
        color: #ffffff;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 18px;
        box-shadow: 0 2px 10px var(--theme-primary-light);
      }

      .logo-info {
        display: flex;
        align-items: center;
        gap: 8px;

        .logo-title {
          font-size: 15px;
          font-weight: 600;
          color: var(--text-primary);
          letter-spacing: -0.2px;
        }

        .logo-tag {
          font-size: 10px;
          padding: 1px 6px;
          border-radius: 9999px;
          background: var(--theme-primary-light);
          color: var(--theme-primary);
          font-weight: 600;
        }
      }
    }

    .active-conv-pill {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 4px 12px;
      border-radius: 9999px;
      background: var(--bg-subtle);
      border: 1px solid var(--border-subtle);
      font-size: 13px;

      .dot {
        width: 6px;
        height: 6px;
        border-radius: 50%;
        background-color: #10b981;
      }

      .conv-title {
        max-width: 180px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        color: var(--text-primary);
        font-weight: 500;
      }

      .conv-model-badge {
        font-size: 11px;
        color: var(--text-muted);
        background: var(--bg-surface);
        padding: 1px 6px;
        border-radius: 4px;
      }
    }
  }

  .header-right {
    display: flex;
    align-items: center;
    gap: 16px;

    .theme-tools {
      display: flex;
      align-items: center;
      gap: 6px;
    }

    .admin-link-btn {
      background: var(--bg-subtle);
      border: 1px solid var(--border-subtle);
      color: var(--text-secondary);
      font-size: 12px;
      font-weight: 500;
      transition: all 0.2s ease;

      &:hover {
        background: var(--theme-primary-light);
        color: var(--theme-primary);
        border-color: var(--theme-primary);
      }
    }

    .user-status-section {
      display: flex;
      align-items: center;
      gap: 10px;

      .guest-quota-badge {
        font-size: 12px;
        color: var(--text-muted);
        background: var(--bg-subtle);
        padding: 4px 10px;
        border-radius: 9999px;
        border: 1px solid var(--border-subtle);
      }

      .user-chip {
        display: flex;
        align-items: center;
        gap: 8px;

        .user-avatar {
          background: var(--theme-primary-gradient);
          color: #fff;
          font-weight: 600;
          font-size: 12px;
        }

        .user-name {
          font-size: 13px;
          color: var(--text-primary);
          font-weight: 500;
        }
      }
    }
  }
}

/* ==========================================================================
   Icon Button & Common Styles
   ========================================================================== */
.icon-btn {
  width: 34px;
  height: 34px;
  border-radius: var(--radius-sm, 8px);
  border: 1px solid transparent;
  background: transparent;
  color: var(--text-secondary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  cursor: pointer;
  transition: all 0.2s ease;

  &:hover {
    background: var(--bg-hover);
    color: var(--text-primary);
    border-color: var(--border-subtle);
  }
}

/* Theme Palette Popover */
.theme-palette-popover {
  padding: 8px 4px;

  .popover-title {
    font-size: 12px;
    font-weight: 600;
    color: var(--text-muted);
    margin-bottom: 10px;
  }

  .preset-colors {
    display: flex;
    gap: 10px;
    margin-bottom: 14px;

    .color-dot {
      width: 24px;
      height: 24px;
      border-radius: 50%;
      cursor: pointer;
      transition: transform 0.2s ease, box-shadow 0.2s ease;

      &:hover {
        transform: scale(1.15);
      }

      &.active {
        box-shadow: 0 0 0 2px var(--bg-surface), 0 0 0 4px var(--theme-primary);
      }
    }
  }

  .custom-color-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    font-size: 12px;
    color: var(--text-secondary);
  }
}

/* ==========================================================================
   Main Workspace Frame
   ========================================================================== */
.chat-main-frame {
  flex: 1;
  display: flex;
  overflow: hidden;
  position: relative;
}

/* ==========================================================================
   Left Sidebar: Conversations List
   ========================================================================== */
.chat-sidebar {
  width: 280px;
  min-width: 280px;
  background-color: var(--bg-surface);
  border-right: 1px solid var(--border-subtle);
  display: flex;
  flex-direction: column;
  transition: width 0.25s cubic-bezier(0.4, 0, 0.2, 1), margin-left 0.25s ease;
  z-index: 50;

  &.collapsed {
    width: 0;
    min-width: 0;
    margin-left: -280px;
    overflow: hidden;
  }

  .sidebar-header {
    padding: 16px;
    border-bottom: 1px solid var(--border-subtle);
    display: flex;
    flex-direction: column;
    gap: 12px;

    .new-conversation-btn {
      width: 100%;
      height: 40px;
      border-radius: var(--radius-md, 12px);
      background: var(--theme-primary-gradient);
      color: #ffffff;
      border: none;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      font-size: 14px;
      font-weight: 500;
      cursor: pointer;
      box-shadow: 0 2px 10px var(--theme-primary-light);
      transition: all 0.2s ease;

      &:hover {
        transform: translateY(-1px);
        box-shadow: 0 4px 16px var(--theme-primary-light);
      }
    }

    .sidebar-search-input {
      :deep(.el-input__wrapper) {
        border-radius: var(--radius-sm, 8px) !important;
        background: var(--bg-subtle) !important;
      }
    }
  }

  .conversation-list-container {
    flex: 1;
    overflow-y: auto;
    padding: 12px 10px;

    .conv-group {
      margin-bottom: 16px;

      .group-title {
        display: flex;
        align-items: center;
        gap: 6px;
        font-size: 11px;
        font-weight: 600;
        color: var(--text-muted);
        padding: 4px 10px 8px;
        letter-spacing: 0.4px;
        text-transform: uppercase;
      }
    }

    .conversation-item {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 10px 12px;
      border-radius: var(--radius-md, 12px);
      cursor: pointer;
      border: 1px solid transparent;
      margin-bottom: 4px;
      transition: all 0.18s ease;

      &:hover {
        background-color: var(--bg-hover);
        .item-actions {
          opacity: 1;
        }
      }

      &.active {
        background-color: var(--theme-primary-light);
        border-color: var(--theme-primary-light-hover);
        .item-title {
          color: var(--theme-primary);
          font-weight: 600;
        }
      }

      .item-avatar {
        width: 32px;
        height: 32px;
        min-width: 32px;
        border-radius: 50%;
        color: #ffffff;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 13px;
        font-weight: 600;
      }

      .item-content {
        flex: 1;
        min-width: 0;

        .item-title-row {
          .item-title {
            font-size: 13px;
            color: var(--text-primary);
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
            display: block;
          }
        }

        .item-meta-row {
          margin-top: 2px;
          .model-tag {
            font-size: 10px;
            color: var(--text-muted);
            background: var(--bg-subtle);
            padding: 1px 4px;
            border-radius: 4px;
          }
        }
      }

      .item-actions {
        opacity: 0;
        transition: opacity 0.15s ease;

        .more-btn {
          color: var(--text-muted);
          padding: 4px;
          border-radius: 4px;
          &:hover {
            color: var(--text-primary);
            background: var(--bg-hover);
          }
        }
      }
    }

    .empty-conversations {
      padding: 40px 0;
    }
  }
}

/* ==========================================================================
   Right Workspace Main Container
   ========================================================================== */
.chat-workspace {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background-color: var(--bg-canvas);
  position: relative;
}

/* ==========================================================================
   Landing View: ChatGPT / DeepSeek Centered Hero
   ========================================================================== */
.landing-view {
  flex: 1;
  overflow-y: auto;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;

  .landing-content-box {
    max-width: 880px;
    width: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    text-align: center;
    transition: max-width 0.2s ease;

    @media (min-width: 1500px) {
      max-width: 1080px;
    }

    @media (min-width: 1920px) {
      max-width: 1280px;
    }

    .landing-hero-badge {
      display: inline-flex;
      align-items: center;
      gap: 8px;
      padding: 4px 12px;
      border-radius: 9999px;
      background: var(--bg-surface);
      border: 1px solid var(--border-subtle);
      font-size: 12px;
      font-weight: 500;
      color: var(--theme-primary);
      margin-bottom: 20px;
      box-shadow: var(--shadow-sm);

      .pulse-indicator {
        width: 6px;
        height: 6px;
        border-radius: 50%;
        background-color: var(--theme-primary);
        animation: pulseGlow 2s infinite;
      }
    }

    .landing-headline {
      font-size: 32px;
      font-weight: 700;
      color: var(--text-primary);
      margin: 0 0 10px;
      letter-spacing: -0.6px;
    }

    .landing-subhead {
      font-size: 15px;
      color: var(--text-secondary);
      margin: 0 0 32px;
      max-width: 580px;
      line-height: 1.6;
    }

    .hero-dock-card {
      width: 100%;
      background: var(--bg-surface);
      border: 1px solid var(--border-subtle);
      border-radius: var(--radius-xl, 24px);
      box-shadow: var(--shadow-float);
      padding: 16px 20px;
      margin-bottom: 36px;
      transition: all 0.25s ease;

      &:focus-within {
        border-color: var(--theme-primary);
        box-shadow: var(--shadow-modal), 0 0 0 3px var(--theme-primary-light);
      }

      .hero-dock-toggles {
        display: flex;
        align-items: center;
        gap: 8px;
        margin-bottom: 12px;
      }

      .hero-input-wrapper {
        .hero-textarea {
          width: 100%;
          border: none;
          background: transparent;
          color: var(--text-primary);
          font-size: 15px;
          line-height: 1.6;
          resize: none;
          outline: none;
          font-family: inherit;

          &::placeholder {
            color: var(--text-muted);
          }
        }

        .hero-dock-bottom {
          display: flex;
          align-items: center;
          justify-content: space-between;
          margin-top: 8px;
          padding-top: 10px;
          border-top: 1px solid var(--border-subtle);

          .dock-role-selector {
            display: flex;
            align-items: center;
            gap: 6px;

            .selector-label {
              font-size: 12px;
              color: var(--text-muted);
            }

            .role-select {
              width: 130px;
            }
          }

          .send-hero-btn {
            width: 36px;
            height: 36px;
            border-radius: 50%;
            background: var(--theme-primary);
            color: #ffffff;
            border: none;
            display: flex;
            align-items: center;
            justify-content: center;
            font-size: 16px;
            cursor: pointer;
            transition: all 0.2s ease;

            &:hover:not(:disabled) {
              background: var(--theme-primary-hover);
              transform: scale(1.05);
            }

            &:disabled {
              background: var(--border-subtle);
              color: var(--text-muted);
              cursor: not-allowed;
            }
          }
        }
      }
    }

    .role-cards-section {
      width: 100%;

      .section-label {
        font-size: 13px;
        color: var(--text-muted);
        text-align: left;
        margin-bottom: 14px;
        font-weight: 500;
      }

      .role-cards-grid {
        display: grid;
        grid-template-columns: repeat(2, 1fr);
        gap: 14px;

        @media (min-width: 1500px) {
          grid-template-columns: repeat(4, 1fr);
        }

        .role-card {
          background: var(--bg-surface);
          border: 1px solid var(--border-subtle);
          border-radius: var(--radius-lg, 18px);
          padding: 16px;
          text-align: left;
          cursor: pointer;
          transition: all 0.2s ease;
          box-shadow: var(--shadow-sm);

          &:hover {
            transform: translateY(-2px);
            border-color: var(--border-hover);
            box-shadow: var(--shadow-subtle);

            .action-hint {
              color: var(--theme-primary);
            }
          }

          .role-card-header {
            display: flex;
            align-items: center;
            gap: 10px;
            margin-bottom: 8px;

            .role-card-avatar {
              width: 36px;
              height: 36px;
              border-radius: 50%;
              color: #ffffff;
              display: flex;
              align-items: center;
              justify-content: center;
              font-size: 14px;
              font-weight: 600;
            }

            .role-card-name-block {
              display: flex;
              flex-direction: column;

              .role-card-name {
                font-size: 14px;
                font-weight: 600;
                color: var(--text-primary);
              }

              .role-card-cat {
                font-size: 11px;
                color: var(--text-muted);
              }
            }
          }

          .role-card-desc {
            font-size: 12px;
            color: var(--text-secondary);
            line-height: 1.5;
            margin: 0 0 10px;
            display: -webkit-box;
            -webkit-line-clamp: 2;
            -webkit-box-orient: vertical;
            overflow: hidden;
          }

          .role-card-footer {
            .action-hint {
              font-size: 11px;
              color: var(--text-muted);
              font-weight: 500;
              transition: color 0.15s ease;
            }
          }
        }
      }
    }
  }
}

/* ==========================================================================
   Active Conversation Stream View
   ========================================================================== */
.active-chat-view {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  position: relative;

  .chat-sub-header {
    height: 52px;
    background: var(--bg-surface);
    border-bottom: 1px solid var(--border-subtle);
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 24px;
    z-index: 20;

    .sub-header-left {
      display: flex;
      align-items: center;
      gap: 12px;

      .current-role-avatar {
        width: 34px;
        height: 34px;
        border-radius: 50%;
        color: #fff;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 14px;
        font-weight: 600;
      }

      .current-role-details {
        display: flex;
        flex-direction: column;

        .role-name-row {
          display: flex;
          align-items: center;
          gap: 8px;

          .role-name {
            font-size: 14px;
            font-weight: 600;
            color: var(--text-primary);
          }

          .model-badge-sub {
            font-size: 10px;
            color: var(--text-muted);
            background: var(--bg-subtle);
            padding: 1px 6px;
            border-radius: 4px;
            border: 1px solid var(--border-subtle);
          }
        }

        .role-desc-preview {
          font-size: 11px;
          color: var(--text-muted);
          max-width: 320px;
          overflow: hidden;
          text-overflow: ellipsis;
          white-space: nowrap;
        }
      }
    }

    .sub-header-right {
      display: flex;
      align-items: center;
      gap: 8px;

      .action-icon-btn {
        width: 32px;
        height: 32px;
        border-radius: var(--radius-sm, 8px);
        border: 1px solid var(--border-subtle);
        background: transparent;
        color: var(--text-secondary);
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 14px;
        cursor: pointer;
        transition: all 0.2s ease;

        &:hover {
          background: var(--bg-hover);
          color: var(--text-primary);
        }

        &.text-danger-hover:hover {
          color: #ef4444;
          border-color: rgba(239, 68, 68, 0.2);
          background: rgba(239, 68, 68, 0.08);
        }
      }
    }
  }

  .messages-scroll-area {
    flex: 1;
    overflow-y: auto;
    padding: 24px 24px 28px;

    .messages-inner-wrapper {
      max-width: 880px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 24px;
      transition: max-width 0.2s ease;

      @media (min-width: 1500px) {
        max-width: 1080px;
      }

      @media (min-width: 1920px) {
        max-width: 1280px;
      }
    }

    .bottom-scroll-spacer {
      height: 24px;
      flex-shrink: 0;
    }

    .message-row {
      display: flex;
      gap: 12px;

      &.message-user {
        justify-content: flex-end;

        .message-bubble-wrapper {
          display: flex;
          justify-content: flex-end;
          width: 100%;
        }

        .user-bubble {
          background: rgba(255, 255, 255, 0.52);
          backdrop-filter: blur(12px);
          -webkit-backdrop-filter: blur(12px);
          border: 1px solid rgba(15, 23, 42, 0.045);
          color: var(--text-primary);
          padding: 12px 18px;
          border-radius: var(--radius-lg, 18px) var(--radius-xs, 4px) var(--radius-lg, 18px) var(--radius-lg, 18px);
          max-width: calc(100% * 2 / 3);
          box-shadow: 0 1px 3px rgba(15, 23, 42, 0.015);
          transition: all 0.25s ease;

          .bubble-text {
            font-size: 14.5px;
            line-height: 1.6;
            white-space: pre-wrap;
            word-break: break-word;
            color: var(--text-primary);
          }
        }
      }

      &.message-assistant {
        justify-content: flex-start;

        .message-bubble-wrapper {
          flex: 1;
          min-width: 0;
        }

        .assistant-content-card {
          flex: 1;
          max-width: 100%;
          background: rgba(255, 255, 255, 0.52);
          backdrop-filter: blur(16px);
          -webkit-backdrop-filter: blur(16px);
          border: 1px solid rgba(15, 23, 42, 0.045);
          border-radius: var(--radius-xs, 4px) var(--radius-lg, 18px) var(--radius-lg, 18px) var(--radius-lg, 18px);
          padding: 18px 22px;
          box-shadow: 0 1px 4px rgba(15, 23, 42, 0.015);
          transition: all 0.25s ease;
        }
      }

      .msg-avatar {
        width: 34px;
        height: 34px;
        min-width: 34px;
        border-radius: 50%;
        display: flex;
        align-items: center;
        justify-content: center;
        font-size: 14px;
        font-weight: 600;
        margin-top: 4px;

        &.user-avatar {
          background: var(--bg-elevated);
          border: 1px solid rgba(15, 23, 42, 0.05);
          color: var(--text-primary);
        }

        &.assistant-avatar {
          color: #ffffff;
        }
      }
    }
  }
}

/* ==========================================================================
   Reasoning / Thinking Process Box (Low Saturation in Light Mode)
   ========================================================================== */
.reasoning-box {
  background: rgba(15, 23, 42, 0.018);
  border: 1px solid rgba(15, 23, 42, 0.045);
  border-radius: var(--radius-md, 12px);
  margin-bottom: 16px;
  overflow: hidden;
  transition: all 0.25s ease;

  &.is-thinking {
    border-color: rgba(15, 23, 42, 0.08);
    background: rgba(15, 23, 42, 0.025);
    box-shadow: none;
  }

  .reasoning-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 8px 14px;
    cursor: pointer;
    user-select: none;

    .reasoning-label {
      display: flex;
      align-items: center;
      gap: 8px;
      font-size: 12.5px;
      font-weight: 500;
      color: var(--text-secondary);

      .done-icon {
        font-size: 14px;
        color: var(--text-muted);
      }

      .thinking-aura-ring {
        width: 15px;
        height: 15px;
        display: inline-flex;
        align-items: center;
        justify-content: center;

        .aura-spinner {
          width: 13px;
          height: 13px;
          border: 2px solid transparent;
          border-top-color: var(--text-secondary);
          border-right-color: rgba(100, 116, 139, 0.25);
          border-radius: 50%;
          animation: spinRing 0.75s linear infinite;
        }
      }

      .active-thinking-text {
        letter-spacing: 0.2px;
        color: var(--text-secondary);
      }

      .animated-dots {
        display: inline-flex;
        margin-left: 1px;
        span {
          display: inline-block;
          animation: dotBounce 1.4s infinite;
          &:nth-child(2) { animation-delay: 0.2s; }
          &:nth-child(3) { animation-delay: 0.4s; }
        }
      }

      .live-timer-badge {
        font-size: 11px;
        font-weight: 500;
        padding: 1px 7px;
        border-radius: 9999px;
        background: rgba(15, 23, 42, 0.04);
        color: var(--text-muted);
        border: 1px solid rgba(15, 23, 42, 0.06);
        box-shadow: none;
      }

      .duration-badge {
        font-size: 11px;
        color: var(--text-muted);
        background: transparent;
        padding: 1px 6px;
        border-radius: 4px;
        border: 1px solid rgba(15, 23, 42, 0.05);
        font-weight: normal;
      }
    }

    .toggle-arrow {
      font-size: 12px;
      color: var(--text-muted);
      transition: transform 0.2s ease;

      &.rotated {
        transform: rotate(90deg);
      }
    }
  }

  .reasoning-body {
    padding: 0 14px 12px;
    border-top: 1px dashed rgba(15, 23, 42, 0.045);

    .thinking-live-anim {
      padding: 12px 2px 4px;
      display: flex;
      flex-direction: column;
      gap: 8px;

      .anim-shimmer-bar {
        height: 8px;
        border-radius: 4px;
        background: linear-gradient(90deg, rgba(15, 23, 42, 0.02) 25%, rgba(15, 23, 42, 0.05) 50%, rgba(15, 23, 42, 0.02) 75%);
        background-size: 200% 100%;
        animation: shimmerWave 1.8s infinite linear;
        width: 82%;

        &.short {
          width: 52%;
        }
      }

      .anim-status-row {
        display: flex;
        align-items: center;
        gap: 6px;
        font-size: 12px;
        color: var(--text-muted);
        margin-top: 4px;

        .sparkle-icon {
          animation: spinRing 4s linear infinite;
          display: inline-block;
          opacity: 0.6;
        }
      }
    }

    .reasoning-inner-text {
      font-size: 12.5px;
      color: var(--text-muted);
      line-height: 1.6;
      white-space: pre-wrap;
      padding-top: 8px;

      .thinking-cursor {
        display: inline-block;
        width: 2px;
        height: 13px;
        background-color: var(--text-muted);
        margin-left: 2px;
        vertical-align: middle;
        animation: blinkCursor 0.8s infinite;
      }
    }
  }
}

/* ==========================================================================
   Dark Theme High-Contrast Elevated Overrides
   ========================================================================== */
.chat-fullscreen-layout.dark-theme,
:global(html.dark) {
  .message-user {
    .user-bubble {
      background: rgba(30, 41, 59, 0.95) !important;
      border: 1px solid rgba(255, 255, 255, 0.18) !important;
      color: #f8fafc !important;
      box-shadow: 0 4px 16px rgba(0, 0, 0, 0.6) !important;

      .bubble-text {
        color: #f8fafc !important;
      }
    }
  }

  .message-assistant {
    .assistant-content-card {
      background: rgba(19, 28, 46, 0.95) !important;
      border: 1px solid rgba(255, 255, 255, 0.16) !important;
      color: #f8fafc !important;
      box-shadow: 0 8px 32px -4px rgba(0, 0, 0, 0.75), 0 0 0 1px rgba(255, 255, 255, 0.06) !important;
    }
  }

  .msg-avatar.user-avatar {
    background: #1e293b !important;
    border: 1px solid rgba(255, 255, 255, 0.18) !important;
    color: #f8fafc !important;
  }

  .reasoning-box {
    background: rgba(13, 20, 34, 0.95) !important;
    border: 1px solid rgba(255, 255, 255, 0.15) !important;

    &.is-thinking {
      border-color: rgba(96, 165, 250, 0.5) !important;
      background: rgba(15, 23, 42, 0.98) !important;
      box-shadow: 0 0 16px -2px rgba(37, 99, 235, 0.25) !important;
    }

    .reasoning-header {
      .reasoning-label {
        color: #f1f5f9 !important;

        .done-icon {
          color: #93c5fd !important;
        }

        .thinking-aura-ring .aura-spinner {
          border-top-color: #60a5fa !important;
          border-right-color: rgba(96, 165, 250, 0.35) !important;
        }

        .active-thinking-text {
          color: #f1f5f9 !important;
        }

        .live-timer-badge {
          background: rgba(30, 41, 59, 0.95) !important;
          color: #93c5fd !important;
          border: 1px solid rgba(96, 165, 250, 0.45) !important;
        }

        .duration-badge {
          background: rgba(255, 255, 255, 0.08) !important;
          border: 1px solid rgba(255, 255, 255, 0.18) !important;
          color: #cbd5e1 !important;
        }
      }

      .toggle-arrow {
        color: #94a3b8 !important;
      }
    }

    .reasoning-body {
      border-top-color: rgba(255, 255, 255, 0.14) !important;

      .thinking-live-anim {
        .anim-shimmer-bar {
          background: linear-gradient(90deg, rgba(255, 255, 255, 0.06) 25%, rgba(255, 255, 255, 0.22) 50%, rgba(255, 255, 255, 0.06) 75%) !important;
        }

        .anim-status-row {
          color: #94a3b8 !important;
        }
      }

      .reasoning-inner-text {
        color: #cbd5e1 !important;

        .thinking-cursor {
          background-color: #93c5fd !important;
        }
      }
    }
  }

  .chat-bottom-dock .dock-container {
    background: rgba(19, 28, 46, 0.96) !important;
    border: 1px solid rgba(255, 255, 255, 0.18) !important;
    box-shadow: 0 8px 36px -4px rgba(0, 0, 0, 0.85) !important;

    .dock-textarea {
      color: #f8fafc !important;
      &::placeholder {
        color: #64748b !important;
      }
    }

    .pill-toggle-btn {
      background: rgba(255, 255, 255, 0.06) !important;
      border: 1px solid rgba(255, 255, 255, 0.14) !important;
      color: #94a3b8 !important;

      &.active {
        background: var(--theme-primary-light) !important;
        border-color: var(--theme-primary) !important;
        color: #60a5fa !important;
      }
    }
  }

  .markdown-content {
    color: #f8fafc !important;

    :deep(code:not(pre code)) {
      background: rgba(255, 255, 255, 0.09) !important;
      color: #93c5fd !important;
      border: 1px solid rgba(255, 255, 255, 0.12) !important;
    }

    :deep(blockquote) {
      border-left-color: rgba(96, 165, 250, 0.6) !important;
      background: rgba(255, 255, 255, 0.05) !important;
      color: #e2e8f0 !important;
    }

    :deep(table) {
      th, td {
        border-color: rgba(255, 255, 255, 0.16) !important;
      }
      th {
        background: rgba(255, 255, 255, 0.08) !important;
        color: #f8fafc !important;
      }
    }
  }
}

@keyframes spinRing {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

@keyframes dotBounce {
  0%, 20% { transform: translateY(0); opacity: 0.3; }
  50% { transform: translateY(-3px); opacity: 1; }
  80%, 100% { transform: translateY(0); opacity: 0.3; }
}

@keyframes shimmerWave {
  0% { background-position: 200% 0; }
  100% { background-position: -200% 0; }
}

@keyframes blinkCursor {
  0%, 100% { opacity: 0; }
  50% { opacity: 1; }
}

/* ==========================================================================
   Markdown Typography & Code Fences
   ========================================================================== */
.markdown-content {
  font-size: 14.5px;
  line-height: 1.7;
  color: var(--text-primary);

  :deep(p) {
    margin: 0 0 12px;
    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(h1), :deep(h2), :deep(h3), :deep(h4) {
    color: var(--text-primary);
    margin: 18px 0 10px;
    font-weight: 600;
  }

  :deep(ul), :deep(ol) {
    margin: 0 0 12px;
    padding-left: 20px;
  }

  :deep(blockquote) {
    margin: 12px 0;
    padding: 8px 16px;
    border-left: 3px solid rgba(15, 23, 42, 0.15);
    background: rgba(15, 23, 42, 0.02);
    border-radius: 0 var(--radius-sm, 8px) var(--radius-sm, 8px) 0;
    color: var(--text-secondary);
  }

  :deep(pre) {
    position: relative;
    background: #1e293b;
    color: #e2e8f0;
    padding: 14px 16px;
    border-radius: var(--radius-md, 12px);
    overflow-x: auto;
    margin: 14px 0;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;

    code {
      background: transparent;
      padding: 0;
      color: inherit;
    }
  }

  :deep(code:not(pre code)) {
    background: rgba(15, 23, 42, 0.04);
    color: var(--text-secondary);
    padding: 2px 6px;
    border-radius: 4px;
    font-size: 13px;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  }

  :deep(table) {
    width: 100%;
    border-collapse: collapse;
    margin: 14px 0;
    th, td {
      border: 1px solid rgba(15, 23, 42, 0.05);
      padding: 8px 12px;
      text-align: left;
    }
    th {
      background: rgba(15, 23, 42, 0.02);
    }
  }
}

/* Citations Block */
.citations-block {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--border-subtle);

  .citations-header {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 11px;
    font-weight: 600;
    color: var(--text-muted);
    margin-bottom: 8px;
  }

  .citation-pills {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;

    .citation-pill {
      font-size: 11px;
      padding: 3px 10px;
      border-radius: 9999px;
      background: var(--bg-subtle);
      border: 1px solid var(--border-subtle);
      color: var(--text-secondary);
      cursor: pointer;
      text-decoration: none;
      transition: all 0.15s ease;

      &:hover {
        background: var(--theme-primary-light);
        color: var(--theme-primary);
        border-color: var(--theme-primary);
      }
    }
  }
}

.citation-preview-content {
  padding: 4px;
  .citation-popover-title {
    font-size: 12px;
    font-weight: 600;
    color: var(--text-primary);
    margin-bottom: 6px;
  }
  .citation-popover-body {
    font-size: 11px;
    color: var(--text-secondary);
    line-height: 1.5;
    max-height: 200px;
    overflow-y: auto;
  }
}

/* ==========================================================================
   Bottom Floating Input Dock
   ========================================================================== */
.chat-bottom-dock {
  flex-shrink: 0;
  padding: 8px 24px 20px;
  background: transparent;
  border: none;
  z-index: 20;

  .dock-container {
    max-width: 880px;
    margin: 0 auto;
    background: var(--bg-surface-glass);
    backdrop-filter: blur(16px);
    -webkit-backdrop-filter: blur(16px);
    border: 1px solid var(--border-subtle);
    border-radius: var(--radius-xl, 24px);
    box-shadow: 0 4px 24px -2px rgba(15, 23, 42, 0.05);
    padding: 12px 18px;
    transition: all 0.25s ease;

    @media (min-width: 1500px) {
      max-width: 1080px;
    }

    @media (min-width: 1920px) {
      max-width: 1280px;
    }

    &:focus-within {
      border-color: var(--theme-primary);
      box-shadow: 0 0 0 3px var(--theme-primary-light);
    }

    .dock-input-row {
      display: flex;
      width: 100%;
      margin-bottom: 8px;

      .dock-textarea {
        flex: 1;
        border: none;
        background: transparent;
        color: var(--text-primary);
        font-size: 14.5px;
        line-height: 1.5;
        resize: none;
        outline: none;
        font-family: inherit;
        max-height: 160px;
        min-height: 44px;

        &::placeholder {
          color: var(--text-muted);
        }
      }
    }

    .dock-bottom-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;

      .dock-toggles-bar {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 6px;
      }

      .dock-disclaimer {
        flex: 1;
        min-width: 0;
        font-size: 11px;
        color: var(--text-muted);
        text-align: center;
        padding-left: 8px;
        padding-right: 64px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        user-select: none;
      }

      .dock-actions {
        display: flex;
        align-items: center;
        gap: 6px;
        flex-shrink: 0;

        .send-btn {
          width: 34px;
          height: 34px;
          border-radius: 50%;
          background: var(--theme-primary);
          color: #ffffff;
          border: none;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 16px;
          cursor: pointer;
          transition: all 0.2s ease;

          &:hover:not(:disabled) {
            background: var(--theme-primary-hover);
            transform: scale(1.05);
          }

          &:disabled {
            background: var(--border-subtle);
            color: var(--text-muted);
            cursor: not-allowed;
          }
        }

        .stop-btn {
          width: 34px;
          height: 34px;
          border-radius: 50%;
          background: #ef4444;
          color: #ffffff;
          border: none;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 16px;
          cursor: pointer;
          animation: pulseGlow 1.5s infinite;
        }
      }
    }
  }
}

/* Toggle Pill Buttons */
.pill-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 9999px;
  background: var(--bg-subtle);
  border: 1px solid var(--border-subtle);
  color: var(--text-secondary);
  font-size: 11.5px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.18s ease;

  &:hover {
    background: var(--bg-hover);
    color: var(--text-primary);
    border-color: var(--border-hover);
  }

  &.active {
    background: var(--theme-primary-light);
    color: var(--theme-primary);
    border-color: var(--theme-primary);
    font-weight: 600;
  }

  .clear-workflow-icon {
    font-size: 11px;
    margin-left: 2px;
    border-radius: 50%;
    padding: 1px;
    &:hover {
      background-color: rgba(0, 0, 0, 0.1);
    }
  }
}

.workflow-selector-popover {
  .popover-title {
    font-size: 13px;
    font-weight: 600;
    color: var(--text-primary);
    margin-bottom: 8px;
  }
  .workflow-hint {
    font-size: 11px;
    color: var(--text-muted, #909399);
    margin-top: 8px;
    line-height: 1.4;
  }
}

/* Animations */
@keyframes pulseGlow {
  0% {
    transform: scale(0.95);
    box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.4);
  }
  70% {
    transform: scale(1);
    box-shadow: 0 0 0 6px rgba(37, 99, 235, 0);
  }
  100% {
    transform: scale(0.95);
    box-shadow: 0 0 0 0 rgba(37, 99, 235, 0);
  }
}

.clean-dialog {
  :deep(.el-dialog__body) {
    padding: 16px 20px 24px;
  }
}
</style>
