<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="模版标识" prop="code">
          <el-input v-model="queryParams.code" placeholder="请输入唯一编码" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="工作流名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入工作流名称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="请选择状态" clearable style="width: 140px">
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
        <el-button type="primary" icon="Plus" @click="handleAdd">创建工作流</el-button>
      </div>

      <el-table v-loading="loading" :data="templateList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="唯一编码" align="center" prop="code" width="220" />
        <el-table-column label="工作流名称" align="left" prop="name" width="260" />
        <el-table-column label="描述" align="left" prop="description" />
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
        <el-table-column label="操作" align="center" width="340">
          <template #default="scope">
            <el-button link type="success" icon="VideoPlay" @click="handleOpenTrigger(scope.row)">触发运行</el-button>
            <el-button link type="primary" icon="Connection" @click="handleDesign(scope.row)">画布设计</el-button>
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)">编辑</el-button>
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

    <!-- =====================================================================
         Dialog A: Create or Update Template
         ===================================================================== -->
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="600px" append-to-body>
      <el-form ref="templateFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="模版标识" prop="code">
          <el-input v-model="form.code" placeholder="如: contract_review_graph" :disabled="form.id !== undefined" />
          <div class="input-tip">有环流在引擎中的唯一 logic Code，创建后不可修改。</div>
        </el-form-item>
        <el-form-item label="工作流名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入工作流名称" />
        </el-form-item>
        <el-form-item label="工作流描述" prop="description">
          <el-input v-model="form.description" type="textarea" placeholder="描述工作流的功能和拓扑脉络" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">启用</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="dialog.visible = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- =====================================================================
         Dialog B: Canvas Design Drawer (工作流节点+连线画布设计)
         ===================================================================== -->
    <el-drawer
      title="工作流拓扑画布设计"
      v-model="designer.visible"
      size="85%"
      direction="rtl"
      destroy-on-close
    >
      <template #default>
        <div class="canvas-designer-container">
          <div class="designer-split">
            <!-- Left Config Forms -->
            <div class="designer-forms-pane">
              <el-tabs v-model="designer.activePaneTab">
                <!-- 1. Nodes Editor -->
                <el-tab-pane label="节点编排 (Nodes)" name="nodes">
                  <div class="pane-header">
                    <el-button type="primary" size="small" icon="Plus" @click="addDesignerNode">添加节点</el-button>
                  </div>
                  <el-table :data="designer.nodes" border size="small" style="width: 100%">
                    <el-table-column label="节点 Code" width="130">
                      <template #default="scope">
                        <el-input v-model="scope.row.nodeCode" placeholder="如: draft_node" size="small" />
                      </template>
                    </el-table-column>
                    <el-table-column label="显示名称" width="130">
                      <template #default="scope">
                        <el-input v-model="scope.row.name" placeholder="起草智能体" size="small" />
                      </template>
                    </el-table-column>
                    <el-table-column label="节点类型" width="120">
                      <template #default="scope">
                        <el-select v-model="scope.row.type" size="small" style="width: 100%">
                          <el-option label="智能体" value="AGENT" />
                          <el-option label="工具调用" value="TOOL" />
                          <el-option label="物理代码" value="CODE" />
                          <el-option label="路由决策器" value="ROUTER" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="绑定角色 (AGENT)">
                      <template #default="scope">
                        <el-select
                          v-model="scope.row.roleId"
                          placeholder="选择智能体角色"
                          size="small"
                          clearable
                          :disabled="scope.row.type !== 'AGENT'"
                          style="width: 100%"
                        >
                          <el-option v-for="r in roleList" :key="r.id" :label="r.name" :value="r.id" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="私有变量配置 (JSON)" width="150">
                      <template #default="scope">
                        <el-input v-model="scope.row.configData" placeholder="{}" size="small" />
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="70" align="center">
                      <template #default="scope">
                        <el-button type="danger" icon="Delete" circle size="small" @click="removeDesignerNode(scope.$index)" />
                      </template>
                    </el-table-column>
                  </el-table>
                </el-tab-pane>

                <!-- 2. Edges Editor -->
                <el-tab-pane label="连线路由 (Edges)" name="edges">
                  <div class="pane-header">
                    <el-button type="primary" size="small" icon="Plus" @click="addDesignerEdge">添加连线</el-button>
                  </div>
                  <el-table :data="designer.edges" border size="small" style="width: 100%">
                    <el-table-column label="起始节点 (From)">
                      <template #default="scope">
                        <el-select v-model="scope.row.fromNodeCode" placeholder="请选择" size="small" style="width: 100%">
                          <el-option v-for="node in designer.nodes" :key="node.nodeCode" :label="node.name + ' (' + node.nodeCode + ')'" :value="node.nodeCode" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="指向节点 (To)">
                      <template #default="scope">
                        <el-select v-model="scope.row.toNodeCode" placeholder="请选择" size="small" style="width: 100%">
                          <el-option v-for="node in designer.nodes" :key="node.nodeCode" :label="node.name + ' (' + node.nodeCode + ')'" :value="node.nodeCode" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="连线类型" width="130">
                      <template #default="scope">
                        <el-select v-model="scope.row.conditionType" placeholder="连线类型" size="small" style="width: 100%">
                          <el-option label="默认连线" value="DEFAULT" />
                          <el-option label="条件路由" value="CONDITIONAL" />
                        </el-select>
                      </template>
                    </el-table-column>
                    <el-table-column label="条件表达式 (SpEL)">
                      <template #default="scope">
                        <el-input v-model="scope.row.conditionExpression" placeholder="#state.riskCount > 0" size="small" :disabled="scope.row.conditionType !== 'CONDITIONAL'" />
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="70" align="center">
                      <template #default="scope">
                        <el-button type="danger" icon="Delete" circle size="small" @click="removeDesignerEdge(scope.$index)" />
                      </template>
                    </el-table-column>
                  </el-table>
                </el-tab-pane>
              </el-tabs>
            </div>

            <!-- Right Visual Flowchart Preview -->
            <div class="designer-visual-pane">
              <div class="visual-header">工作流预览拓扑图</div>
              <div class="nodes-flow-container">
                <div class="flow-item start-node">
                  <el-icon><VideoPlay /></el-icon>
                  <span>Start</span>
                </div>

                <div v-for="node in designer.nodes" :key="node.nodeCode" class="flow-connector-group">
                  <div class="flow-arrow">➔</div>
                  <div :class="['flow-item', 'node-' + node.type.toLowerCase()]">
                    <span class="node-tag">{{ node.type }}</span>
                    <span class="node-title">{{ node.name || '未命名' }}</span>
                    <span class="node-sub">Code: {{ node.nodeCode }}</span>
                  </div>
                </div>

                <div class="flow-connector-group">
                  <div class="flow-arrow">➔</div>
                  <div class="flow-item end-node">
                    <el-icon><CircleClose /></el-icon>
                    <span>End</span>
                  </div>
                </div>
              </div>

              <!-- Logic Map Table Info -->
              <div class="visual-routes-summary">
                <div class="summary-title">路由映射快报</div>
                <div v-for="(e, idx) in designer.edges" :key="idx" class="route-line">
                  <el-tag size="small" type="info">{{ e.fromNodeCode }}</el-tag>
                  <span class="arrow">━━━━►</span>
                  <el-tag size="small" type="success">{{ e.toNodeCode }}</el-tag>
                  <span v-if="e.conditionType === 'CONDITIONAL'" class="expr">条件: <code>{{ e.conditionExpression }}</code></span>
                  <span v-else class="expr-default">默认直达</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>
      <template #footer>
        <div style="flex: auto">
          <el-button type="primary" icon="DocumentChecked" @click="saveCanvasDetails">保存画布设计</el-button>
          <el-button @click="designer.visible = false">取消关闭</el-button>
        </div>
      </template>
    </el-drawer>

    <!-- =====================================================================
         Dialog C: Trigger Workflow Execution (触发工作流运行)
         ===================================================================== -->
    <el-dialog title="触发工作流实例运行" v-model="triggerDialog.visible" width="560px" append-to-body>
      <el-form label-width="120px">
        <el-form-item label="目标工作流">
          <el-tag type="primary">{{ triggerDialog.graphName }} ({{ triggerDialog.graphCode }})</el-tag>
        </el-form-item>
        <el-form-item label="运行模式">
          <el-radio-group v-model="triggerDialog.autoRun">
            <el-radio :value="true">自动推进（直至结束或人工挂起）</el-radio>
            <el-radio :value="false">单步调试（仅初始化停留在首节点）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="初始工作区参数">
          <el-input
            v-model="triggerDialog.inputsJson"
            type="textarea"
            :rows="5"
            placeholder='{"query": "请起草并审查一份技术服务合同"}'
          />
          <div class="input-tip">请输入合法 JSON 格式，将作为共享工作区（State）的初始键值注入。</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="triggerDialog.loading" @click="submitTrigger">立即启动</el-button>
          <el-button @click="triggerDialog.visible = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import {
  getGraphTemplatePage,
  createGraphTemplate,
  updateGraphTemplate,
  deleteGraphTemplate,
  getGraphDetail,
  saveGraphDetails,
  triggerGraphExecution
} from '@/api/graph'
import { getChatRolePage } from '@/api/role'
import { ElMessage, ElMessageBox } from 'element-plus'
import { VideoPlay, CircleClose } from '@element-plus/icons-vue'

