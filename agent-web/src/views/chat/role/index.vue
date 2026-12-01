<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入角色名称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="角色类别" prop="category">
          <el-input v-model="queryParams.category" placeholder="请输入角色类别" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="是否公开" prop="publicStatus">
          <el-select v-model="queryParams.publicStatus" placeholder="全部" clearable style="width: 150px">
            <el-option label="是" :value="true" />
            <el-option label="否" :value="false" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- Table operations & grid -->
    <div class="table-card">
      <div class="table-operations">
        <el-button type="primary" icon="Plus" @click="handleAdd">新增角色</el-button>
      </div>

      <el-table v-loading="loading" :data="roleList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="头像" align="center" width="80">
          <template #default="scope">
            <el-avatar :size="40" :src="scope.row.avatar">
              <el-icon><User /></el-icon>
            </el-avatar>
          </template>
        </el-table-column>
        <el-table-column label="角色名称" align="center" prop="name" width="150" />
        <el-table-column label="分类" align="center" prop="category" width="120" />
        <el-table-column label="角色描述" align="left" prop="description" show-overflow-tooltip />
        <el-table-column label="是否公开" align="center" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.publicStatus ? 'success' : 'info'">
              {{ scope.row.publicStatus ? '公开' : '私有' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="挂载能力" align="center" width="160">
          <template #default="scope">
            <el-space wrap :size="4">
              <el-tag v-if="scope.row.toolIds?.length" size="small" type="primary">工具: {{ scope.row.toolIds.length }}</el-tag>
              <el-tag v-if="scope.row.skillIds?.length" size="small" type="success">技能: {{ scope.row.skillIds.length }}</el-tag>
              <el-tag v-if="scope.row.mcpServerIds?.length" size="small" type="warning">MCP: {{ scope.row.mcpServerIds.length }}</el-tag>
              <span v-if="!scope.row.toolIds?.length && !scope.row.skillIds?.length && !scope.row.mcpServerIds?.length" style="color: #94a3b8; font-size: 12px">默认配置</span>
            </el-space>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="100">
          <template #default="scope">
            <el-switch
              v-model="scope.row.status"
              :active-value="0"
              :inactive-value="1"
              @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="排序" align="center" prop="sort" width="80" />
        <el-table-column label="操作" align="center" width="180">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)">修改</el-button>
            <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="queryParams.pageNo"
          v-model:page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 30, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="total"
          @size-change="getList"
          @current-change="getList"
        />
      </div>
    </div>

    <!-- Add or Modify Dialog -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="840px" class="spacious-dialog" append-to-body>
      <el-form ref="roleFormRef" :model="form" :rules="rules" label-width="135px" class="role-edit-form">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入角色名称" />
        </el-form-item>

        <el-form-item label="关联模型" prop="modelId">
          <el-select v-model="form.modelId" placeholder="选择运行此角色的模型" style="width: 100%">
            <el-option v-for="model in modelOptions" :key="model.id" :label="model.name" :value="model.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="角色头像" prop="avatar">
          <el-upload
            class="avatar-uploader"
            action="/api/admin/file/upload"
            :headers="uploadHeaders"
            :show-file-list="false"
            :on-success="handleAvatarSuccess"
            :before-upload="beforeAvatarUpload"
          >
            <img v-if="form.avatar" :src="form.avatar" class="avatar-preview" />
            <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
          </el-upload>
        </el-form-item>

        <el-form-item label="分类" prop="category">
          <el-input v-model="form.category" placeholder="例如：法律助理、政务写作" />
        </el-form-item>

        <el-form-item label="角色描述" prop="description">
          <el-input v-model="form.description" placeholder="对该角色的精简介绍，展示给普通用户" />
        </el-form-item>

        <el-form-item label="系统预设提示" prop="systemMessage">
          <el-input
            v-model="form.systemMessage"
            type="textarea"
            :rows="4"
            placeholder="System Message / System Prompt 人设设定，指导大模型如何扮演这个角色"
          />
        </el-form-item>

        <el-form-item label="绑定工具列表">
          <el-select v-model="form.toolIds" placeholder="多选绑定工具/插件" multiple style="width: 100%">
            <el-option v-for="t in toolOptions" :key="t.id" :label="t.name" :value="t.id">
              <div class="tool-option-content">
                <span class="tool-name">{{ t.name }}</span>
                <span class="tool-desc" :title="t.description">{{ t.description || '暂无描述' }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item label="绑定知识库">
          <el-select v-model="form.knowledgeIds" placeholder="多选绑定知识库" multiple style="width: 100%">
            <el-option v-for="k in knowledgeOptions" :key="k.id" :label="k.name" :value="k.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="绑定 MCP 服务">
          <el-select
            v-model="form.mcpServerIds"
            placeholder="多选绑定已配置的 MCP 服务（运行时动态发现并加载工具）"
            multiple
            filterable
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="s in mcpServerOptions"
              :key="s.id"
              :label="s.name"
              :value="s.id"
            >
              <div class="mcp-option-content">
                <span class="mcp-name">{{ s.name }}</span>
                <el-tag size="small" :type="s.transportType === 1 ? 'success' : (s.transportType === 2 ? 'warning' : 'info')" style="margin: 0 8px">
                  {{ s.transportType === 1 ? 'SSE' : (s.transportType === 2 ? 'Streamable HTTP' : 'Stdio') }}
                </el-tag>
                <span class="mcp-desc">{{ s.description || '' }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item label="绑定专属技能">
          <el-select
            v-model="form.skillIds"
            placeholder="多选绑定该角色的专属动态技能（留空则默认按意图从全量技能池中通过 RAG 智能召回）"
            multiple
            filterable
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="s in skillOptions"
              :key="s.id"
              :label="s.displayName || s.name"
              :value="s.id"
            >
              <div class="mcp-option-content">
                <span class="mcp-name">{{ s.displayName || s.name }}</span>
                <el-tag size="small" type="success" style="margin: 0 8px">
                  {{ s.scriptType }}
                </el-tag>
                <span class="mcp-desc">{{ s.description || '' }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>

        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="1" style="width: 220px" />
        </el-form-item>

        <el-form-item label="公开状态" prop="publicStatus">
          <el-radio-group v-model="form.publicStatus">
            <el-radio :value="true">公开</el-radio>
            <el-radio :value="false">私有</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">正常</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="submitLoading" @click="submitForm">确 定</el-button>
          <el-button :disabled="submitLoading" @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getChatRolePage, createChatRole, updateChatRole, deleteChatRole } from '@/api/role'
import { getModelPage } from '@/api/model'
import { getToolPage } from '@/api/tool'
import { getKnowledgePage } from '@/api/knowledge'
import { getMcpServerList } from '@/api/mcp'
import { getSkillList } from '@/api/skill'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, User } from '@element-plus/icons-vue'

const loading = ref(false)
const submitLoading = ref(false)
const total = ref(0)
const roleList = ref([])

const queryFormRef = ref()
const roleFormRef = ref()

const modelOptions = ref<any[]>([])
const toolOptions = ref<any[]>([])
const knowledgeOptions = ref<any[]>([])
const mcpServerOptions = ref<any[]>([])
const skillOptions = ref<any[]>([])
const uploadHeaders = ref<any>({})

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  category: '',
  publicStatus: undefined
})

