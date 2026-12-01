<template>
  <div class="chat-dialogue-container">
    <!-- Left Sidebar: Conversations list -->
    <div class="chat-sidebar">
      <div class="sidebar-header">
        <el-button type="primary" class="new-chat-btn" @click="createNewChat">
          <el-icon class="mr-4"><Plus /></el-icon>
          新建对话
        </el-button>
        <el-input
          v-model="searchQuery"
          placeholder="搜索历史会话..."
          :prefix-icon="Search"
          clearable
          class="search-input"
        />
      </div>

      <div v-loading="sidebarLoading" class="conversation-list">
        <div
          v-for="item in filteredConversations"
          :key="item.id"
          class="conversation-item"
          :class="{
            active: activeId === item.id,
            pinned: item.pinned
          }"
          @click="selectConversation(item)"
        >
          <!-- Role avatar or default -->
          <div class="item-avatar" :style="{ background: getRoleGradient(item.roleId) }">
            {{ getRoleInitial(item.roleId) }}
          </div>
          <div class="item-main">
            <div class="item-title-row">
              <span class="item-title" :title="item.title">{{ item.title || '新对话' }}</span>
              <el-icon v-if="item.pinned" class="pin-icon" color="#ff9500"><StarFilled /></el-icon>
            </div>
            <span class="item-meta">{{ item.model || '未知模型' }}</span>
          </div>

          <!-- Actions on hover -->
          <div class="item-actions" @click.stop>
            <el-dropdown trigger="click" @command="(cmd: any) => handleCommand(cmd, item)">
              <el-icon class="more-icon"><MoreFilled /></el-icon>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="pin">
                    <el-icon><Star /></el-icon>
                    {{ item.pinned ? '取消置顶' : '置顶会话' }}
                  </el-dropdown-item>
                  <el-dropdown-item command="rename">
                    <el-icon><EditPen /></el-icon>
                    重命名
                  </el-dropdown-item>
                  <el-dropdown-item command="delete" class="text-danger">
                    <el-icon color="#f56c6c"><Delete /></el-icon>
                    <span style="color: #f56c6c">删除会话</span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </div>

        <div v-if="filteredConversations.length === 0" class="empty-list">
          <el-empty description="暂无历史会话" :image-size="60" />
        </div>
      </div>
    </div>

    <!-- Right Workspace: Chat main area -->
    <div class="chat-workspace">
      <!-- 1. Landing View: Show when no conversation is active -->
      <div v-if="!activeId" class="landing-view">
        <div class="landing-hero">
          <div class="landing-logo">⚖️</div>
          <h2>开启您的 AI 智能法律对话</h2>
          <p>请选择下方的一个智能体角色开始交互，或点击左侧“新建对话”</p>
        </div>

        <div v-loading="rolesLoading" class="roles-grid-wrapper">
          <h3>活跃 AI 智能体角色</h3>
          <div class="roles-grid">
            <div
              v-for="role in roleList"
              :key="role.id"
              class="role-card"
              @click="startChatWithRole(role)"
            >
              <div class="role-card-header">
                <div class="role-avatar" :style="{ background: getGradientByString(role.name) }">
                  {{ role.name.charAt(0) }}
                </div>
                <div class="role-card-meta">
                  <h4>{{ role.name }}</h4>
                  <el-tag size="small" type="info" effect="plain">{{ role.category || '通用' }}</el-tag>
                </div>
              </div>
              <p class="role-desc">{{ role.description || '暂无描述信息，这是一个智能法律助手。' }}</p>
              <div class="role-card-footer">
                <span class="model-tag">🤖 {{ role.modelName || '默认模型' }}</span>
                <el-button type="primary" size="small" round>开始对话</el-button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 2. Active Chat View -->
      <div v-else class="chat-viewport">
        <!-- Chat Header -->
        <div class="chat-header">
          <div class="header-left">
            <div class="header-avatar" :style="{ background: getRoleGradient(activeConv?.roleId) }">
              {{ getRoleInitial(activeConv?.roleId) }}
            </div>
            <div class="header-title-info">
              <h3>{{ activeConv?.title || '正在对话...' }}</h3>
              <p class="model-meta">
                当前模型: <el-tag size="small" effect="light" type="primary">{{ activeConv?.model || '未知模型' }}</el-tag>
              </p>
            </div>
          </div>
          <div class="header-right">
            <el-button type="danger" plain size="small" @click="clearMessages">
              <el-icon><Delete /></el-icon> 清空消息
            </el-button>
          </div>
        </div>

        <!-- Messages stream container -->
        <div ref="messageContainerRef" class="chat-messages" @scroll="handleScroll">
          <div v-for="msg in messages" :key="msg.id" class="message-wrapper" :class="msg.type">
            <div class="message-avatar" :style="{ background: getMessageAvatarBackground(msg) }">
              {{ getMessageAvatarText(msg) }}
            </div>
            
            <div class="message-body">
              <!-- Deep Thinking block (Reasoning Content) -->
              <div v-if="msg.reasoningContent" class="reasoning-block">
                <div class="reasoning-header" @click="msg.showReasoning = !msg.showReasoning">
                  <el-icon class="mr-4" :class="{ rotate: msg.showReasoning }"><CaretRight /></el-icon>
                  <span>🔍 思考过程</span>
                </div>
                <div v-show="msg.showReasoning !== false" class="reasoning-content">
                  {{ msg.reasoningContent }}
                </div>
              </div>

              <!-- Content Bubble -->
              <div class="message-bubble">
                <div v-if="msg.type === 'assistant'" class="markdown-body" v-html="renderMarkdown(msg.content)"></div>
                <div v-else class="user-text">{{ msg.content }}</div>
              </div>

              <!-- RAG Source Documents Referenced -->
              <div v-if="msg.segments && msg.segments.length > 0" class="reference-block mt-8">
                <div class="ref-title">📚 引用知识库文档 ({{ msg.segments.length }})</div>
                <div class="ref-list">
                  <el-popover
                    v-for="(seg, sIdx) in msg.segments"
                    :key="sIdx"
                    placement="top"
                    :width="400"
                    trigger="hover"
                  >
                    <template #reference>
                      <span class="ref-tag">
                        <el-icon><Document /></el-icon>
                        {{ seg.documentName || '参考文档' }} (相似度: {{ (seg.score * 100).toFixed(0) }}%)
                      </span>
                    </template>
                    <div class="segment-popover-content">
                      <strong>【文档名】</strong> {{ seg.documentName }}<br/>
                      <strong>【段落切片】</strong><br/>
                      <p class="popover-text">{{ seg.content }}</p>
                    </div>
                  </el-popover>
                </div>
              </div>

              <!-- Web Search Pages Referenced -->
              <div v-if="msg.webSearchPages && msg.webSearchPages.length > 0" class="reference-block mt-8">
                <div class="ref-title">🌐 联网搜索参考网页 ({{ msg.webSearchPages.length }})</div>
                <div class="ref-list">
                  <a
                    v-for="(page, pIdx) in msg.webSearchPages"
                    :key="pIdx"
                    :href="page.url"
                    target="_blank"
                    class="ref-tag search-tag"
                  >
                    <el-icon><Connection /></el-icon>
                    {{ page.title || '网页链接' }}
                  </a>
                </div>
              </div>
            </div>
          </div>

          <!-- Loading state if generating and no text yet -->
          <div v-if="generating && messages.length > 0 && messages[messages.length - 1].type === 'user'" class="message-wrapper assistant">
            <div class="message-avatar assistant-loading-avatar">🤖</div>
            <div class="message-body">
              <div class="bubble-loading">
                <span class="dot"></span>
                <span class="dot"></span>
                <span class="dot"></span>
              </div>
            </div>
          </div>
        </div>

        <!-- Floating scroll bottom guide -->
        <el-button
          v-if="showScrollBottomBtn"
          type="primary"
          circle
          class="scroll-bottom-btn"
          @click="scrollToBottom(true)"
        >
          <el-icon><ArrowDown /></el-icon>
        </el-button>

        <!-- Input Area Pinned at Bottom -->
        <div class="chat-input-area">
          <div class="input-card">
            <el-input
              v-model="inputMessage"
              type="textarea"
              :autosize="{ minRows: 2, maxRows: 6 }"
              placeholder="输入消息，回车发送，Shift + Enter 换行..."
              resize="none"
              class="input-box"
              @keydown.enter="handleEnterKey"
            />
            
            <div class="input-actions-row">
              <div class="actions-left">
                <button
                  type="button"
                  class="search-toggle-btn"
                  :class="{ active: useSearch }"
                  @click="useSearch = !useSearch"
                >
                  <el-icon class="search-icon"><Search /></el-icon>
                  <span>联网搜索</span>
                </button>
                <button
                  type="button"
                  class="agent-toggle-btn"
                  :class="{ active: usePlan }"
                  @click="usePlan = !usePlan; if (usePlan) useMultiAgent = false"
                >
                  <el-icon class="agent-icon"><Cpu /></el-icon>
                  <span>自主规划 (Planning)</span>
                </button>
                <button
                  type="button"
                  class="agent-toggle-btn"
                  :class="{ active: useMultiAgent }"
                  @click="useMultiAgent = !useMultiAgent; if (useMultiAgent) usePlan = false"
                >
                  <el-icon class="agent-icon"><Connection /></el-icon>
                  <span>多智能体协同</span>
                </button>

                <!-- Workflow Selector Popover -->
                <el-popover
                  placement="top-start"
                  :width="300"
                  trigger="click"
                >
                  <template #reference>
                    <button
                      type="button"
                      class="agent-toggle-btn"
                      :class="{ active: selectedGraphId !== undefined }"
                    >
                      <el-icon class="agent-icon"><Connection /></el-icon>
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
              <div class="actions-right">
                <el-button
                  v-if="generating"
                  type="danger"
                  circle
                  class="action-btn"
                  @click="stopGeneration"
                >
                  <el-icon><Close /></el-icon>
                </el-button>
                <el-button
                  v-else
                  type="primary"
                  circle
                  class="action-btn"
                  :disabled="!inputMessage.trim()"
                  @click="sendChatMessage"
                >
                  <el-icon><Promotion /></el-icon>
                </el-button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue'
