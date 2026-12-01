<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="execQueryParams" ref="execQueryFormRef">
        <el-form-item label="会话编码" prop="code">
          <el-input v-model="execQueryParams.code" placeholder="请输入会话编码" clearable @keyup.enter="handleExecQuery" />
        </el-form-item>
        <el-form-item label="执行状态" prop="status">
          <el-select v-model="execQueryParams.status" placeholder="选择状态" clearable style="width: 140px">
            <el-option label="运行中" :value="0" />
            <el-option label="人工审核(挂起)" :value="1" />
            <el-option label="结束" :value="2" />
            <el-option label="失败" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleExecQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetExecQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- Table grid -->
    <div class="table-card">
      <el-table v-loading="execLoading" :data="executionList" border style="width: 100%">
        <el-table-column label="实例 ID" align="center" prop="id" width="80" />
        <el-table-column label="唯一编码" align="center" prop="code" width="220" />
        <el-table-column label="当前停留节点" align="center" prop="currentNodeCode" width="160">
          <template #default="scope">
            <el-tag type="info" effect="plain">{{ scope.row.currentNodeCode || '未启动' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="150">
          <template #default="scope">
            <el-tag v-if="scope.row.status === 0" type="primary">运行中</el-tag>
            <el-tag v-else-if="scope.row.status === 1" type="warning" effect="dark">人工审核(挂起)</el-tag>
            <el-tag v-else-if="scope.row.status === 2" type="success">执行成功</el-tag>
            <el-tag v-else-if="scope.row.status === 3" type="danger">执行失败</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发起时间" align="center" prop="createTime" width="180" />
        <el-table-column label="操作" align="center">
          <template #default="scope">
            <el-button link type="primary" icon="VideoPlay" @click="handleViewExecution(scope.row)">状态遥测与轨迹</el-button>
            <el-button
              v-if="scope.row.status === 0"
              link
              type="success"
              icon="CaretRight"
              @click="handleStepExecution(scope.row)"
            >
              单步推进
            </el-button>
            <el-button
              v-else-if="scope.row.status === 1"
              link
              type="warning"
              icon="Check"
              @click="handleStepExecution(scope.row)"
            >
              审批通过并唤醒
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
          v-model:current-page="execQueryParams.pageNo"
          v-model:page-size="execQueryParams.pageSize"
          :page-sizes="[10, 20, 30, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          :total="execTotal"
          @size-change="getExecList"
          @current-change="getExecList"
        />
      </div>
    </div>

    <!-- =====================================================================
         Dialog C: Execution Monitor & Telemetry Drawer
         ===================================================================== -->
    <el-drawer
      title="工作流实例运行期状态遥测"
      v-model="monitor.visible"
      size="50%"
      direction="rtl"
      destroy-on-close
    >
      <div v-if="monitor.execution" class="monitor-container">
        <!-- Base info -->
        <div class="monitor-card">
          <div class="monitor-card-header">
            <div class="monitor-card-title">实例基础元数据</div>
            <div class="monitor-actions">
              <el-button
                v-if="monitor.execution.status === 0"
                type="success"
                size="small"
                :loading="monitor.stepping"
                @click="handleStepExecution(monitor.execution)"
              >
                单步推进节点
              </el-button>
              <el-button
                v-else-if="monitor.execution.status === 1"
                type="warning"
                size="small"
                :loading="monitor.stepping"
                @click="handleStepExecution(monitor.execution)"
              >
                人工审批通过并唤醒执行
              </el-button>
            </div>
          </div>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="会话编码">{{ monitor.execution.code }}</el-descriptions-item>
            <el-descriptions-item label="发起时间">{{ monitor.execution.createTime }}</el-descriptions-item>
            <el-descriptions-item label="当前停留节点">
              <el-tag type="danger" effect="dark">{{ monitor.execution.currentNodeCode || '已结束' }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="运行状态">
              <el-tag v-if="monitor.execution.status === 0" type="primary">运行中</el-tag>
              <el-tag v-else-if="monitor.execution.status === 1" type="warning">人工审核(挂起)</el-tag>
              <el-tag v-else-if="monitor.execution.status === 2" type="success">运行完成</el-tag>
              <el-tag v-else-if="monitor.execution.status === 3" type="danger">运行失败</el-tag>
            </el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- Checkpoints Timeline -->
        <div class="monitor-card">
          <div class="monitor-card-title">时间旅行检查点流（Time-Travel Trace Logs）</div>
          <el-timeline v-if="monitor.checkpoints && monitor.checkpoints.length > 0">
            <el-timeline-item
              v-for="cp in monitor.checkpoints"
              :key="cp.id"
              :timestamp="cp.createTime"
              type="primary"
              hollow
            >
              <h4>流转至节点: <el-tag size="small">{{ cp.nodeCode }}</el-tag></h4>
              <p class="creator-desc">步骤执行完毕，记录快照由 <strong>{{ cp.creator || 'SYSTEM_ENGINE' }}</strong> 写入。</p>
              
              <!-- State Data JSON Accordion -->
              <el-collapse>
                <el-collapse-item title="查看该步骤 State 状态机快照数据" :name="cp.id">
                  <pre class="json-code-block">{{ formatJson(cp.stateSnapshot) }}</pre>
                </el-collapse-item>
              </el-collapse>
            </el-timeline-item>
          </el-timeline>
          <div v-else class="no-checkpoints">暂无生成的状态检查点。</div>
        </div>

        <!-- Global State Live Data -->
        <div class="monitor-card">
          <div class="monitor-card-title">最新 Live State 运行时上下文 JSON 数据</div>
          <pre class="json-code-block live-state">{{ formatJson(monitor.execution.stateData) }}</pre>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getExecutionPage, getCheckpointList, stepGraphExecution } from '@/api/graph'

// Loading states
const execLoading = ref(false)

// Lists
const executionList = ref([])

// Pagination
const execTotal = ref(0)

// Query parameters
const execQueryFormRef = ref()

const execQueryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  code: '',
  status: undefined
})