// Loading states
const loading = ref(false)

// Lists
const templateList = ref([])
const roleList = ref<any[]>([])

// Pagination
const total = ref(0)

// Query parameters
const queryFormRef = ref()
const templateFormRef = ref()

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  code: '',
  name: '',
  status: undefined
})

// Dialog & Drawer data
const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<any>({})

const rules = {
  code: [{ required: true, message: '工作流唯一标识不能为空', trigger: 'blur' }],
  name: [{ required: true, message: '工作流名称不能为空', trigger: 'blur' }],
  status: [{ required: true, message: '状态不能为空', trigger: 'blur' }]
}

const designer = reactive<any>({
  visible: false,
  graphId: null,
  activePaneTab: 'nodes',
  nodes: [],
  edges: []
})

const triggerDialog = reactive({
  visible: false,
  loading: false,
  graphId: 0,
  graphName: '',
  graphCode: '',
  autoRun: true,
  inputsJson: '{\n  "query": "请起草并审查一份技术服务合同"\n}'
})

// Load roles for AGENT node select
const loadRoles = async () => {
  try {
    const res = await getChatRolePage({ pageNo: 1, pageSize: 100 }) as any
    roleList.value = res.data.list || []
  } catch (error) {
    console.error('加载角色列表失败', error)
  }
}

