<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="所属知识库" prop="knowledgeId">
          <el-select v-model="queryParams.knowledgeId" placeholder="选择知识库" clearable style="width: 220px" @change="handleQuery">
            <el-option v-for="k in knowledgeOptions" :key="k.id" :label="k.name" :value="k.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入文档名称" clearable @keyup.enter="handleQuery" />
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
        <el-button type="primary" icon="Upload" @click="handleAdd">上传文档</el-button>
      </div>

      <el-table v-loading="loading" :data="documentList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="所属知识库" align="center" width="180">
          <template #default="scope">
            <span>{{ getKnowledgeName(scope.row.knowledgeId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="文档名称" align="left" prop="name" />
        <el-table-column label="最大 Token 分片数" align="center" prop="segmentMaxTokens" width="150" />
        <el-table-column label="状态" align="center" width="120">
          <template #default="scope">
            <el-switch
              v-model="scope.row.status"
              :active-value="0"
              :inactive-value="1"
              @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="220">
          <template #default="scope">
            <el-button link type="primary" icon="View" @click="handleView(scope.row)">查看</el-button>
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

    <!-- Upload/Add Dialog -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="900px" class="spacious-dialog" append-to-body>
      <el-form ref="documentFormRef" :model="form" :rules="rules" label-width="120px" v-loading="formLoading" element-loading-text="文档正在上传并解析中，请稍候...">
        <el-form-item label="所属知识库" prop="knowledgeId" v-if="form.id === undefined">
          <el-select v-model="form.knowledgeId" placeholder="选择目标知识库" style="width: 100%">
            <el-option v-for="k in knowledgeOptions" :key="k.id" :label="k.name" :value="k.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="文档名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入文档名称 (例如: 劳动法用户指南)" />
        </el-form-item>

        <!-- Selection of local file -->
        <el-form-item label="选择本地文件" v-if="form.id === undefined">
          <el-upload
            class="document-uploader"
            drag
            action="/api/admin/file/upload"
            :headers="uploadHeaders"
            :limit="1"
            :on-success="handleUploadSuccess"
            :on-error="handleUploadError"
            :before-upload="beforeUpload"
            style="width: 100%"
          >
            <el-icon class="el-icon--upload"><upload-filled /></el-icon>
            <div class="el-upload__text">
              将本地文件拖到此处，或<em>点击上传</em>
            </div>
            <template #tip>
              <div class="el-upload__tip">
                支持 PDF、TXT、Markdown(MD)、DOCX 等常见文档，单文件不超过 20MB
              </div>
            </template>
          </el-upload>
        </el-form-item>

        <!-- Document File URL input for robustness -->
        <el-form-item label="文档链接/URL" prop="url" v-if="form.id === undefined">
          <el-input v-model="form.url" placeholder="上传本地文件后自动生成，也可手动输入公网下载链接" />
          <div class="input-tip">支持上传到对象存储后的公开可访问链接，方便后台直接解析。</div>
        </el-form-item>

        <el-form-item label="切片策略" prop="splitStrategy">
          <el-select v-model="form.splitStrategy" placeholder="选择文档切片策略" style="width: 100%">
            <el-option v-for="s in splitStrategyOptions" :key="s.code" :label="s.name" :value="s.code" />
          </el-select>
        </el-form-item>

        <el-form-item :label="segmentMaxTokensLabel" prop="segmentMaxTokens">
          <el-input-number v-model="form.segmentMaxTokens" :min="100" :max="5000" :step="100" style="width: 100%" />
          <div class="input-tip">{{ segmentMaxTokensHint }}</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="formLoading" @click="submitForm">确 定</el-button>
          <el-button :disabled="formLoading" @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { useRoute } from 'vue-router'
import { getDocumentPage, createDocument, updateDocument, deleteDocument, getKnowledgePage, updateDocumentStatus, getSplitStrategies } from '@/api/knowledge'
import { ElMessage, ElMessageBox } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'

const route = useRoute()
const loading = ref(false)
const total = ref(0)
const documentList = ref([])

const queryFormRef = ref()
const documentFormRef = ref()

const knowledgeOptions = ref<any[]>([])
const uploadHeaders = ref<any>({})
const formLoading = ref(false)
const splitStrategyOptions = ref<any[]>([])

const segmentMaxTokensLabel = computed(() => {
  if (!form.value || !form.value.splitStrategy) return '分片最大 Token'
  switch (form.value.splitStrategy) {
    case 'paragraph':
      return '最大段落 Token'
    case 'token':
      return '单片最大 Token'
    case 'semantic':
      return '语义分段最大 Token'
    case 'markdown_qa':
      return '问题段最大 Token'
    case 'auto':
    default:
      return '分片最大 Token'
  }
})

const segmentMaxTokensHint = computed(() => {
  if (!form.value || !form.value.splitStrategy) return '系统将自动分析文档格式并应用最佳分割手段。推荐：500~1000。'
  switch (form.value.splitStrategy) {
    case 'paragraph':
      return '以段落/换行为界进行切分（无重叠），此参数限制单段最大允许 Token。超限时段落将被强制分裂。推荐：400~800。'
    case 'token':
      return '按机械 Token 字符边界硬切分（含重叠区）。推荐：600~1000。'
    case 'semantic':
      return '按句号、叹号等完整句子边界划分，保持语义块完整性。推荐：500~1000。'
    case 'markdown_qa':
      return '将 Markdown 二级标题识别为 QA 对进行切分。此参数限制问答块的最大 Token。推荐：800~1200。'
    case 'auto':
    default:
      return '系统将自动分析文档格式并应用最佳分割手段。推荐：500~1000。'
  }
})

const queryParams = reactive<any>({
  pageNo: 1,
  pageSize: 10,
  knowledgeId: undefined,
  name: ''
})

const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<any>({})

const rules = {
  knowledgeId: [{ required: true, message: '所属知识库不能为空', trigger: 'change' }],
  name: [{ required: true, message: '文档名称不能为空', trigger: 'blur' }],
  url: [
    { required: true, message: '文档链接不能为空', trigger: 'blur' },
    { type: 'url', message: '文档链接必须 be a valid URL format', trigger: 'blur' }
  ],
  segmentMaxTokens: [{ required: true, message: '请输入分片最大 Token 数', trigger: 'blur' }],
  splitStrategy: [{ required: true, message: '请选择切片策略', trigger: 'change' }]
}

const getList = async () => {
  loading.value = true
  try {
    const res = await getDocumentPage(queryParams) as any
    documentList.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (error) {
    console.error(error)
  } finally {
    loading.value = false
  }
}

const loadKnowledgeBases = async () => {
  try {
    const res = await getKnowledgePage({ pageNo: 1, pageSize: 100 }) as any
    knowledgeOptions.value = res.data.list || []
  } catch (err) {
    console.error(err)
  }
}

const getKnowledgeName = (id: number) => {
  const match = knowledgeOptions.value.find((k) => k.id === id)
  return match ? match.name : `知识库#${id}`
}

const handleStatusChange = async (row: any) => {
  const text = row.status === 0 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm('确认要' + text + '文档 "' + row.name + '" 吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await updateDocumentStatus({ id: row.id, status: row.status })
    ElMessage.success(text + '成功')
  } catch (err) {
    row.status = row.status === 0 ? 1 : 0
  }
}

const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

const resetQuery = () => {
  queryFormRef.value.resetFields()
  queryParams.knowledgeId = undefined
  handleQuery()
}

const resetForm = () => {
  form.value = {
    id: undefined,
    knowledgeId: queryParams.knowledgeId || undefined,
    name: '',
    url: '',
    segmentMaxTokens: 4000,
    splitStrategy: 'auto'
  }
  if (documentFormRef.value) {
    documentFormRef.value.resetFields()
  }
}

const handleAdd = () => {
  resetForm()
  // 动态读取最新的登录 Token 放置到请求头，解决 401 未认证问题
  uploadHeaders.value = {
    Authorization: 'Bearer ' + (localStorage.getItem('admin_token') || '')
  }
  dialog.title = '上传知识库文档'
  dialog.visible = true
}

const beforeUpload = (file: any) => {
  const isLt20M = file.size / 1024 / 1024 < 20
  if (!isLt20M) {
    ElMessage.error('上传文件大小不能超过 20MB!')
    return false
  }
  return true
}

const handleUploadSuccess = (response: any, file: any) => {
  if (response && response.code === 0) {
    ElMessage.success('文件上传成功')
    form.value.url = response.data // 填充上传返回的公网链接
    if (!form.value.name) {
      // 截取掉扩展名做为默认文档名
      const lastDot = file.name.lastIndexOf('.')
      form.value.name = lastDot > 0 ? file.name.substring(0, lastDot) : file.name
    }
  } else {
    ElMessage.error(response?.msg || '文件上传失败')
  }
}

const handleUploadError = (err: any) => {
  ElMessage.error('文件上传接口请求失败，请检查网络或 MinIO 配置')
  console.error(err)
}

const handleUpdate = (row: any) => {
  resetForm()
  form.value = {
    id: row.id,
    name: row.name,
    segmentMaxTokens: row.segmentMaxTokens,
    splitStrategy: row.splitStrategy
  }
  dialog.title = '修改文档配置'
  dialog.visible = true
}

const submitForm = () => {
  documentFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      formLoading.value = true
      try {
        if (form.value.id !== undefined) {
          await updateDocument(form.value)
          ElMessage.success('修改成功')
        } else {
          await createDocument(form.value)
          ElMessage.success('上传并解析中...')
        }
        dialog.visible = false
        getList()
      } catch (error) {
        console.error(error)
      } finally {
        formLoading.value = false
      }
    }
  })
}

const cancel = () => {
  dialog.visible = false
}

const handleDelete = (row: any) => {
  ElMessageBox.confirm('是否确认删除文档为 "' + row.name + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteDocument(row.id)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

const handleView = (row: any) => {
  if (row.url) {
    window.open(row.url, '_blank')
  } else {
    ElMessage.warning('暂无文档预览链接')
  }
}

const loadSplitStrategies = async () => {
  try {
    const res = await getSplitStrategies() as any
    splitStrategyOptions.value = res.data || []
  } catch (err) {
    console.error(err)
  }
}

onMounted(async () => {
  await loadKnowledgeBases()
  await loadSplitStrategies()
  // Check if routed with a specific knowledgeId
  if (route.query.knowledgeId) {
    queryParams.knowledgeId = Number(route.query.knowledgeId)
  }
  getList()
})
</script>

<style scoped>
.input-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
  margin-top: 5px;
}
</style>
