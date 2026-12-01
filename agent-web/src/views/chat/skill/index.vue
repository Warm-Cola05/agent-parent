<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="技能名称/编码" prop="name">
          <el-input
            v-model="queryParams.name"
            placeholder="请输入名称或编码"
            clearable
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="脚本类型" prop="scriptType">
          <el-select
            v-model="queryParams.scriptType"
            placeholder="请选择类型"
            clearable
            style="width: 160px"
          >
            <el-option label="PYTHON" value="PYTHON" />
            <el-option label="GROOVY" value="GROOVY" />
            <el-option label="JAVASCRIPT" value="JAVASCRIPT" />
            <el-option label="SOP" value="SOP" />
            <el-option label="PROMPT" value="PROMPT" />
            <el-option label="MARKDOWN" value="MARKDOWN" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select
            v-model="queryParams.status"
            placeholder="请选择状态"
            clearable
            style="width: 140px"
          >
            <el-option label="正常" :value="0" />
            <el-option label="停用" :value="1" />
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
        <div class="op-left">
          <el-button type="primary" icon="Plus" @click="handleAdd">新建技能</el-button>
          <el-button type="success" icon="Document" plain @click="openImportMdDialog">
            导入 SKILL.md
          </el-button>
          <el-button type="warning" icon="Upload" plain @click="openImportZipDialog">
            导入 Zip 技能包
          </el-button>
        </div>
        <div class="op-right">
          <el-tag type="info" effect="plain" class="info-tip-tag">
            💡 技能已内置 Qdrant 向量化索引，可被智能体通过 Skill RAG 意图动态召回
          </el-tag>
        </div>
      </div>

      <el-table v-loading="loading" :data="skillList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="技能标识与名称" align="left" min-width="220">
          <template #default="scope">
            <div class="skill-name-cell">
              <span class="skill-display-name">{{ scope.row.displayName || scope.row.name }}</span>
              <span class="skill-code-tag">{{ scope.row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="脚本类型" align="center" width="130">
          <template #default="scope">
            <el-tag :type="getScriptTypeTag(scope.row.scriptType)" effect="light">
              {{ scope.row.scriptType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="技能描述 (RAG 匹配依据)" align="left" min-width="260" show-overflow-tooltip>
          <template #default="scope">
            <span>{{ scope.row.description || '暂无描述' }}</span>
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
        <el-table-column label="操作" align="center" width="220" fixed="right">
          <template #default="scope">
            <el-button link type="success" icon="VideoPlay" @click="handleDebug(scope.row)">调试</el-button>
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

    <!-- Create or Edit Dialog -->
    <el-dialog
      :title="dialog.title"
      v-model="dialog.visible"
      width="840px"
      class="spacious-dialog skill-edit-dialog"
      append-to-body
      destroy-on-close
    >
      <el-form ref="skillFormRef" :model="form" :rules="rules" label-width="110px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="技能编码" prop="name">
              <el-input
                v-model="form.name"
                placeholder="英文下划线，如 python_data_cleaner"
                :disabled="!!form.id"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示名称" prop="displayName">
              <el-input v-model="form.displayName" placeholder="如 Python 数据清洗器" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="脚本类型" prop="scriptType">
              <el-select v-model="form.scriptType" placeholder="请选择脚本类型" style="width: 100%">
                <el-option label="PYTHON (沙箱隔离执行)" value="PYTHON" />
                <el-option label="GROOVY (JVM 原生脚本)" value="GROOVY" />
                <el-option label="JAVASCRIPT (JS 引擎)" value="JAVASCRIPT" />
                <el-option label="SOP (业务规范指引)" value="SOP" />
                <el-option label="PROMPT (提示词规约)" value="PROMPT" />
                <el-option label="MARKDOWN (说明规约)" value="MARKDOWN" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="启用状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio :value="0">正常启用</el-radio>
                <el-radio :value="1">暂停使用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="功能描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            placeholder="详细描述该技能的功能与使用场景。大模型据此进行语义向量匹配与 Tool Calling 决策。"
          />
        </el-form-item>

        <el-form-item label="源码 / SOP" prop="scriptCode">
          <div class="code-editor-header">
            <span class="editor-title">{{ form.scriptType === 'SOP' || form.scriptType === 'PROMPT' ? 'SOP 规范文本' : '可执行脚本源码' }}</span>
            <el-button link type="primary" size="small" @click="insertCodeTemplate">填入基础示例模板</el-button>
          </div>
          <el-input
            v-model="form.scriptCode"
            type="textarea"
            :rows="9"
            class="code-textarea"
            placeholder="请输入脚本代码或 SOP 指引文本..."
          />
        </el-form-item>

        <el-form-item label="入参 Schema" prop="inputSchema">
          <div class="code-editor-header">
            <span class="editor-title">JSON Schema 参数定义（供大模型解析出参数字典）</span>
            <el-button link type="primary" size="small" @click="insertSchemaTemplate">填入标准 Schema 模板</el-button>
          </div>
          <el-input
            v-model="form.inputSchema"
            type="textarea"
            :rows="4"
            class="code-textarea"
            placeholder='{"type":"object","properties":{"data":{"type":"string","description":"待处理内容"}}}'
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">保 存</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- Debug Execution Drawer -->
    <el-drawer
      v-model="debugDrawer.visible"
      title="技能在线沙箱调试 (Online Debugger)"
      size="560px"
      destroy-on-close
    >
      <div v-if="debugDrawer.skill" class="debug-drawer-content">
        <div class="debug-meta-box">
          <div class="meta-row">
            <span class="label">当前技能：</span>
            <span class="value font-bold">{{ debugDrawer.skill.displayName }} ({{ debugDrawer.skill.name }})</span>
          </div>
          <div class="meta-row">
            <span class="label">运行引擎：</span>
            <el-tag :type="getScriptTypeTag(debugDrawer.skill.scriptType)" size="small">
              {{ debugDrawer.skill.scriptType }}
            </el-tag>
          </div>
        </div>

        <div class="debug-section">
          <div class="section-header">
            <span>输入参数 (JSON 格式)</span>
            <el-button link type="primary" size="small" @click="fillSampleArguments">
              <el-icon style="margin-right: 4px"><MagicStick /></el-icon>解析 Schema 生成示例入参
            </el-button>
          </div>
          <el-input
            v-model="debugDrawer.arguments"
            type="textarea"
            :rows="5"
            class="code-textarea"
            placeholder='输入 JSON 参数，例如：{"data": "test"}'
          />
        </div>

        <div class="debug-actions">
          <el-button
            type="primary"
            icon="VideoPlay"
            :loading="debugDrawer.loading"
            @click="runDebugExecution"
          >
            立即执行调试
          </el-button>
          <el-button icon="Delete" @click="debugDrawer.output = ''">清空输出</el-button>
        </div>

        <div class="debug-section result-section">
          <div class="section-header">
            <span>执行输出结果 (Terminal Output)</span>
            <span v-if="debugDrawer.duration" class="duration-tag">耗时: {{ debugDrawer.duration }} ms</span>
          </div>
          <div class="output-console" :class="{ 'has-error': debugDrawer.hasError }">
            <pre v-if="debugDrawer.output">{{ debugDrawer.output }}</pre>
            <div v-else-if="debugDrawer.loading" class="console-placeholder loading">
              <el-icon class="is-loading"><Loading /></el-icon> 正在驱动沙箱子进程运行...
            </div>
            <div v-else class="console-placeholder">点击上方“立即执行调试”查看沙箱标准流输出结果</div>
          </div>
        </div>
      </div>
    </el-drawer>

    <!-- Import SKILL.md Dialog -->
    <el-dialog
      title="从 SKILL.md 导入 / 更新技能"
      v-model="importMdDialog.visible"
      width="720px"
      append-to-body
    >
      <div class="import-tip">
        将标准规范的 <code>SKILL.md</code>（包含 YAML 前置元数据与 Markdown SOP 正文）粘贴在下方，系统将自动解析入库并建立向量索引：
      </div>
      <el-input
        v-model="importMdDialog.content"
        type="textarea"
        :rows="12"
        class="code-textarea"
        placeholder="---
name: sample_skill
display_name: 示例技能
description: 用于演示的技能
---
# 技能说明
这是技能的规范内容..."
      />
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="importMdDialog.loading" @click="submitImportMd">
            解析并导入
          </el-button>
          <el-button @click="importMdDialog.visible = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- Import Zip Dialog -->
    <el-dialog
      title="从 Zip 压缩包导入多文件技能包"
      v-model="importZipDialog.visible"
      width="540px"
      append-to-body
    >
      <div class="import-tip">
        支持导入包含 <code>SKILL.md</code>、<code>scripts/</code>、<code>references/</code> 的标准技能包目录压缩文件：
      </div>
      <el-upload
        class="upload-zip-box"
        drag
        action="#"
        :auto-upload="false"
        :limit="1"
        :on-change="handleZipFileChange"
        :file-list="importZipDialog.fileList"
        accept=".zip"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">
          将技能 Zip 压缩包拖到此处，或<em>点击选择上传</em>
        </div>
        <template #tip>
          <div class="el-upload__tip">只支持 .zip 文件，压缩包根目录下须包含 SKILL.md</div>
        </template>
      </el-upload>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="importZipDialog.loading" @click="submitImportZip">
            开始导入
          </el-button>
          <el-button @click="importZipDialog.visible = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { UploadFilled, Loading, MagicStick } from '@element-plus/icons-vue'
import {
  getSkillPage, createSkill, updateSkill, deleteSkill, executeSkill,
  importSkillMarkdown, importSkillZip
} from '@/api/skill'
import type { AiSkillVO } from '@/api/skill'

const loading = ref(false)
const total = ref(0)
const skillList = ref<AiSkillVO[]>([])

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  scriptType: undefined as string | undefined,
  status: undefined as number | undefined
})

const queryFormRef = ref()
const skillFormRef = ref()

const dialog = reactive({
  visible: false,
  title: ''
})

const form = ref<AiSkillVO>({
  id: undefined,
  name: '',
  displayName: '',
  description: '',
  scriptType: 'PYTHON',
  scriptCode: '',
  inputSchema: '',
  status: 0
})

const rules = {
  name: [
    { required: true, message: '技能编码不能为空', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_-]+$/, message: '技能编码只能包含字母、数字、下划线或连字符', trigger: 'blur' }
  ],
  displayName: [
    { required: true, message: '显示名称不能为空', trigger: 'blur' }
  ],
  scriptType: [
    { required: true, message: '请选择脚本类型', trigger: 'change' }
  ],
  scriptCode: [
    { required: true, message: '脚本源码或 SOP 规范不能为空', trigger: 'blur' }
  ]
}

// Debugger drawer state
const debugDrawer = reactive({
  visible: false,
  loading: false,
  skill: null as AiSkillVO | null,
  arguments: '{\n  "data": "测试输入内容"\n}',
  output: '',
  hasError: false,
  duration: 0
})

// Import dialogs state
const importMdDialog = reactive({
  visible: false,
  loading: false,
  content: ''
})

const importZipDialog = reactive({
  visible: false,
  loading: false,
  fileList: [] as any[],
  file: null as File | null
})

// Query & Pagination
const getList = async () => {
  loading.value = true
  try {
    const res: any = await getSkillPage(queryParams)
    skillList.value = res.data?.list || []
    total.value = res.data?.total || 0
  } catch (err) {
    console.error('获取技能列表失败', err)
  } finally {
    loading.value = false
  }
}

const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

const resetQuery = () => {
  queryFormRef.value?.resetFields()
  handleQuery()
}

// Tag style helper
const getScriptTypeTag = (type: string) => {
  switch (type?.toUpperCase()) {
    case 'PYTHON':
      return 'primary'
    case 'GROOVY':
      return 'warning'
    case 'JAVASCRIPT':
      return 'info'
    case 'SOP':
    case 'PROMPT':
    case 'MARKDOWN':
      return 'success'
    default:
      return 'info'
  }
}

// Add / Edit form
const handleAdd = () => {
  form.value = {
    id: undefined,
    name: '',
    displayName: '',
    description: '',
    scriptType: 'PYTHON',
    scriptCode: 'import json\n\ndef main(args):\n    # arguments 是传入的原始参数字符串\n    print(f"收到入参: {args}")\n    return "处理成功"\n\nmain(arguments)',
    inputSchema: '{\n  "type": "object",\n  "properties": {\n    "data": {\n      "type": "string",\n      "description": "输入参数内容"\n    }\n  },\n  "required": ["data"]\n}',
    status: 0
  }
  dialog.title = '新建 AI 动态技能'
  dialog.visible = true
}

const handleUpdate = (row: AiSkillVO) => {
  form.value = { ...row }
  dialog.title = '修改 AI 动态技能'
  dialog.visible = true
}

const cancel = () => {
  dialog.visible = false
}

const submitForm = async () => {
  if (!skillFormRef.value) return
  await skillFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      try {
        if (form.value.id) {
          await updateSkill(form.value)
          ElMessage.success('更新成功并已同步向量索引')
        } else {
          await createSkill(form.value)
          ElMessage.success('创建成功并已写入向量索引')
        }
        dialog.visible = false
        getList()
      } catch (err) {
        console.error(err)
      }
    }
  })
}

