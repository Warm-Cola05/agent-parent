<template>
  <div class="app-container">
    <!-- 检索过滤卡片 -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="服务名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入 MCP 服务名称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="传输协议" prop="transportType">
          <el-select v-model="queryParams.transportType" placeholder="全部协议" clearable style="width: 160px">
            <el-option label="SSE" :value="1" />
            <el-option label="Streamable HTTP" :value="2" />
            <el-option label="Stdio (本地进程)" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="连接状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="全部状态" clearable style="width: 140px">
            <el-option label="已连接 (connected)" value="connected" />
            <el-option label="未连接 (disconnected)" value="disconnected" />
            <el-option label="连接异常 (error)" value="error" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 表格内容 -->
    <div class="table-card">
      <div class="table-operations">
        <el-button type="primary" icon="Plus" @click="handleAdd">新建 MCP 服务</el-button>
        <div class="table-tip">
          <el-icon><InfoFilled /></el-icon>
          <span>MCP (Model Context Protocol) 开放标准，动态管理工具服务，无需重启直接挂载智能体调用。</span>
        </div>
      </div>

      <el-table v-loading="loading" :data="serverList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="70" />
        <el-table-column label="服务名称" align="left" prop="name" min-width="160">
          <template #default="{ row }">
            <div class="server-name-cell">
              <span class="server-title">{{ row.name }}</span>
              <span class="server-desc" :title="row.description">{{ row.description || '暂无描述' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="传输协议" align="center" width="150">
          <template #default="{ row }">
            <el-tag v-if="row.transportType === 1" type="success" effect="light">SSE</el-tag>
            <el-tag v-else-if="row.transportType === 2" type="warning" effect="light">Streamable HTTP</el-tag>
            <el-tag v-else-if="row.transportType === 3" type="info" effect="light">Stdio (本地进程)</el-tag>
            <span v-else>未知</span>
          </template>
        </el-table-column>
        <el-table-column label="连接地址 / 命令" align="left" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="row.transportType === 3">
              <code class="code-badge">{{ row.command }} {{ (row.args || []).join(' ') }}</code>
            </template>
            <template v-else>
              <span class="endpoint-text">{{ row.endpoint || '-' }}</span>
            </template>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="120">
          <template #default="{ row }">
            <el-tag v-if="row.status === 'connected'" type="success" effect="dark" class="status-tag">
              <span class="status-dot online"></span> 已连接
            </el-tag>
            <el-tag v-else-if="row.status === 'error'" type="danger" effect="dark" class="status-tag">
              <span class="status-dot error"></span> 异常
            </el-tag>
            <el-tag v-else type="info" effect="plain" class="status-tag">
              <span class="status-dot offline"></span> 未连接
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发现能力 (工具)" align="center" width="160">
          <template #default="{ row }">
            <el-popover
              v-if="row.capabilities && row.capabilities.length > 0"
              placement="top"
              :width="280"
              trigger="hover"
            >
              <template #reference>
                <el-button link type="primary">
                  {{ row.capabilities.length }} 项工具能力
                </el-button>
              </template>
              <div class="capabilities-popover">
                <div class="popover-title">MCP 导出的工具能力列表：</div>
                <div class="tools-tag-group">
                  <el-tag
                    v-for="(cap, idx) in row.capabilities"
                    :key="idx"
                    size="small"
                    effect="plain"
                    class="tool-pill"
                  >
                    {{ cap }}
                  </el-tag>
                </div>
              </div>
            </el-popover>
            <span v-else class="text-muted">未测试/无工具</span>
          </template>
        </el-table-column>
        <el-table-column label="最后测试时间" align="center" prop="lastConnectDt" width="170">
          <template #default="{ row }">
            <span>{{ row.lastConnectDt ? formatDateTime(row.lastConnectDt) : '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="220" fixed="right">
          <template #default="{ row }">
            <el-button
              link
              type="primary"
              icon="Connection"
              :loading="testingId === row.id"
              @click="handleTestConnection(row)"
            >
              测试
            </el-button>
            <el-button link type="primary" icon="Edit" @click="handleUpdate(row)">修改</el-button>
            <el-button link type="danger" icon="Delete" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页组件 -->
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

    <!-- 创建 / 编辑 MCP 服务抽屉/弹窗 -->
    <el-dialog
      :title="dialog.title"
      v-model="dialog.visible"
      width="780px"
      class="spacious-dialog mcp-dialog"
      append-to-body
      destroy-on-close
    >
      <!-- 快捷预设模版栏 -->
      <div class="preset-templates-bar">
        <span class="preset-label">快捷填充模版：</span>
        <el-button size="small" round @click="applyPreset('filesystem')">文件系统 (Stdio)</el-button>
        <el-button size="small" round @click="applyPreset('weather')">全球天气 (SSE)</el-button>
        <el-button size="small" round @click="applyPreset('search')">企业知识搜索 (HTTP)</el-button>
        <el-button size="small" round @click="applyPreset('pandas')">Pandas 分析 (uvx)</el-button>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="mcp-form">
        <el-form-item label="服务名称" prop="name">
          <el-input v-model="form.name" placeholder="如：天气查询服务、文件系统工具" />
        </el-form-item>

        <el-form-item label="服务描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            placeholder="建议简要说明该 MCP 服务提供的能力与适用场景"
          />
        </el-form-item>

        <el-form-item label="传输协议" prop="transportType">
          <el-radio-group v-model="form.transportType" @change="handleTransportChange">
            <el-radio-button :value="1">SSE (Server-Sent Events)</el-radio-button>
            <el-radio-button :value="2">Streamable HTTP</el-radio-button>
            <el-radio-button :value="3">Stdio (本地进程)</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <!-- SSE 或 Streamable HTTP 的连接配置 -->
        <template v-if="form.transportType === 1 || form.transportType === 2">
          <el-form-item
            :label="form.transportType === 1 ? 'SSE 端点' : 'HTTP 端点'"
            prop="endpoint"
          >
            <el-input
              v-model="form.endpoint"
              :placeholder="form.transportType === 1 ? 'https://mcp-weather.example.com/sse' : 'https://mcp-search.internal.com/mcp'"
            />
            <div class="input-tip">
              {{ form.transportType === 1 ? '远程部署的 MCP SSE 端点地址' : '基于标准 HTTP 请求流式传输的端点地址' }}
            </div>
          </el-form-item>

          <el-form-item label="认证方式">
            <el-radio-group v-model="form.authType">
              <el-radio :value="0">无认证</el-radio>
              <el-radio :value="1">API Key</el-radio>
              <el-radio :value="2">Bearer Token</el-radio>
              <el-radio :value="3">OAuth</el-radio>
            </el-radio-group>
          </el-form-item>

          <!-- API Key 认证参数 -->
          <template v-if="form.authType === 1">
            <el-row :gutter="12">
              <el-col :span="10">
                <el-form-item label="Header 键" label-width="110px">
                  <el-input v-model="authApiKeyHeader" placeholder="默认 X-API-Key" />
                </el-form-item>
              </el-col>
              <el-col :span="14">
                <el-form-item label="密钥值" label-width="70px">
                  <el-input v-model="authApiKeyValue" type="password" show-password placeholder="请输入密钥" />
                </el-form-item>
              </el-col>
            </el-row>
          </template>

          <!-- Bearer 或 OAuth Token -->
          <template v-else-if="form.authType === 2 || form.authType === 3">
            <el-form-item label="Token">
              <el-input
                v-model="authToken"
                type="textarea"
                :rows="2"
                placeholder="请输入 Bearer Token 凭证"
              />
            </el-form-item>
          </template>
        </template>

        <!-- Stdio 本地进程模式配置 -->
        <template v-else-if="form.transportType === 3">
          <el-form-item label="启动命令" prop="command">
            <el-input v-model="form.command" placeholder="如：npx、uvx、node、python" />
            <div class="input-tip">本地系统可执行的命令，系统将通过子进程的 stdin/stdout 进行 MCP 协议握手</div>
          </el-form-item>

          <el-form-item label="命令参数">
            <el-input
              v-model="argsText"
              type="textarea"
              :rows="3"
              placeholder="参数列表，每行一个参数，或以空格隔开。例如：&#10;-y&#10;@modelcontextprotocol/server-filesystem&#10;/data/workspace"
            />
          </el-form-item>

          <el-form-item label="环境变量 (JSON)">
            <el-input
              v-model="envVarsText"
              type="textarea"
              :rows="2"
              placeholder='环境变量 JSON 格式，例如：{"NODE_ENV": "production"}'
            />
          </el-form-item>
        </template>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="dialog.visible = false">取 消</el-button>
          <el-button type="primary" :loading="submitting" @click="submitForm">保 存</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import {
  getMcpServerPage,
  createMcpServer,
  updateMcpServer,
  deleteMcpServer,
  testMcpServerConnection,
  type McpServerVO
} from '@/api/mcp'
import { ElMessage, ElMessageBox } from 'element-plus'
import { InfoFilled } from '@element-plus/icons-vue'

const loading = ref(false)
const submitting = ref(false)
const testingId = ref<number | null>(null)
const total = ref(0)
const serverList = ref<McpServerVO[]>([])

const queryFormRef = ref()
const formRef = ref()

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  transportType: undefined,
  status: ''
})

const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<Partial<McpServerVO>>({
  name: '',
  description: '',
  transportType: 1,
  endpoint: '',
  command: '',
  args: [],
  envVars: {},
  authType: 0,
  authConfig: {}
})

// 表单临时编辑辅助
const argsText = ref('')
const envVarsText = ref('')
const authApiKeyHeader = ref('X-API-Key')
const authApiKeyValue = ref('')
const authToken = ref('')

const rules = {
  name: [{ required: true, message: '服务名称不能为空', trigger: 'blur' }],
  transportType: [{ required: true, message: '请选择传输协议类型', trigger: 'change' }],
  endpoint: [
    {
      validator: (_rule: any, value: any, callback: any) => {
        if ((form.value.transportType === 1 || form.value.transportType === 2) && !value) {
          callback(new Error('端点地址不能为空'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  command: [
    {
      validator: (_rule: any, value: any, callback: any) => {
        if (form.value.transportType === 3 && !value) {
          callback(new Error('启动命令不能为空'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

const getList = async () => {
  loading.value = true
  try {
    const res: any = await getMcpServerPage(queryParams)
    serverList.value = res.data?.list || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

const resetQuery = () => {
  if (queryFormRef.value) {
    queryFormRef.value.resetFields()
  }
  queryParams.pageNo = 1
  getList()
}

const resetForm = () => {
  form.value = {
    name: '',
    description: '',
    transportType: 1,
    endpoint: '',
    command: '',
    args: [],
    envVars: {},
    authType: 0,
    authConfig: {}
  }
  argsText.value = ''
  envVarsText.value = ''
  authApiKeyHeader.value = 'X-API-Key'
  authApiKeyValue.value = ''
  authToken.value = ''
}

const handleAdd = () => {
  resetForm()
  dialog.title = '新建 MCP 服务'
  dialog.visible = true
}

const handleUpdate = (row: McpServerVO) => {
  resetForm()
  form.value = { ...row }
  // 解析辅助参数
  if (row.args && Array.isArray(row.args)) {
    argsText.value = row.args.join('\n')
  }
  if (row.envVars) {
    envVarsText.value = JSON.stringify(row.envVars, null, 2)
  }
  if (row.authType === 1 && row.authConfig) {
    authApiKeyHeader.value = row.authConfig.key || 'X-API-Key'
    authApiKeyValue.value = row.authConfig.value || ''
  } else if ((row.authType === 2 || row.authType === 3) && row.authConfig) {
    authToken.value = row.authConfig.token || ''
  }
  dialog.title = '编辑 MCP 服务'
  dialog.visible = true
}

const handleTransportChange = () => {
  // 切换协议时重置相关校验
  if (formRef.value) {
    formRef.value.clearValidate()
  }
}

const applyPreset = (preset: 'filesystem' | 'weather' | 'search' | 'pandas') => {
  if (preset === 'filesystem') {
    form.value.name = '文件系统工具'
    form.value.description = '提供本地文件读写与目录浏览能力'
    form.value.transportType = 3
    form.value.command = 'npx'
    argsText.value = '-y\n@modelcontextprotocol/server-filesystem\n/tmp'
    envVarsText.value = JSON.stringify({ NODE_ENV: 'production' }, null, 2)
    form.value.authType = 0
  } else if (preset === 'weather') {
    form.value.name = '全球天气查询服务'
    form.value.description = '提供全球实时天气与多日气象预报能力'
    form.value.transportType = 1
    form.value.endpoint = 'https://mcp-weather.example.com/sse'
    form.value.authType = 1
    authApiKeyHeader.value = 'X-API-Key'
    authApiKeyValue.value = 'sample-weather-api-key'
  } else if (preset === 'search') {
    form.value.name = '企业知识搜索'
    form.value.description = '搜索内部知识库和企业文档'
    form.value.transportType = 2
    form.value.endpoint = 'https://mcp-search.internal.com/mcp'
    form.value.authType = 2
    authToken.value = 'eyJhbGciOiJIUzI1NiIs...'
  } else if (preset === 'pandas') {
    form.value.name = 'Pandas 数据分析'
    form.value.description = '基于 Python Pandas 的表格统计与数据深度运算'
    form.value.transportType = 3
    form.value.command = 'uvx'
    argsText.value = 'mcp-server-pandas'
    envVarsText.value = JSON.stringify({ DATA_DIR: '/data/datasets' }, null, 2)
    form.value.authType = 0
  }
}

const submitForm = () => {
  formRef.value?.validate(async (valid: boolean) => {
    if (!valid) return
    submitting.value = true
    try {
      // 提取 args
      if (form.value.transportType === 3) {
        form.value.args = argsText.value
          .split(/[\n\r]+/)
          .map(s => s.trim())
          .filter(Boolean)

        if (envVarsText.value.trim()) {
          try {
            form.value.envVars = JSON.parse(envVarsText.value)
          } catch (e) {
            ElMessage.error('环境变量 JSON 格式不正确')
            submitting.value = false
            return
          }
        } else {
          form.value.envVars = {}
        }
      } else {
        // HTTP / SSE 认证封装
        if (form.value.authType === 1) {
          form.value.authConfig = {
            key: authApiKeyHeader.value,
            value: authApiKeyValue.value
          }
        } else if (form.value.authType === 2 || form.value.authType === 3) {
          form.value.authConfig = {
            token: authToken.value
          }
        } else {
          form.value.authConfig = null
        }
      }

      if (form.value.id !== undefined) {
        await updateMcpServer(form.value)
        ElMessage.success('MCP 服务更新成功')
      } else {
        await createMcpServer(form.value)
        ElMessage.success('MCP 服务创建成功')
      }
      dialog.visible = false
      getList()
    } finally {
      submitting.value = false
    }
  })
}

const handleTestConnection = async (row: McpServerVO) => {
  if (!row.id) return
  testingId.value = row.id
  try {
    const res: any = await testMcpServerConnection(row.id)
    const result = res.data
    if (result && result.status === 'connected') {
      const caps = (result.capabilities || []).join('、')
      ElMessageBox.alert(
        `握手成功！共发现 ${result.capabilities?.length || 0} 项工具能力：${caps || '无'}`,
        '连接测试成功',
        {
          confirmButtonText: '确定',
          type: 'success'
        }
      )
    } else {
      ElMessageBox.alert(
        `未能连接到 MCP 服务：${result?.errorMsg || '未知异常'}，请检查端点连通性或本地环境命令配置。`,
        '连接测试失败',
        {
          confirmButtonText: '确定',
          type: 'error'
        }
      )
    }
    getList()
  } catch (err: any) {
    ElMessage.error(err.message || '连接测试异常')
  } finally {
    testingId.value = null
  }
}

const handleDelete = (row: McpServerVO) => {
  ElMessageBox.confirm(
    `是否确认删除 MCP 服务 "${row.name}"？删除前请确保无智能体仍绑定该服务。`,
    '确认删除',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(async () => {
    await deleteMcpServer(row.id!)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

const formatDateTime = (dtStr: string) => {
  if (!dtStr) return '-'
  return dtStr.replace('T', ' ').substring(0, 19)
}

onMounted(() => {
  getList()
})
</script>

<style scoped>
.table-tip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-left: 16px;
  font-size: 13px;
  color: var(--el-text-color-secondary, #909399);
}

.server-name-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.server-title {
  font-weight: 600;
  color: var(--el-text-color-primary, #303133);
}

.server-desc {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 220px;
}

.code-badge {
  background: var(--el-fill-color-light, #f5f7fa);
  padding: 2px 6px;
  border-radius: 4px;
  font-family: monospace;
  font-size: 12px;
  color: var(--el-color-primary, #409eff);
}

.endpoint-text {
  font-family: monospace;
  font-size: 12px;
}

.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  display: inline-block;
}

.status-dot.online {
  background: #67c23a;
  box-shadow: 0 0 6px #67c23a;
}

.status-dot.error {
  background: #f56c6c;
  box-shadow: 0 0 6px #f56c6c;
}

.status-dot.offline {
  background: #909399;
}

.capabilities-popover {
  padding: 4px;
}

.popover-title {
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--el-text-color-primary, #303133);
}

.tools-tag-group {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tool-pill {
  font-family: monospace;
}

.preset-templates-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 10px 14px;
  margin-bottom: 18px;
  background: var(--el-fill-color-light, #f8f9fa);
  border-radius: 8px;
  border: 1px dashed var(--el-border-color-lighter, #ebeef5);
}

.preset-label {
  font-size: 12px;
  font-weight: 500;
  color: var(--el-text-color-secondary, #909399);
}

.input-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary, #909399);
  line-height: 1.4;
  margin-top: 4px;
}

.text-muted {
  font-size: 12px;
  color: var(--el-text-color-placeholder, #a8abb2);
}
</style>