import { marked } from 'marked'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Plus, Search, Star, StarFilled, EditPen, Delete, MoreFilled,
  CaretRight, Document, Connection, ArrowDown, Close, Promotion, Cpu
} from '@element-plus/icons-vue'
import {
  getConversationList, createConversation, updateConversationTitle,
  updateConversationPinned, deleteConversation
} from '@/api/conversation'
import { getMessagePage } from '@/api/message'
import { getChatRolePage } from '@/api/role'
import { getGraphTemplateList } from '@/api/graph'

// State variables
const searchQuery = ref('')
const activeId = ref<number | null>(null)
const conversations = ref<any[]>([])
const messages = ref<any[]>([])
const roleList = ref<any[]>([])
const inputMessage = ref('')
const useContext = ref(true)
const useSearch = ref(false)
const usePlan = ref(false)
const useMultiAgent = ref(false)
const generating = ref(false)

// Workflow selector state
const graphList = ref<any[]>([])
const selectedGraphId = ref<number | undefined>(undefined)
const selectedGraphName = computed(() => {
  if (selectedGraphId.value === undefined) return ''
  const g = graphList.value.find(item => item.id === selectedGraphId.value)
  return g ? g.name : ''
})

const clearSelectedGraph = () => {
  selectedGraphId.value = undefined
}