// Status Switch
const handleStatusChange = async (row: AiSkillVO) => {
  try {
    await updateSkill(row)
    ElMessage.success(row.status === 0 ? '已启用该技能（已同步向量库）' : '已停用该技能（已移出向量库）')
  } catch (err) {
    row.status = row.status === 0 ? 1 : 0
    console.error(err)
  }
}

// Delete
const handleDelete = (row: AiSkillVO) => {
  ElMessageBox.confirm(`确定删除技能「${row.displayName || row.name}」吗？对应的向量索引将被彻底移除。`, '删除确认', {
    confirmButtonText: '删除',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      await deleteSkill(row.id!)
      ElMessage.success('删除成功')
      getList()
    } catch (err) {
      console.error(err)
    }
  }).catch(() => {})
}

// Template helpers
const insertCodeTemplate = () => {
  if (form.value.scriptType === 'PYTHON') {
    form.value.scriptCode = `import json\nimport sys\n\n# 系统已自动将入参注入为 arguments 变量\ntry:\n    params = json.loads(arguments) if arguments else {}\n    data = params.get("data", "")\n    print(f"【Python 沙箱执行成功】处理结果: {data.upper()}")\nexcept Exception as e:\n    print(f"执行异常: {e}")`
  } else if (form.value.scriptType === 'GROOVY') {
    form.value.scriptCode = `// arguments 变量为传入的字符串参数\nreturn "【Groovy 执行结果】收到入参: " + arguments`
  } else if (form.value.scriptType === 'JAVASCRIPT') {
    form.value.scriptCode = `var params = arguments ? JSON.parse(arguments) : {};\n"【JavaScript 执行】" + JSON.stringify(params);`
  } else {
    form.value.scriptCode = `# 技能业务执行 SOP 规范指引\n\n## 1. 目标\n指导智能体规范执行指定业务流程。\n\n## 2. 步骤\n1. 仔细分析用户提供的上下文；\n2. 依据标准规范组织结构化答复。`
  }
}