// CRUD templates
const getList = async () => {
  loading.value = true
  try {
    const res = await getGraphTemplatePage(queryParams) as any
    templateList.value = res.data.list || []
    total.value = res.data.total || 0
  } catch (error) {
    console.error(error)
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
  handleQuery()
}

const resetForm = () => {
  form.value = {
    id: undefined,
    code: '',
    name: '',
    description: '',
    status: 0
  }
  if (templateFormRef.value) {
    templateFormRef.value.resetFields()
  }
}

const handleAdd = () => {
  resetForm()
  dialog.title = '创建智能体有环工作流'
  dialog.visible = true
}

const handleUpdate = (row: any) => {
  resetForm()
  form.value = { ...row }
  dialog.title = '编辑工作流元数据'
  dialog.visible = true
}

const handleStatusChange = async (row: any) => {
  try {
    await updateGraphTemplate({
      id: row.id,
      code: row.code,
      name: row.name,
      description: row.description,
      status: row.status
    })
    ElMessage.success('状态修改成功')
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0
  }
}

const submitForm = () => {
  templateFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      if (form.value.id !== undefined) {
        await updateGraphTemplate(form.value)
        ElMessage.success('修改成功')
      } else {
        await createGraphTemplate(form.value)
        ElMessage.success('创建成功')
      }
      dialog.visible = false
      getList()
    }
  })
}

const handleDelete = (row: any) => {
  ElMessageBox.confirm('是否确认删除工作流 "' + row.name + '" 及其所属所有节点连线？', '删除提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteGraphTemplate(row.id)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

// Canvas configuration (Nodes & Edges)
const handleDesign = async (row: any) => {
  designer.graphId = row.id
  designer.nodes = []
  designer.edges = []
  designer.activePaneTab = 'nodes'
  
  try {
    const res = await getGraphDetail(row.id) as any
    if (res.data) {
      designer.nodes = res.data.nodes || []
      designer.edges = res.data.edges || []
    }
  } catch (error) {
    console.error('加载画布配置失败', error)
  }
  
  designer.visible = true
}

const addDesignerNode = () => {
  designer.nodes.push({
    nodeCode: 'node_' + (designer.nodes.length + 1),
    name: '新建节点 ' + (designer.nodes.length + 1),
    type: 'AGENT',
    roleId: undefined,
    configData: '{}'
  })
}

const removeDesignerNode = (index: number) => {
  designer.nodes.splice(index, 1)
}

const addDesignerEdge = () => {
  designer.edges.push({
    fromNodeCode: '',
    toNodeCode: '',
    conditionType: 'DEFAULT',
    conditionExpression: ''
  })
}

const removeDesignerEdge = (index: number) => {
  designer.edges.splice(index, 1)
}

const saveCanvasDetails = async () => {
  // Validate basic code uniqueness
  const codes = designer.nodes.map((n: any) => n.nodeCode)
  const uniqueCodes = new Set(codes)
  if (codes.length !== uniqueCodes.size) {
    ElMessage.error('存在重复的节点唯一 Code，请检查！')
    return
  }

  // Validate edges connections
  for (const edge of designer.edges) {
    if (!edge.fromNodeCode || !edge.toNodeCode) {
      ElMessage.error('连线的起始节点或指向节点不能为空！')
      return
    }
  }

  try {
    await saveGraphDetails({
      graphId: designer.graphId,
      nodes: designer.nodes,
      edges: designer.edges
    })
    ElMessage.success('工作流画布配置保存成功！')
    designer.visible = false
  } catch (error) {
    console.error('保存画布错误', error)
  }
}

const handleOpenTrigger = (row: any) => {
  triggerDialog.graphId = row.id
  triggerDialog.graphName = row.name
  triggerDialog.graphCode = row.code
  triggerDialog.autoRun = true
  triggerDialog.inputsJson = '{\n  "query": "请起草并审查一份技术服务合同"\n}'
  triggerDialog.visible = true
}

const submitTrigger = async () => {
  let parsedInputs: Record<string, any> = {}
  if (triggerDialog.inputsJson && triggerDialog.inputsJson.trim()) {
    try {
      parsedInputs = JSON.parse(triggerDialog.inputsJson)
    } catch (e) {
      ElMessage.error('初始工作区参数不是合法的 JSON 格式，请检查！')
      return
    }
  }
  triggerDialog.loading = true
  try {
    const res = await triggerGraphExecution({
      graphId: triggerDialog.graphId,
      inputs: parsedInputs,
      autoRun: triggerDialog.autoRun
    }) as any
    ElMessage.success(`工作流触发成功！运行实例 ID: ${res.data}，可前往「状态监控」查看运行轨迹`)
    triggerDialog.visible = false
  } catch (error) {
    console.error('触发工作流失败', error)
  } finally {
    triggerDialog.loading = false
  }
}

onMounted(() => {
  getList()
  loadRoles()
})
</script>

<style scoped>
.search-card {
  background: #ffffff;
  padding: 18px 24px;
  border-radius: 12px;
  margin-bottom: 18px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.02);
}

.table-card {
  background: #ffffff;
  padding: 24px;
  border-radius: 16px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.03);
}