const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<any>({})

const rules = {
  name: [{ required: true, message: '角色名称不能为空', trigger: 'blur' }],
  modelId: [{ required: true, message: '请选择关联模型', trigger: 'change' }],
  systemMessage: [{ required: true, message: '角色设定提示不能为空', trigger: 'blur' }],
  publicStatus: [{ required: true, message: '请选择公开状态', trigger: 'change' }],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }]
}

const getList = async () => {
  loading.value = true
  try {
    const res = await getChatRolePage(queryParams) as any
    roleList.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

// Load dynamic selector options
const loadOptions = async () => {
  try {
    const [models, tools, knowledge, mcpServers, skills] = await Promise.all([
      getModelPage({ pageNo: 1, pageSize: 100 }),
      getToolPage({ pageNo: 1, pageSize: 100 }),
      getKnowledgePage({ pageNo: 1, pageSize: 100 }),
      getMcpServerList(),
      getSkillList()
    ]) as any
    modelOptions.value = models?.data?.list || []
    toolOptions.value = tools?.data?.list || []
    knowledgeOptions.value = knowledge?.data?.list || []
    mcpServerOptions.value = mcpServers?.data || []
    skillOptions.value = skills?.data || []
  } catch (err) {
    console.error('Failed to load selector options', err)
  }
}

const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

const resetQuery = () => {
  queryFormRef.value.resetFields()
  handleQuery()
}

const resetForm = () => {
  form.value = {
    id: undefined,
    modelId: undefined,
    name: '',
    avatar: '',
    category: '',
    sort: 1,
    description: '',
    systemMessage: '',
    knowledgeIds: [],
    toolIds: [],
    skillIds: [],
    mcpServerIds: [],
    mcpClientNames: [],
    publicStatus: true,
    status: 0
  }
  if (roleFormRef.value) {
    roleFormRef.value.resetFields()
  }
}

const handleAvatarSuccess = (response: any) => {
  if (response && response.code === 0) {
    form.value.avatar = response.data
    ElMessage.success('头像上传成功')
  } else {
    ElMessage.error(response?.msg || '头像上传失败')
  }
}

const beforeAvatarUpload = (rawFile: any) => {
  if (rawFile.type !== 'image/jpeg' && rawFile.type !== 'image/png' && rawFile.type !== 'image/gif' && rawFile.type !== 'image/webp') {
    ElMessage.error('头像只能是 JPG/PNG/GIF/WEBP 格式!')
    return false
  } else if (rawFile.size / 1024 / 1024 > 2) {
    ElMessage.error('头像大小不能超过 2MB!')
    return false
  }
  return true
}

const handleAdd = () => {
  resetForm()
  submitLoading.value = false
  uploadHeaders.value = {
    Authorization: 'Bearer ' + (localStorage.getItem('admin_token') || '')
  }
  dialog.title = '添加 AI 角色'
  dialog.visible = true
}

const handleUpdate = (row: any) => {
  resetForm()
  submitLoading.value = false
  form.value = {
    ...row,
    knowledgeIds: row.knowledgeIds || [],
    toolIds: row.toolIds || [],
    skillIds: row.skillIds || [],
    mcpServerIds: row.mcpServerIds || [],
    mcpClientNames: row.mcpClientNames || []
  }
  uploadHeaders.value = {
    Authorization: 'Bearer ' + (localStorage.getItem('admin_token') || '')
  }
  dialog.title = '修改 AI 角色'
  dialog.visible = true
}

const handleStatusChange = async (row: any) => {
  try {
    await updateChatRole({
      id: row.id,
      modelId: row.modelId,
      name: row.name,
      avatar: row.avatar,
      category: row.category,
      sort: row.sort,
      description: row.description,
      systemMessage: row.systemMessage,
      knowledgeIds: row.knowledgeIds,
      toolIds: row.toolIds,
      mcpClientNames: row.mcpClientNames,
      publicStatus: row.publicStatus,
      status: row.status
    })
    ElMessage.success('修改成功')
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0
  }
}

const submitForm = () => {
  if (!roleFormRef.value) return
  roleFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      submitLoading.value = true
      try {
        if (form.value.id !== undefined) {
          await updateChatRole(form.value)
          ElMessage.success('修改成功')
        } else {
          await createChatRole(form.value)
          ElMessage.success('新增成功')
        }
        dialog.visible = false
        getList()
      } catch (error) {
        console.error('提交角色表单失败:', error)
      } finally {
        submitLoading.value = false
      }
    }
  })
}