const loadWorkflows = async () => {
  try {
    const res: any = await getGraphTemplateList()
    graphList.value = res.data || []
  } catch (e) {
    console.error('加载工作流列表失败', e)
  }
}

const sidebarLoading = ref(false)
const rolesLoading = ref(false)
const showScrollBottomBtn = ref(false)

// SSE Stream Abort Controller
let abortController: AbortController | null = null

const messageContainerRef = ref<HTMLElement | null>(null)

// Computed list of filtered conversations
const filteredConversations = computed(() => {
  let list = conversations.value
  if (searchQuery.value) {
    list = list.filter(c => c.title && c.title.toLowerCase().includes(searchQuery.value.toLowerCase()))
  }
  return list
})

// Current active conversation object
const activeConv = computed(() => {
  return conversations.value.find(c => c.id === activeId.value)
})

// Query all conversations list
const loadConversations = async () => {
  sidebarLoading.value = true
  try {
    const res = await getConversationList() as any
    conversations.value = res.data || []
  } catch (err) {
    console.error('获取会话列表失败', err)
  } finally {
    sidebarLoading.value = false
  }
}

// Query all active roles
const loadRoles = async () => {
  rolesLoading.value = true
  try {
    const res = await getChatRolePage({ pageNo: 1, pageSize: 100 }) as any
    roleList.value = (res.data.list || []).filter((r: any) => r.status === 'ENABLE' || r.status === 0 || r.status === '正常')
  } catch (err) {
    console.error('获取角色列表失败', err)
  } finally {
    rolesLoading.value = false
  }
}

// Select a conversation from sidebar
const selectConversation = async (item: any) => {
  if (generating.value) {
    ElMessage.warning('请先停止当前回复或等待生成结束')
    return
  }
  activeId.value = item.id
  messages.value = []
  
  // Load conversation messages history
  try {
    const res = await getMessagePage({
      conversationId: item.id,
      pageNo: 1,
      pageSize: 100
    }) as any
    const list = res.data.list || []
    
    // Sort ascending by ID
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
    console.error('加载历史消息失败', err)
  }
}

// Create a new conversation and bind default first role if any
const createNewChat = async () => {
  if (roleList.value.length === 0) {
    ElMessage.warning('暂无可用的 AI 角色，请先去“角色管理”创建角色')
    return
  }
  // Start with the first active role by default
  const defaultRole = roleList.value[0]
  await startChatWithRole(defaultRole)
}