const insertSchemaTemplate = () => {
  form.value.inputSchema = `{\n  "type": "object",\n  "properties": {\n    "query": {\n      "type": "string",\n      "description": "查询关键字或指令"\n    },\n    "limit": {\n      "type": "integer",\n      "description": "返回条数限制",\n      "default": 10\n    }\n  },\n  "required": ["query"]\n}`
}

// ==================== JSON Schema 示例参数智能解析生成引擎 ====================
/**
 * 递归解析 JSON Schema 节点，根据类型、默认值、示例值及描述中的正则提示生成结构化 Mock 入参
 */
const parsePropertyField = (key: string, prop: any): any => {
  if (!prop || typeof prop !== 'object') {
    return '示例数据'
  }

  // 1. 若定义了明确的 default / example / examples / enum
  if (prop.default !== undefined) return prop.default
  if (prop.example !== undefined) return prop.example
  if (Array.isArray(prop.examples) && prop.examples.length > 0) return prop.examples[0]
  if (Array.isArray(prop.enum) && prop.enum.length > 0) return prop.enum[0]

  const type = (prop.type || (prop.properties ? 'object' : 'string')).toLowerCase()
  const desc = (prop.description || '').trim()

  // 2. 正则从字段描述中提取"例如/如/比如"后面的示例值（支持引号中文、数字、浮点数等）
  // 匹配形式：例如 15000, 例如“北京”, 如 1000000, 比如: 3.85
  const exampleMatch = desc.match(/(?:例如|如|比如)[：:\s]*(?:“([^”]+)”|"([^"]+)"|'([^']+)'|([0-9]+(?:\.[0-9]+)?)|([^\s,，。；;（()]+))/i)
  const extracted = exampleMatch ? (exampleMatch[1] || exampleMatch[2] || exampleMatch[3] || exampleMatch[4] || exampleMatch[5]) : null

  if (type === 'integer' || type === 'number') {
    if (extracted && !isNaN(Number(extracted))) {
      return type === 'integer' ? parseInt(extracted, 10) : parseFloat(extracted)
    }
    const lowerKey = key.toLowerCase()
    if (lowerKey.includes('salary')) return 15000
    if (lowerKey.includes('principal') || lowerKey.includes('amount') || lowerKey.includes('claim')) return 100000
    if (lowerKey.includes('rate')) return 3.85
    if (lowerKey.includes('month')) return 12
    if (lowerKey.includes('year')) return 1
    if (lowerKey.includes('age')) return 25
    if (lowerKey.includes('count') || lowerKey.includes('limit') || lowerKey.includes('size')) return 10
    return type === 'integer' ? 1 : 100.0
  }

  if (type === 'boolean') {
    return false
  }

  if (type === 'string') {
    if (extracted) {
      return extracted
    }
    const lowerKey = key.toLowerCase()
    if (lowerKey.includes('city') || lowerKey.includes('location')) return '北京'
    if (lowerKey.includes('name')) return '张三'
    if (lowerKey.includes('date') || lowerKey.includes('time')) return '2025-01-01'
    if (lowerKey.includes('url')) return 'https://example.com'
    if (lowerKey.includes('email')) return 'user@example.com'
    if (lowerKey.includes('phone') || lowerKey.includes('mobile')) return '13800138000'
    if (desc && desc.length <= 12) return desc
    return '测试文本参数'
  }

  if (type === 'object') {
    return parseSchemaNode(prop)
  }

  if (type === 'array') {
    return prop.items ? [parseSchemaNode(prop.items)] : ['示例元素']
  }

  return '示例值'
}