const cancel = () => {
  dialog.visible = false
  submitLoading.value = false
}

const handleDelete = (row: any) => {
  ElMessageBox.confirm('是否确认删除角色编号为 "' + row.id + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteChatRole(row.id)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

onMounted(() => {
  loadOptions()
  getList()
})
</script>

<style scoped>
.avatar-uploader {
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  width: 80px;
  height: 80px;
  transition: var(--el-transition-duration-fast);
  display: flex;
  align-items: center;
  justify-content: center;
}
.avatar-uploader:hover {
  border-color: var(--el-color-primary);
}
.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 80px;
  height: 80px;
  text-align: center;
  display: flex;
  align-items: center;
  justify-content: center;
}
.avatar-preview {
  width: 80px;
  height: 80px;
  display: block;
  object-fit: cover;
}

.tool-option-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
}

.tool-name {
  font-weight: 500;
}

.tool-desc {
  font-size: 11px;
  color: #8e8e93;
  margin-left: 12px;
  max-width: 280px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mcp-option-content {
  display: flex;
  align-items: center;
  width: 100%;
}

.mcp-name {
  font-weight: 500;
}

.mcp-desc {
  font-size: 11px;
  color: #8e8e93;
  margin-left: auto;
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 修改角色表单 Label 字体加粗放大、颜色加深 */
:deep(.role-edit-form .el-form-item) {
  margin-bottom: 22px;
}

:deep(.role-edit-form .el-form-item__label) {
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
  line-height: 36px;
  letter-spacing: 0.3px;
}

/* 顶部查询表单 Label 同步加粗加深 */
:deep(.search-card .el-form-item__label) {
  font-size: 14px;
  font-weight: 600;
  color: #1e293b;
}

.spacious-dialog :deep(.el-dialog__body) {
  max-height: 72vh;
  overflow-y: auto;
  padding: 20px 32px;
}
</style>