const monitor = reactive<any>({
  visible: false,
  stepping: false,
  execution: null,
  checkpoints: []
})

// Execution Monitoring & Telemetry
const getExecList = async () => {
  execLoading.value = true
  try {
    const res = await getExecutionPage(execQueryParams) as any
    executionList.value = res.data.list || []
    execTotal.value = res.data.total || 0
  } catch (error) {
    console.error(error)
  } finally {
    execLoading.value = false
  }
}

const handleExecQuery = () => {
  execQueryParams.pageNo = 1
  getExecList()
}

const resetExecQuery = () => {
  if (execQueryFormRef.value) {
    execQueryFormRef.value.resetFields()
  }
  handleExecQuery()
}

const handleViewExecution = async (row: any) => {
  monitor.execution = row
  monitor.checkpoints = []
  
  try {
    const res = await getCheckpointList(row.id) as any
    monitor.checkpoints = res.data || []
  } catch (error) {
    console.error('加载运行快照失败', error)
  }
  
  monitor.visible = true
}

const handleStepExecution = async (row: any) => {
  monitor.stepping = true
  try {
    const res = await stepGraphExecution(row.id) as any
    ElMessage.success('节点推进成功！')
    if (res.data) {
      monitor.execution = res.data
    }
    await getExecList()
    if (monitor.visible && monitor.execution?.id === row.id) {
      const cpRes = await getCheckpointList(row.id) as any
      monitor.checkpoints = cpRes.data || []
    }
  } catch (error) {
    console.error('单步推进工作流失败', error)
  } finally {
    monitor.stepping = false
  }
}

const formatJson = (val: string) => {
  if (!val) return '{}'
  try {
    return JSON.stringify(JSON.parse(val), null, 2)
  } catch (e) {
    return val
  }
}

onMounted(() => {
  getExecList()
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

.pagination-container {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}

/* Telemetry styling */
.monitor-container {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 10px;
}

.monitor-card {
  background-color: #ffffff;
  border-radius: 12px;
  border: 1px solid #e5e5ea;
  padding: 16px;
}

.monitor-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.monitor-card-header .monitor-card-title {
  margin-bottom: 0;
}

.monitor-card-title {
  font-size: 14px;
  font-weight: 600;
  color: #1d1d1f;
  margin-bottom: 12px;
}

.json-code-block {
  background-color: #1c1c1e;
  color: #30d158;
  padding: 12px;
  border-radius: 8px;
  font-family: monospace;
  font-size: 11px;
  overflow-x: auto;
  max-height: 250px;
  margin: 0;
}

.live-state {
  max-height: 500px;
}

.creator-desc {
  font-size: 11px;
  color: #8e8e93;
  margin-top: 4px;
  margin-bottom: 8px;
}

.no-checkpoints {
  color: #8e8e93;
  font-size: 13px;
  text-align: center;
  padding: 20px;
}
</style>