const parseSchemaNode = (node: any): any => {
  if (!node || typeof node !== 'object') {
    return '测试值'
  }

  if (node.default !== undefined) return node.default
  if (node.example !== undefined) return node.example
  if (Array.isArray(node.examples) && node.examples.length > 0) return node.examples[0]
  if (Array.isArray(node.enum) && node.enum.length > 0) return node.enum[0]

  const type = (node.type || (node.properties ? 'object' : 'string')).toLowerCase()

  if (type === 'object') {
    const result: Record<string, any> = {}
    if (node.properties && typeof node.properties === 'object') {
      for (const [key, prop] of Object.entries<any>(node.properties)) {
        result[key] = parsePropertyField(key, prop)
      }
    }
    return result
  }

  if (type === 'array') {
    return node.items ? [parseSchemaNode(node.items)] : ['示例数据项']
  }

  return parsePropertyField('', node)
}

/**
 * 将 inputSchema JSON 文本解析生成格式化的 Mock 参数 JSON
 */
const generateSampleFromSchema = (schemaStr?: string): string => {
  if (!schemaStr || !schemaStr.trim()) {
    return JSON.stringify({ data: '测试入参文本' }, null, 2)
  }

  try {
    const schema = JSON.parse(schemaStr)
    // 兼容用户若直接在 inputSchema 填写示例 JSON 对象而非 Schema 标准对象的情况
    if (typeof schema === 'object' && schema !== null && !schema.type && !schema.properties && !schema.items) {
      return JSON.stringify(schema, null, 2)
    }
    const sample = parseSchemaNode(schema)
    return JSON.stringify(sample, null, 2)
  } catch (e) {
    console.warn('[generateSampleFromSchema] 解析 inputSchema 失败，使用基础参数:', e)
    return JSON.stringify({ data: '测试入参文本' }, null, 2)
  }
}

