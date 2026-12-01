<template>
  <div class="conversation-detail-container app-container">
    <!-- Back Header -->
    <div class="page-header mb-20">
      <div class="header-left">
        <el-button :icon="Back" circle @click="goBack" class="back-btn" />
        <h2 class="page-title">{{ conversation?.title || '会话详情' }}</h2>
      </div>
      <div class="header-right">
        <el-tag v-if="conversation?.pinned" type="warning" effect="dark">已置顶</el-tag>
      </div>
    </div>

    <el-row :gutter="20">
      <!-- Left sidebar: Meta info -->
      <el-col :xs="24" :md="6">
        <el-card class="meta-card mb-20" shadow="never">
          <template #header>
            <div class="card-header">
              <span>会话基础信息</span>
            </div>
          </template>
          <div class="meta-list" v-loading="loading">
            <div class="meta-item">
              <span class="label">会话 ID</span>
              <span class="value"><el-tag size="small" type="info">{{ conversation?.id || '-' }}</el-tag></span>
            </div>
            <div class="meta-item">
              <span class="label">用户 ID</span>
              <span class="value"><el-tag size="small" type="info">{{ conversation?.userId || '-' }}</el-tag></span>
            </div>
            <div class="meta-item">
              <span class="label">绑定角色</span>
              <span class="value text-primary">{{ conversation?.roleName || '未指定' }}</span>
            </div>
            <div class="meta-item">
              <span class="label">模型标志</span>
              <span class="value">
                <el-tag size="small" type="success" effect="plain">{{ conversation?.model || '未指定' }}</el-tag>
              </span>
            </div>
            <div class="meta-item">
              <span class="label">创建时间</span>
              <span class="value font-small">{{ formatTime(conversation?.createTime) }}</span>
            </div>
            <el-divider class="my-12" />
            <div class="meta-config-title">大模型参数配置</div>
            <div class="meta-item">
              <span class="label">温度 (Temperature)</span>
              <span class="value">{{ conversation?.temperature ?? '-' }}</span>
            </div>
            <div class="meta-item">
              <span class="label">最大 Token 数</span>
              <span class="value">{{ conversation?.maxTokens ?? '-' }}</span>
            </div>
            <div class="meta-item">
              <span class="label">最大上下文数</span>
              <span class="value">{{ conversation?.maxContexts ?? '-' }}</span>
            </div>
          </div>
        </el-card>
      </el-col>

      <!-- Right content: Chat records -->
      <el-col :xs="24" :md="18">
        <el-card class="chat-card" shadow="never" body-style="padding: 0;">
          <template #header>
            <div class="card-header flex-between">
              <span>聊天记录流</span>
              <el-tag type="info" size="small">共 {{ messages.length }} 条消息</el-tag>
            </div>
          </template>

          <div v-loading="messagesLoading" class="chat-viewport">
            <div ref="messageContainerRef" class="chat-messages">
              <div
                v-for="msg in messages"
                :key="msg.id"
                class="message-wrapper"
                :class="msg.type"
              >
                <div class="message-avatar" :class="msg.type">
                  {{ msg.type === 'user' ? '👤' : '🤖' }}
                </div>
                <div class="message-body">
                  <!-- Deep Thinking block (Reasoning Content) -->
                  <div v-if="msg.reasoningContent" class="reasoning-block">
                    <div class="reasoning-header" @click="msg.showReasoning = !msg.showReasoning">
                      <el-icon class="mr-4" :style="msg.showReasoning ? 'transform: rotate(90deg)' : ''">
                        <CaretRight />
                      </el-icon>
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
                            {{ seg.documentName || '参考文档' }}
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

              <div v-if="messages.length === 0" class="empty-chat mt-50">
                <el-empty description="该会话尚无任何聊天消息" :image-size="80" />
              </div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Back, CaretRight, Document, Connection } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { getAdminConversationDetail } from '@/api/conversation'
import { getAdminMessagePage } from '@/api/message'
import { marked } from 'marked'
import dayjs from 'dayjs'

const route = useRoute()
const router = useRouter()

const conversationId = ref<number | null>(null)
const loading = ref(false)
const messagesLoading = ref(false)
const conversation = ref<any>(null)
const messages = ref<any[]>([])
const messageContainerRef = ref<HTMLElement | null>(null)

// Format timestamps
const formatTime = (timeStr: string) => {
  if (!timeStr) return '-'
  return dayjs(timeStr).format('YYYY-MM-DD HH:mm:ss')
}

// Render markdown securely
const renderMarkdown = (text: string) => {
  if (!text) return ''
  try {
    return marked.parse(text)
  } catch (e) {
    return text
  }
}

const goBack = () => {
  router.push('/chat/conversation')
}

// Fetch details
const getDetails = async (id: number) => {
  loading.value = true
  try {
    const res = await getAdminConversationDetail(id) as any
    if (res.code === 0) {
      conversation.value = res.data
    }
  } catch (err) {
    console.error(err)
    ElMessage.error('加载会话信息失败')
  } finally {
    loading.value = false
  }
}

// Fetch messages
const getMessages = async (id: number) => {
  messagesLoading.value = true
  try {
    const res = await getAdminMessagePage({
      conversationId: id,
      pageNo: 1,
      pageSize: 1000
    }) as any
    
    if (res.code === 0) {
      const msgList = res.data.list || []
      messages.value = msgList.map((m: any) => ({
        id: m.id,
        type: m.type === 1 || m.type === 'assistant' ? 'assistant' : 'user',
        content: m.content || '',
        reasoningContent: m.reasoningContent || '',
        showReasoning: true,
        segments: m.segments || [],
        webSearchPages: m.webSearchPages || []
      }))
      
      // Auto scroll bottom
      nextTick(() => {
        if (messageContainerRef.value) {
          messageContainerRef.value.scrollTop = messageContainerRef.value.scrollHeight
        }
      })
    }
  } catch (err) {
    console.error(err)
    ElMessage.error('加载历史聊天记录失败')
  } finally {
    messagesLoading.value = false
  }
}

