<template>
  <div class="conversation-manage-container app-container">
    <!-- Filter Card -->
    <el-card class="filter-card mb-20" shadow="never">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef" class="demo-form-inline">
        <el-form-item label="用户 ID" prop="userId">
          <el-input-number
            v-model="queryParams.userId"
            placeholder="查询指定用户"
            :controls="false"
            style="width: 180px;"
            clearable
          />
        </el-form-item>
        <el-form-item label="会话标题" prop="title">
          <el-input
            v-model="queryParams.title"
            placeholder="搜索会话标题..."
            clearable
            style="width: 220px;"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleQuery">搜索</el-button>
          <el-button :icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Table Card -->
    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="list" border style="width: 100%" class="custom-table">
        <el-table-column label="会话 ID" align="center" prop="id" width="100" />
        <el-table-column label="会话标题" header-align="center" align="left" prop="title" min-width="200">
          <template #default="scope">
            <div class="title-cell-wrapper">
              <span class="title-text">{{ scope.row.title || '无标题' }}</span>
              <el-tag v-if="scope.row.pinned" size="small" type="warning" effect="dark" class="ml-8">
                置顶
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="用户 ID" align="center" prop="userId" width="120" />
        <el-table-column label="绑定角色" align="center" prop="roleName" width="150" />
        <el-table-column label="大模型" align="center" prop="model" width="160">
          <template #default="scope">
            <el-tag size="small" type="success" effect="plain">{{ scope.row.model || '未指定' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" align="center" prop="createTime" width="180">
          <template #default="scope">
            <span>{{ formatTime(scope.row.createTime) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="180" fixed="right">
          <template #default="scope">
            <el-button
              type="primary"
              link
              :icon="View"
              @click="handleViewDetail(scope.row)"
            >
              聊天记录
            </el-button>
            <el-button
              type="danger"
              link
              :icon="Delete"
              @click="handleDelete(scope.row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- Pagination -->
      <div class="pagination-container mt-20 flex-end">
        <el-pagination
          v-model:current-page="queryParams.pageNo"
          v-model:page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="getList"
          @current-change="getList"
        />
      </div>
    </el-card>

  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { Search, Refresh, View, Delete } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getConversationPage, adminDeleteConversation } from '@/api/conversation'
import dayjs from 'dayjs'

const router = useRouter()

// Query inputs
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const queryParams = reactive({
  userId: undefined as number | undefined,
  title: '',
  pageNo: 1,
  pageSize: 10
})

// Format timestamps
const formatTime = (timeStr: string) => {
  if (!timeStr) return '-'
  return dayjs(timeStr).format('YYYY-MM-DD HH:mm:ss')
}

// Fetch conversation lists
const getList = async () => {
  loading.value = true
  try {
    const res = await getConversationPage(queryParams) as any
    if (res.code === 0) {
      list.value = res.data.list || []
      total.value = res.data.total || 0
    }
  } catch (err) {
    console.error(err)
    ElMessage.error('加载会话列表失败')
  } finally {
    loading.value = false
  }
}

// Query buttons
const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

const resetQuery = () => {
  queryParams.userId = undefined
  queryParams.title = ''
  queryParams.pageNo = 1
  getList()
}

// Delete item
const handleDelete = (row: any) => {
  ElMessageBox.confirm(`确定删除会话 "${row.title || '新对话'}" (ID: ${row.id}) 吗？此操作将一并删除所有底层的聊天记录！`, '严重警告', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning',
    confirmButtonClass: 'el-button--danger'
  }).then(async () => {
    try {
      const res = await adminDeleteConversation(row.id) as any
      if (res.code === 0) {
        ElMessage.success('删除会话成功')
        getList()
      }
    } catch (err) {
      console.error(err)
    }
  }).catch(() => {})
}

// Navigate to conversation detail page
const handleViewDetail = (row: any) => {
  router.push({
    path: '/chat/conversation/detail',
    query: { id: row.id }
  })
}

// Initial fetch
onMounted(() => {
  getList()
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

.mt-20 {
  margin-top: 20px;
}

.mt-50 {
  margin-top: 50px;
}

.ml-8 {
  margin-left: 8px;
}

.mr-4 {
  margin-right: 4px;
}

.flex-end {
  display: flex;
  justify-content: flex-end;
}

.title-cell-wrapper {
  display: flex;
  align-items: center;
  
  .title-text {
    font-weight: 500;
    color: #1e293b;
  }
}

.custom-table {
  border-radius: 8px;
  overflow: hidden;
}

// Drawer Chat layout
.drawer-content {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.meta-banner {
  display: flex;
  gap: 16px;
  background-color: #f1f5f9;
  padding: 12px 16px;
  border-radius: 8px;
  border-left: 4px solid #3b82f6;

  .meta-item {
    font-size: 13px;
    color: #475569;
    display: flex;
    align-items: center;
    gap: 4px;
    
    .label {
      font-weight: bold;
    }
  }
}

.chat-viewport {
  flex: 1;
  overflow-y: auto;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 16px;
  height: calc(100vh - 200px);
}

.chat-messages {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.message-wrapper {
  display: flex;
  gap: 12px;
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
    width: 36px;
    height: 36px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 18px;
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
    padding: 12px 16px;
    border-radius: 16px;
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