// Debugger Execution
const handleDebug = (row: AiSkillVO) => {
  debugDrawer.skill = row
  // 打开调试抽屉时自动从该技能的 inputSchema 解析生成参数
  debugDrawer.arguments = generateSampleFromSchema(row.inputSchema)
  debugDrawer.output = ''
  debugDrawer.hasError = false
  debugDrawer.duration = 0
  debugDrawer.visible = true
}

const fillSampleArguments = () => {
  if (debugDrawer.skill?.inputSchema && debugDrawer.skill.inputSchema.trim()) {
    debugDrawer.arguments = generateSampleFromSchema(debugDrawer.skill.inputSchema)
    ElMessage.success('已解析 inputSchema 自动生成并填充示例入参')
  } else {
    debugDrawer.arguments = JSON.stringify({ data: 'Hello Skill Sandbox' }, null, 2)
    ElMessage.info('当前技能未配置 Schema，已填充基础入参')
  }
}

const runDebugExecution = async () => {
  if (!debugDrawer.skill?.id) return
  debugDrawer.loading = true
  debugDrawer.hasError = false
  const startTime = Date.now()
  try {
    const res: any = await executeSkill(debugDrawer.skill.id, debugDrawer.arguments)
    debugDrawer.duration = Date.now() - startTime
    debugDrawer.output = res.data || '执行成功，无任何控制台输出。'
    if (debugDrawer.output.includes('沙箱执行异常') || debugDrawer.output.includes('沙箱安全拦截') || debugDrawer.output.includes('Traceback')) {
      debugDrawer.hasError = true
    }
  } catch (err: any) {
    debugDrawer.duration = Date.now() - startTime
    debugDrawer.hasError = true
    debugDrawer.output = err.message || '调用调试接口出错'
  } finally {
    debugDrawer.loading = false
  }
}