onMounted(() => {
  const idStr = route.query.id
  if (idStr) {
    conversationId.value = parseInt(idStr as string, 10)
    getDetails(conversationId.value)
    getMessages(conversationId.value)
  } else {
    ElMessage.error('缺失会话编号参数')
    goBack()
  }
})
</script>

<style lang="scss" scoped>
.app-container {
  padding: 20px;
  background-color: #f8fafc;
  min-height: calc(100vh - 84px);
}

.mb-20 {
  margin-bottom: 20px;
}

.mt-8 {
  margin-top: 8px;
}

.mt-50 {
  margin-top: 50px;
}

.my-12 {
  margin-top: 12px;
  margin-bottom: 12px;
}

.mr-4 {
  margin-right: 4px;
}

.flex-between {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

// Page Header
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  
  .header-left {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  
  .page-title {
    font-size: 20px;
    font-weight: 600;
    color: #0f172a;
    margin: 0;
  }
  
  .back-btn {
    box-shadow: 0 1px 2px rgba(0,0,0,0.05);
    
    &:hover {
      background-color: #f1f5f9;
      color: #3b82f6;
    }
  }
}

// Meta Card
.meta-card {
  border-radius: 12px;
  box-shadow: 0 1px 3px 0 rgba(0, 0, 0, 0.05);
  
  .card-header {
    font-weight: bold;
    color: #1e293b;
  }
}

.meta-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.meta-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  
  .label {
    color: #64748b;
  }
  
  .value {
    color: #1e293b;
    font-weight: 500;
    
    &.font-small {
      font-size: 12px;
      color: #475569;
    }
  }
}

.meta-config-title {
  font-size: 12px;
  font-weight: bold;
  color: #94a3b8;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

// Chat Card
.chat-card {
  border-radius: 12px;
  box-shadow: 0 1px 3px 0 rgba(0, 0, 0, 0.05);
  
  .card-header {
    font-weight: bold;
    color: #1e293b;
  }
}

.chat-viewport {
  height: calc(100vh - 210px);
  overflow-y: auto;
  background-color: #f8fafc;
  padding: 24px;
}

.chat-messages {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.message-wrapper {
  display: flex;
  gap: 16px;
  max-width: 85%;
  align-self: flex-start;

  &.user {
    align-self: flex-end;
    flex-direction: row-reverse;
    
    .message-avatar {
      background: linear-gradient(135deg, #3b82f6, #2563eb);
    }
    
    .message-bubble {
      background-color: #3b82f6;
      color: #ffffff;
      border-bottom-right-radius: 2px;
      box-shadow: 0 4px 6px -1px rgba(59, 130, 246, 0.2);
    }
  }

  &.assistant {
    .message-avatar {
      background: linear-gradient(135deg, #10b981, #059669);
    }
    
    .message-bubble {
      background-color: #ffffff;
      color: #0f172a;
      border-bottom-left-radius: 2px;
      border: 1px solid #e2e8f0;
      box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.05);
    }
  }

  .message-avatar {
    width: 40px;
    height: 40px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 20px;
    color: #fff;
    flex-shrink: 0;
    box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
  }

  .message-body {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .message-bubble {
    padding: 14px 18px;
    border-radius: 18px;
    font-size: 14px;
    line-height: 1.6;
    word-break: break-word;
  }
}

// Deep Thinking Block
.reasoning-block {
  background-color: #f1f5f9;
  border-left: 3px solid #64748b;
  border-radius: 4px;
  padding: 8px 12px;
  margin-bottom: 8px;
  font-size: 13px;

  .reasoning-header {
    display: flex;
    align-items: center;
    color: #475569;
    font-weight: bold;
    cursor: pointer;
    user-select: none;
    
    .el-icon {
      transition: transform 0.2s ease;
    }
  }

  .reasoning-content {
    margin-top: 6px;
    color: #64748b;
    white-space: pre-wrap;
    line-height: 1.5;
  }
}

// Reference lists
.reference-block {
  .ref-title {
    font-size: 12px;
    font-weight: bold;
    color: #64748b;
    margin-bottom: 6px;
  }

  .ref-list {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .ref-tag {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    background-color: #eff6ff;
    border: 1px solid #bfdbfe;
    color: #1d4ed8;
    padding: 4px 8px;
    border-radius: 6px;
    font-size: 12px;
    cursor: pointer;
    transition: all 0.2s ease;

    &:hover {
      background-color: #dbeafe;
    }

    &.search-tag {
      text-decoration: none;
      background-color: #f0fdf4;
      border-color: #bbf7d0;
      color: #15803d;

      &:hover {
        background-color: #dcfce7;
      }
    }
  }
}

.segment-popover-content {
  font-size: 13px;
  color: #334155;
  line-height: 1.5;
  
  .popover-text {
    margin-top: 4px;
    background-color: #f8fafc;
    padding: 8px;
    border-radius: 6px;
    max-height: 200px;
    overflow-y: auto;
    border: 1px solid #e2e8f0;
  }
}

.markdown-body {
  :deep(p) {
    margin: 0 0 8px 0;
    &:last-child {
      margin-bottom: 0;
    }
  }
  :deep(pre) {
    background-color: #f1f5f9;
    padding: 10px;
    border-radius: 6px;
    overflow-x: auto;
    font-size: 12px;
    margin: 8px 0;
  }
}
</style>