// Start chat directly from a role card
const startChatWithRole = async (role: any) => {
  if (generating.value) {
    ElMessage.warning('请等待当前对话生成结束')
    return
  }
  try {
    const res = await createConversation({
      roleId: role.id,
      modelId: role.modelId,
      modelName: role.modelName,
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
    console.error('创建对话失败', err)
  }
}

// Dropdown context menu action handler
const handleCommand = async (command: string, item: any) => {
  if (command === 'pin') {
    try {
      await updateConversationPinned({
        id: item.id,
        pinned: !item.pinned
      })
      ElMessage.success(item.pinned ? '取消置顶成功' : '置顶成功')
      loadConversations()
    } catch (err) {
      console.error(err)
    }
  } else if (command === 'rename') {
    ElMessageBox.prompt('请输入新的会话名称', '重命名会话', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValue: item.title,
      inputPattern: /\S+/,
      inputErrorMessage: '名称不能为空'
    }).then(async ({ value }) => {
      try {
        await updateConversationTitle({
          id: item.id,
          title: value
        })
        ElMessage.success('重命名成功')
        loadConversations()
      } catch (err) {
        console.error(err)
      }
    }).catch(() => {})
  } else if (command === 'delete') {
    ElMessageBox.confirm('确定删除该历史会话吗？此操作将一并删除该会话下的所有聊天消息。', '警告', {
      confirmButtonText: '确定',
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

// Custom Markdown rendering safe wrapper
const renderMarkdown = (text: string) => {
  if (!text) return ''
  try {
    return marked.parse(text)
  } catch (e) {
    return text
  }
}

// Event handler for Textarea enter keypress
const handleEnterKey = (e: KeyboardEvent) => {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    sendChatMessage()
  }
}

// Scroll to bottom helper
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

// Track viewport scrolls
const handleScroll = () => {
  if (!messageContainerRef.value) return
  const { scrollTop, scrollHeight, clientHeight } = messageContainerRef.value
  // Show scroll guide button if user scrolled up more than 300px
  showScrollBottomBtn.value = scrollHeight - scrollTop - clientHeight > 300
}

// Clear conversation messages
const clearMessages = () => {
  ElMessageBox.confirm('确定清空当前会话的所有消息吗？此操作不可逆。', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    if (activeConv.value) {
      const roleId = activeConv.value.roleId
      const modelId = activeConv.value.modelId
      const modelName = activeConv.value.model
      try {
        await deleteConversation(activeConv.value.id)
        const res = await createConversation({
          roleId,
          modelId,
          model: modelName,
          title: activeConv.value.title
        }) as any
        
        if (res.code === 0 && res.data) {
          ElMessage.success('消息已清空')
          await loadConversations()
          activeId.value = res.data
          const newConv = conversations.value.find(c => c.id === res.data)
          if (newConv) {
            selectConversation(newConv)
          }
        }
      } catch (err) {
        console.error(err)
      }
    }
  }).catch(() => {})
}

// Send chat message and read SSE Stream
const sendChatMessage = async () => {
  if (!inputMessage.value.trim() || generating.value || !activeId.value) return
  
  const text = inputMessage.value.trim()
  inputMessage.value = ''
  generating.value = true
  
  // Push user message instantly
  messages.value.push({
    id: Date.now(),
    type: 'user',
    content: text
  })
  scrollToBottom(true)
  
  // Push an empty assistant message placeholder to receive tokens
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
  
  try {
    const streamUrl = useMultiAgent.value ? '/api/chat/message/send-stream-multi-agent' : '/api/chat/message/send-stream'
    const response = await fetch(streamUrl, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': 'Bearer ' + (localStorage.getItem('admin_token') || '')
      },
      body: JSON.stringify({
        conversationId: activeId.value,
        content: text,
        useContext: useContext.value,
        useSearch: useSearch.value,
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
    
    if (!reader) {
      throw new Error('ReadableStream not supported')
    }
    
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      
      buffer += decoder.decode(value, { stream: true })
      const lines = buffer.split('\n')
      
      // Keep the last incomplete line in buffer
      buffer = lines.pop() || ''
      
      for (const line of lines) {
        const cleanLine = line.trim()
        if (!cleanLine) continue
        
        // SSE standard line matches: data: { ... }
        if (cleanLine.startsWith('data:')) {
          const jsonStr = cleanLine.substring(5).trim()
          if (!jsonStr) continue
          
          try {
            const parsed = JSON.parse(jsonStr)
            if (parsed.code === 0 && parsed.data) {
              const resp = parsed.data
              if (resp.receive) {
                const aiMsg = messages.value[aiMessageIdx]
                // Append text chunks
                if (resp.receive.content) {
                  aiMsg.content += resp.receive.content
                }
                // Append reasoning thoughts chunk
                if (resp.receive.reasoningContent) {
                  aiMsg.reasoningContent += resp.receive.reasoningContent
                }
                // Bind citations if emitted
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
            console.warn('解析 SSE 数据包失败', e, jsonStr)
          }
        }
      }
    }
  } catch (err: any) {
    if (err.name === 'AbortError') {
      ElMessage.info('已停止生成')
    } else {
      console.error(err)
      ElMessage.error('对话生成出错，请重试')
    }
  } finally {
    generating.value = false
    abortController = null
  }
}

// Stop current SSE message generation
const stopGeneration = () => {
  if (abortController) {
    abortController.abort()
  }
}

// Helper methods to get UI variables
const roleGradients = [
  'linear-gradient(135deg, #007aff, #00c7ff)',
  'linear-gradient(135deg, #af52de, #ff2d55)',
  'linear-gradient(135deg, #ff9500, #ffcc00)',
  'linear-gradient(135deg, #34c759, #007aff)'
]

const getRoleGradient = (roleId: number | undefined) => {
  if (!roleId) return roleGradients[0]
  return roleGradients[roleId % roleGradients.length]
}

const getRoleInitial = (roleId: number | undefined) => {
  if (!roleId) return '🤖'
  const role = roleList.value.find(r => r.id === roleId)
  return role ? role.name.charAt(0) : '🤖'
}

const getGradientByString = (str: string) => {
  let hash = 0
  for (let i = 0; i < str.length; i++) {
    hash = str.charCodeAt(i) + ((hash << 5) - hash)
  }
  const idx = Math.abs(hash) % roleGradients.length
  return roleGradients[idx]
}

const getMessageAvatarBackground = (msg: any) => {
  if (msg.type === 'user') {
    return 'linear-gradient(135deg, #5856d6, #af52de)'
  }
  return getRoleGradient(activeConv.value?.roleId)
}

const getMessageAvatarText = (msg: any) => {
  if (msg.type === 'user') {
    return '👤'
  }
  return getRoleInitial(activeConv.value?.roleId)
}

onMounted(() => {
  loadRoles().then(() => {
    loadConversations()
  })
  loadWorkflows()
})
</script>

<style lang="scss" scoped>
// Top-tier modern design system constants
$primary-color: #6366f1;       // Premium Indigo
$primary-gradient: linear-gradient(135deg, #6366f1 0%, #4f46e5 100%);
$accent-color: #f43f5e;        // Rose Accent
$bg-main: #f8fafc;            // Slate 50 (Very soft warm gray/white)
$bg-card: #ffffff;
$text-title: #0f172a;         // Slate 900
$text-body: #334155;          // Slate 700
$text-muted: #64748b;         // Slate 500
$border-color: #e2e8f0;       // Slate 200
$glow-shadow: 0 8px 30px rgba(99, 102, 241, 0.06);
$card-shadow: 0 1px 3px rgba(0, 0, 0, 0.02), 0 8px 24px rgba(15, 23, 42, 0.04);
$input-shadow: 0 10px 40px -10px rgba(15, 23, 42, 0.08), 0 2px 8px rgba(15, 23, 42, 0.02);

.chat-dialogue-container {
  display: flex;
  width: 100%;
  height: calc(100vh - 84px);
  background-color: $bg-main;
  color: $text-body;
  font-family: ui-sans-serif, -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
  overflow: hidden;
}

// Left Sidebar: Premium Sleek List
.chat-sidebar {
  width: 290px;
  background-color: #ffffff;
  border-right: 1px solid $border-color;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  z-index: 5;

  .sidebar-header {
    padding: 24px 20px 16px;
    display: flex;
    flex-direction: column;
    gap: 14px;

    .new-chat-btn {
      width: 100%;
      height: 44px;
      font-weight: 600;
      border-radius: 12px;
      background-color: $text-title;
      border: none;
      color: #ffffff;
      box-shadow: 0 4px 12px rgba(15, 23, 42, 0.12);
      transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
      
      &:hover {
        background-color: #1e293b;
        transform: translateY(-1px);
        box-shadow: 0 6px 16px rgba(15, 23, 42, 0.18);
      }
    }

    .search-input {
      :deep(.el-input__wrapper) {
        border-radius: 10px;
        background-color: $bg-main;
        box-shadow: none !important;
        border: 1px solid transparent;
        padding: 0 12px;
        height: 38px;
        transition: all 0.2s ease;
        
        &:hover, &.is-focus {
          border-color: $border-color;
          background-color: #ffffff;
        }
      }
    }
  }

  .conversation-list {
    flex-grow: 1;
    overflow-y: auto;
    padding: 4px 12px 20px;

    &::-webkit-scrollbar {
      width: 4px;
    }
    &::-webkit-scrollbar-thumb {
      background-color: rgba(15, 23, 42, 0.08);
      border-radius: 2px;
    }

    .conversation-item {
      display: flex;
      align-items: center;
      gap: 12px;
      padding: 12px 14px;
      border-radius: 12px;
      cursor: pointer;
      transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
      position: relative;
      margin-bottom: 6px;
      background-color: transparent;
      border: 1px solid transparent;

      &:hover {
        background-color: $bg-main;
        .item-actions {
          opacity: 1;
        }
      }

      &.active {
        background-color: $bg-main;
        border-color: rgba(99, 102, 241, 0.15);
        box-shadow: $glow-shadow;
        
        .item-title {
          font-weight: 600;
          color: $primary-color;
        }
        .item-avatar {
          transform: scale(1.03);
        }
      }

      &.pinned {
        background-color: rgba(245, 158, 11, 0.02);
        border-color: rgba(245, 158, 11, 0.08);
        &.active {
          background-color: $bg-main;
          border-color: rgba(99, 102, 241, 0.15);
        }
      }

      .item-avatar {
        width: 38px;
        height: 38px;
        border-radius: 10px;
        display: flex;
        align-items: center;
        justify-content: center;
        color: #ffffff;
        font-weight: 700;
        font-size: 15px;
        flex-shrink: 0;
        transition: transform 0.2s ease;
      }

      .item-main {
        flex-grow: 1;
        min-width: 0;
        display: flex;
        flex-direction: column;

        .item-title-row {
          display: flex;
          align-items: center;
          gap: 6px;
        }

        .item-title {
          font-size: 13.5px;
          color: $text-title;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }

        .pin-icon {
          font-size: 11px;
          flex-shrink: 0;
        }

        .item-meta {
          font-size: 11px;
          color: $text-muted;
          margin-top: 4px;
        }
      }

      .item-actions {
        opacity: 0;
        transition: opacity 0.2s ease;
        padding-left: 4px;

        .more-icon {
          color: $text-muted;
          padding: 4px;
          border-radius: 6px;
          &:hover {
            background-color: rgba(15, 23, 42, 0.06);
            color: $text-title;
          }
        }
      }
    }
  }
}

// Right Workspace
.chat-workspace {
  flex-grow: 1;
  display: flex;
  flex-direction: column;
  position: relative;
  background-color: $bg-main;
}

// Landing View (Vercel Grid Style)
.landing-view {
  flex-grow: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  padding: 100px 24px 60px;

  .landing-hero {
    text-align: center;
    max-width: 650px;
    margin-bottom: 70px;
    position: relative;

    .landing-logo {
      font-size: 60px;
      margin-bottom: 24px;
      display: inline-block;
      filter: drop-shadow(0 10px 20px rgba(99, 102, 241, 0.15));
      animation: logoFloat 4s ease-in-out infinite;
    }

    h2 {
      font-size: 34px;
      font-weight: 800;
      color: $text-title;
      margin: 0 0 16px 0;
      letter-spacing: -0.8px;
      background: linear-gradient(135deg, $text-title 0%, #3b82f6 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
    }

    p {
      font-size: 16.5px;
      color: $text-muted;
      margin: 0;
      line-height: 1.6;
    }
  }

  .roles-grid-wrapper {
    width: 100%;
    max-width: 980px;

    h3 {
      font-size: 13.5px;
      font-weight: 700;
      color: $text-muted;
      margin-bottom: 24px;
      text-transform: uppercase;
      letter-spacing: 1.5px;
    }
  }

  .roles-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
    gap: 24px;
  }

  .role-card {
    background-color: #ffffff;
    border: 1px solid rgba(226, 232, 240, 0.8);
    border-radius: 20px;
    padding: 26px;
    box-shadow: $card-shadow;
    transition: all 0.3s cubic-bezier(0.16, 1, 0.3, 1);
    cursor: pointer;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    height: 210px;

    &:hover {
      border-color: rgba(99, 102, 241, 0.3);
      transform: translateY(-3px);
      box-shadow: 0 20px 40px -15px rgba(15, 23, 42, 0.08), $glow-shadow;
    }

    .role-card-header {
      display: flex;
      align-items: center;
      gap: 14px;

      .role-avatar {
        width: 48px;
        height: 48px;
        border-radius: 12px;
        display: flex;
        align-items: center;
        justify-content: center;
        color: #ffffff;
        font-weight: 700;
        font-size: 20px;
        flex-shrink: 0;
      }

      .role-card-meta {
        h4 {
          margin: 0 0 6px 0;
          font-size: 16px;
          font-weight: 700;
          color: $text-title;
        }
        
        :deep(.el-tag) {
          border-radius: 6px;
          font-weight: 600;
          background-color: $bg-main;
          border-color: transparent;
        }
      }
    }

    .role-desc {
      font-size: 13px;
      color: $text-muted;
      line-height: 1.6;
      margin: 16px 0;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .role-card-footer {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-top: auto;

      .model-tag {
        font-size: 12px;
        color: $text-muted;
        font-weight: 600;
        display: flex;
        align-items: center;
        gap: 4px;
      }
      
      :deep(.el-button) {
        border-radius: 10px;
        padding: 6px 16px;
        font-weight: 600;
        background: $primary-gradient;
        border: none;
        box-shadow: 0 4px 10px rgba(99, 102, 241, 0.2);
        
        &:hover {
          background: linear-gradient(135deg, #4f46e5 0%, #4338ca 100%);
        }
      }
    }
  }
}

// Chat Viewport
.chat-viewport {
  flex-grow: 1;
  display: flex;
  flex-direction: column;
  height: 100%;
}

// Chat Header (Glassmorphism)
.chat-header {
  height: 70px;
  background-color: rgba(255, 255, 255, 0.8);
  backdrop-filter: blur(16px);
  border-bottom: 1px solid $border-color;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
  flex-shrink: 0;
  z-index: 10;

  .header-left {
    display: flex;
    align-items: center;
    gap: 14px;

    .header-avatar {
      width: 42px;
      height: 42px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      color: #ffffff;
      font-weight: 700;
      font-size: 18px;
    }

    .header-title-info {
      h3 {
        margin: 0 0 3px 0;
        font-size: 16px;
        font-weight: 700;
        color: $text-title;
      }
      .model-meta {
        margin: 0;
        font-size: 12px;
        color: $text-muted;
        display: flex;
        align-items: center;
        gap: 6px;
        
        :deep(.el-tag) {
          border-radius: 6px;
          font-weight: 600;
        }
      }
    }
  }
  
  .header-right {
    :deep(.el-button) {
      border-radius: 8px;
      font-weight: 600;
    }
  }
}

// Messages container (Claude 3.5 Style: Clean, Spacious, No-bubble)
.chat-messages {
  flex-grow: 1;
  overflow-y: auto;
  padding: 40px 24px 180px; // Extra padding at bottom for input card
  display: flex;
  flex-direction: column;
  gap: 36px;
  scroll-behavior: smooth;

  &::-webkit-scrollbar {
    width: 6px;
  }
  &::-webkit-scrollbar-thumb {
    background-color: rgba(15, 23, 42, 0.08);
    border-radius: 3px;
  }

  .message-wrapper {
    display: flex;
    gap: 20px;
    max-width: 800px;
    width: 100%;
    align-self: center;

    &.user {
      // User message block is clean, right-aligned, with a very subtle card background
      flex-direction: row-reverse;
      
      .message-body {
        align-items: flex-end;
      }
      .message-bubble {
        background-color: #ffffff;
        color: $text-title;
        border-radius: 16px;
        box-shadow: $card-shadow;
        border: 1px solid rgba(226, 232, 240, 0.6);
        padding: 14px 20px;
      }
    }

    &.assistant {
      // Assistant message has ZERO borders and bubbles, letting content feel natural and premium
      .message-bubble {
        background-color: transparent;
        color: $text-body;
        box-shadow: none;
        padding: 4px 0;
      }
    }

    .message-avatar {
      width: 40px;
      height: 40px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 16px;
      color: #ffffff;
      font-weight: 700;
      flex-shrink: 0;
      box-shadow: 0 4px 10px rgba(15, 23, 42, 0.05);
    }

    .assistant-loading-avatar {
      background-color: #ffffff;
      color: $text-muted;
      border: 1px solid $border-color;
      box-shadow: none;
    }

    .message-body {
      display: flex;
      flex-direction: column;
      max-width: calc(100% - 100px);
      width: 100%;
    }

    .message-bubble {
      font-size: 15.5px;
      line-height: 1.68;
      word-break: break-word;
      
      .user-text {
        white-space: pre-wrap;
      }
    }
  }
}

// Thinking Box (Collapsible Technical Details Terminal)
.reasoning-block {
  margin-bottom: 16px;
  background-color: #ffffff;
  border-radius: 14px;
  border: 1px solid rgba(99, 102, 241, 0.15);
  box-shadow: $card-shadow;
  padding: 14px 18px;
  font-size: 13.5px;
  width: 100%;

  .reasoning-header {
    display: flex;
    align-items: center;
    color: $primary-color;
    font-weight: 700;
    cursor: pointer;
    user-select: none;
    gap: 8px;

    .el-icon {
      transition: transform 0.2s ease;
      &.rotate {
        transform: rotate(90deg);
      }
    }
  }

  .reasoning-content {
    margin-top: 12px;
    color: #475569; // slate 600
    white-space: pre-wrap;
    line-height: 1.6;
    border-top: 1px solid #f1f5f9;
    padding-top: 10px;
  }
}

// RAG citations grid block
.reference-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
  border-top: 1px dashed $border-color;
  padding-top: 14px;

  .ref-title {
    font-size: 12px;
    color: $text-muted;
    font-weight: 700;
    margin-bottom: 4px;
  }

  .ref-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .ref-tag {
    font-size: 12px;
    background-color: #ffffff;
    color: $primary-color;
    border: 1px solid $border-color;
    padding: 6px 12px;
    border-radius: 10px;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 6px;
    transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
    box-shadow: $card-shadow;

    &:hover {
      background-color: $bg-main;
      border-color: $primary-color;
      transform: translateY(-1px);
    }

    &.search-tag {
      color: #10b981;
      border-color: rgba(16, 185, 129, 0.2);
      text-decoration: none;
      &:hover {
        background-color: rgba(16, 185, 129, 0.05);
        border-color: #10b981;
      }
    }
  }
}

.segment-popover-content {
  font-size: 13px;
  line-height: 1.6;
  color: $text-body;

  .popover-text {
    max-height: 240px;
    overflow-y: auto;
    background-color: $bg-main;
    padding: 12px;
    border-radius: 10px;
    margin: 8px 0 0 0;
    white-space: pre-wrap;
    border: 1px solid $border-color;
  }
}

// Input Area (Floating Console Card)
.chat-input-area {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 0 28px 32px;
  background: linear-gradient(180deg, rgba(248, 250, 252, 0) 0%, rgba(248, 250, 252, 0.9) 45%, #f8fafc 100%);
  display: flex;
  justify-content: center;
  z-index: 100;

  .input-card {
    max-width: 800px;
    width: 100%;
    background: rgba(255, 255, 255, 0.9);
    backdrop-filter: blur(24px);
    border: 1px solid rgba(226, 232, 240, 0.8);
    border-radius: 20px;
    box-shadow: 0 12px 40px rgba(15, 23, 42, 0.08), 0 2px 8px rgba(15, 23, 42, 0.02);
    padding: 16px 20px 14px;
    display: flex;
    flex-direction: column;
    transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
    
    &:focus-within {
      border-color: rgba(99, 102, 241, 0.4);
      box-shadow: 0 20px 48px -8px rgba(99, 102, 241, 0.16), 0 0 0 1px rgba(99, 102, 241, 0.2);
      transform: translateY(-2px);
    }

    .input-box {
      border: none !important;
      box-shadow: none !important;
      
      :deep(.el-textarea__inner) {
        border: none !important;
        box-shadow: none !important;
        background-color: transparent !important;
        font-size: 15px;
        padding: 0;
        color: $text-title;
        line-height: 1.6;
        resize: none;
        
        &:hover, &:focus, &:active {
          border: none !important;
          box-shadow: none !important;
          background-color: transparent !important;
        }
        
        &::placeholder {
          color: $text-muted;
        }
      }
    }

    .input-actions-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-top: 14px;
      border-top: 1px solid rgba(15, 23, 42, 0.04);
      padding-top: 12px;

      .actions-left {
        display: flex;
        gap: 16px;

        .search-toggle-btn, .agent-toggle-btn {
          display: inline-flex;
          align-items: center;
          gap: 6px;
          height: 32px;
          padding: 0 14px;
          border-radius: 99px; // pill shape
          font-size: 13px;
          font-weight: 600;
          cursor: pointer;
          border: 1px solid $border-color;
          background-color: #ffffff;
          color: $text-muted;
          transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1);
          box-shadow: 0 1px 2px rgba(0, 0, 0, 0.02);

          .search-icon, .agent-icon {
            font-size: 13px;
            transition: transform 0.2s ease;
          }

          &:hover {
            color: $primary-color;
            border-color: rgba(99, 102, 241, 0.3);
            background-color: rgba(99, 102, 241, 0.02);
            
            .search-icon, .agent-icon {
              transform: rotate(15deg) scale(1.1);
            }
          }

          &.active {
            background: linear-gradient(135deg, rgba(99, 102, 241, 0.1) 0%, rgba(79, 70, 229, 0.1) 100%);
            border-color: rgba(99, 102, 241, 0.4);
            color: $primary-color;
            box-shadow: 0 2px 8px rgba(99, 102, 241, 0.1);
            
            .search-icon, .agent-icon {
              color: $primary-color;
              font-weight: 700;
            }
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
      }

      .actions-right {
        .action-btn {
          width: 36px;
          height: 36px;
          display: flex;
          align-items: center;
          justify-content: center;
          transition: all 0.2s ease;
          border: none;
          background-color: $text-title;
          color: #ffffff;
          box-shadow: 0 4px 10px rgba(15, 23, 42, 0.1);
          
          &:hover:not(:disabled) {
            transform: scale(1.05);
            background-color: #000000;
          }
          
          &:disabled {
            background-color: $bg-main;
            color: $text-muted;
            box-shadow: none;
          }
          
          &.el-button--danger {
            background-color: $accent-color;
            box-shadow: 0 4px 10px rgba(244, 63, 94, 0.2);
            &:hover {
              background-color: #e11d48;
            }
          }
        }
      }
    }
  }
}

// Loading bubble
.bubble-loading {
  display: flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 4px;

  .dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background-color: $text-muted;
    animation: bubbleDelay 1.4s infinite ease-in-out both;

    &:nth-child(1) { animation-delay: -0.32s; }
    &:nth-child(2) { animation-delay: -0.16s; }
  }
}

// Floating button to scroll bottom
.scroll-bottom-btn {
  position: absolute;
  bottom: 145px;
  right: 40px;
  width: 44px;
  height: 44px;
  box-shadow: 0 4px 16px rgba(15, 23, 42, 0.08);
  z-index: 100;
  border: 1px solid $border-color;
  background-color: #ffffff;
  color: $text-title;
  
  &:hover {
    background-color: $bg-main;
    color: $primary-color;
    transform: translateY(-2px);
    box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12);
  }
}

.text-danger {
  color: $accent-color !important;
}

// Keyframes
@keyframes logoFloat {
  0%, 100% { transform: translateY(0); }
  50% { transform: translateY(-8px); }
}

@keyframes bubbleDelay {
  0%, 80%, 100% { transform: scale(0); }
  40% { transform: scale(1); }
}

// Markdown Styles for dialogue bubble (Spacious Claude Typography)
.markdown-body {
  font-size: 15.5px;
  line-height: 1.7;
  color: inherit;
  
  :deep(p) {
    margin: 0 0 12px 0;
    &:last-child { margin-bottom: 0; }
  }
  :deep(strong) {
    font-weight: 700;
    color: $text-title;
  }
  :deep(pre) {
    background-color: #0f172a; // Slate 900 for modern code blocks
    color: #e2e8f0;
    border-radius: 12px;
    padding: 16px;
    margin: 12px 0;
    overflow-x: auto;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace;
    font-size: 13.5px;
    border: none;
    box-shadow: 0 10px 30px -10px rgba(0, 0, 0, 0.15);
  }
  :deep(code) {
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace;
    font-size: 14px;
    background-color: rgba(99, 102, 241, 0.06);
    padding: 3px 6px;
    border-radius: 6px;
    color: #4f46e5; // Royal Purple
    font-weight: 500;
  }
  :deep(ul), :deep(ol) {
    margin: 0 0 12px 0;
    padding-left: 24px;
  }
  :deep(li) {
    margin-bottom: 8px;
  }
  :deep(table) {
    border-collapse: collapse;
    width: 100%;
    margin: 16px 0;
    font-size: 14px;
  }
  :deep(th), :deep(td) {
    border: 1px solid $border-color;
    padding: 10px 14px;
    text-align: left;
  }
  :deep(th) {
    background-color: $bg-main;
    color: $text-title;
    font-weight: 700;
  }
}

.workflow-selector-popover {
  .popover-title {
    font-size: 13px;
    font-weight: 600;
    color: $text-title;
    margin-bottom: 8px;
  }
  .workflow-hint {
    font-size: 11px;
    color: $text-muted;
    margin-top: 8px;
    line-height: 1.4;
  }
}
</style>