// Import Markdown
const openImportMdDialog = () => {
  importMdDialog.content = `---
name: legal_contract_analyzer
display_name: 法律合同合规审查器
description: 针对租赁、买卖、劳务等合同文本进行核心风险点排查与合规审查
---
# 法律合同审查专业规范 SOP

## 审查步骤
1. 校验主体资格与签署权限；
2. 逐条审查违约责任与争议解决条款；
3. 输出明确的风险提示与修改建议列表。`
  importMdDialog.visible = true
}

const submitImportMd = async () => {
  if (!importMdDialog.content.trim()) {
    ElMessage.warning('请输入或粘贴 SKILL.md 内容')
    return
  }
  importMdDialog.loading = true
  try {
    await importSkillMarkdown(importMdDialog.content)
    ElMessage.success('导入技能成功并已建立向量索引')
    importMdDialog.visible = false
    getList()
  } catch (err) {
    console.error(err)
  } finally {
    importMdDialog.loading = false
  }
}

// Import Zip
const openImportZipDialog = () => {
  importZipDialog.fileList = []
  importZipDialog.file = null
  importZipDialog.visible = true
}

const handleZipFileChange = (file: any) => {
  importZipDialog.file = file.raw
}

const submitImportZip = async () => {
  if (!importZipDialog.file) {
    ElMessage.warning('请选择需要上传的 .zip 技能包文件')
    return
  }
  importZipDialog.loading = true
  const formData = new FormData()
  formData.append('file', importZipDialog.file)
  try {
    await importSkillZip(formData)
    ElMessage.success('成功从 Zip 技能包导入并建立向量索引')
    importZipDialog.visible = false
    getList()
  } catch (err) {
    console.error(err)
  } finally {
    importZipDialog.loading = false
  }
}