.table-operations {
  margin-bottom: 18px;
}

.pagination-container {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}

.input-tip {
  font-size: 12px;
  color: #8e8e93;
  line-height: 1.5;
  margin-top: 5px;
}

/* Canvas Designer Layout */
.canvas-designer-container {
  height: calc(100vh - 160px);
  display: flex;
  flex-direction: column;
}

.designer-split {
  flex: 1;
  display: flex;
  gap: 24px;
  height: 100%;
}

.designer-forms-pane {
  flex: 3;
  border-right: 1px solid #e5e5ea;
  padding-right: 20px;
  overflow-y: auto;
}

.designer-visual-pane {
  flex: 2;
  display: flex;
  flex-direction: column;
  background-color: #f5f5f7;
  border-radius: 12px;
  padding: 20px;
  overflow-y: auto;
  min-width: 320px;
}

.pane-header {
  margin-bottom: 12px;
  display: flex;
  justify-content: flex-end;
}

.visual-header {
  font-size: 14px;
  font-weight: 600;
  color: #1d1d1f;
  margin-bottom: 16px;
  border-bottom: 1px solid #e5e5ea;
  padding-bottom: 8px;
}

/* flowchart CSS preview */
.nodes-flow-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  margin-bottom: 30px;
}

.flow-item {
  width: 200px;
  padding: 12px;
  border-radius: 10px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4px 6px rgba(0, 0, 0, 0.05);
  font-size: 12px;
  font-weight: 500;
  border: 1px solid transparent;
}

.start-node {
  background-color: #e2f9e6;
  border-color: #34c759;
  color: #1d6a2f;
  width: 100px;
  flex-direction: row;
  gap: 6px;
}

.end-node {
  background-color: #fde8e8;
  border-color: #ff3b30;
  color: #8a1d1d;
  width: 100px;
  flex-direction: row;
  gap: 6px;
}

.node-agent {
  background-color: #e8f2ff;
  border-color: #007aff;
  color: #004085;
}

.node-tool {
  background-color: #f3e8ff;
  border-color: #9333ea;
  color: #581c87;
}

.node-code {
  background-color: #f2f2f7;
  border-color: #8e8e93;
  color: #3a3a3c;
}

.node-router {
  background-color: #fef5e7;
  border-color: #ff9500;
  color: #804b00;
}

.node-tag {
  font-size: 9px;
  font-weight: bold;
  opacity: 0.7;
  margin-bottom: 4px;
}

.node-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 2px;
}

.node-sub {
  font-size: 10px;
  opacity: 0.6;
}

.flow-connector-group {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.flow-arrow {
  color: #8e8e93;
  font-size: 16px;
  margin-bottom: 12px;
  transform: rotate(90deg);
}

.visual-routes-summary {
  background-color: #ffffff;
  border-radius: 8px;
  padding: 16px;
  border: 1px solid #e5e5ea;
}

.summary-title {
  font-size: 12px;
  font-weight: 600;
  color: #8e8e93;
  margin-bottom: 12px;
}

.route-line {
  font-size: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.route-line .arrow {
  color: #c7c7cc;
  font-size: 10px;
}

.route-line .expr {
  color: #ff9500;
  font-size: 11px;
}

.route-line .expr-default {
  color: #8e8e93;
  font-size: 11px;
  font-style: italic;
}
</style>