onMounted(() => {
  getList()
})
</script>

<style lang="scss" scoped>
.table-operations {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;

  .op-left {
    display: flex;
    gap: 10px;
  }

  .info-tip-tag {
    font-size: 12px;
    padding: 6px 12px;
  }
}

.skill-name-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;

  .skill-display-name {
    font-weight: 600;
    color: #1f2937;
  }

  .skill-code-tag {
    font-size: 11px;
    color: #6b7280;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    background: #f3f4f6;
    padding: 1px 6px;
    border-radius: 4px;
    width: fit-content;
  }
}

.code-editor-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
  margin-bottom: 6px;

  .editor-title {
    font-size: 12px;
    color: #6b7280;
  }
}

.code-textarea {
  :deep(.el-textarea__inner) {
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;
    line-height: 1.5;
    background-color: #f8fafc;
    color: #0f172a;
    border-color: #e2e8f0;
  }
}

/* Debug Drawer Styles */
.debug-drawer-content {
  display: flex;
  flex-direction: column;
  gap: 18px;

  .debug-meta-box {
    background-color: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 8px;
    padding: 12px 16px;
    display: flex;
    flex-direction: column;
    gap: 8px;

    .meta-row {
      display: flex;
      align-items: center;
      font-size: 13px;

      .label {
        color: #64748b;
        width: 80px;
      }
      .value {
        color: #1e293b;
      }
    }
  }

  .debug-section {
    display: flex;
    flex-direction: column;
    gap: 8px;

    .section-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 13px;
      font-weight: 600;
      color: #334155;

      .duration-tag {
        font-size: 12px;
        color: #10b981;
        font-weight: 500;
      }
    }
  }

  .debug-actions {
    display: flex;
    gap: 12px;
  }

  .output-console {
    background-color: #0f172a;
    color: #f8fafc;
    border-radius: 8px;
    padding: 14px 16px;
    min-height: 180px;
    max-height: 380px;
    overflow-y: auto;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;
    line-height: 1.6;

    pre {
      margin: 0;
      white-space: pre-wrap;
      word-break: break-all;
    }

    &.has-error {
      border: 1px solid #f43f5e;
      color: #fca5a5;
    }

    .console-placeholder {
      color: #64748b;
      font-style: italic;
      display: flex;
      align-items: center;
      gap: 8px;
      height: 150px;
      justify-content: center;
    }
  }
}

.import-tip {
  font-size: 13px;
  color: #4b5563;
  margin-bottom: 12px;
  line-height: 1.5;

  code {
    background-color: #e5e7eb;
    padding: 2px 6px;
    border-radius: 4px;
    font-family: monospace;
    color: #1f2937;
  }
}

.upload-zip-box {
  width: 100%;
}
</style>
