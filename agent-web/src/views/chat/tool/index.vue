<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="工具名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入工具名称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="queryParams.status" placeholder="请选择状态" clearable style="width: 180px">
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
        <el-button type="primary" icon="Plus" @click="handleAdd">新增工具</el-button>
      </div>

      <el-table v-loading="loading" :data="toolList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="工具名称 (Bean 对应)" align="center" prop="name" width="220" />
        <el-table-column label="工具描述" align="left" prop="description" />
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
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="720px" class="spacious-dialog" append-to-body>
      <el-form ref="toolFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="工具名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入工具名称 (例如 weather_query)" />
          <div class="input-tip">对应 Spring Boot Bean 的名字，大模型会在 function call 时通过此名字调用。</div>
        </el-form-item>
        <el-form-item label="工具描述" prop="description">
          <el-input v-model="form.description" type="textarea" placeholder="详细描述该工具的作用与使用场景，供大模型识别何时调用" />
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
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { getToolPage, createTool, updateTool, deleteTool } from '@/api/tool'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const total = ref(0)
const toolList = ref([])

const queryFormRef = ref()
const toolFormRef = ref()

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  status: undefined
})

const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<any>({})

const rules = {
  name: [{ required: true, message: '工具名称不能为空', trigger: 'blur' }],
  description: [{ required: true, message: '工具描述不能为空', trigger: 'blur' }]
}

const getList = async () => {
  loading.value = true
  try {
    const res = await getToolPage(queryParams) as any
    toolList.value = res.data.list || []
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
  queryFormRef.value.resetFields()
  handleQuery()
}

const resetForm = () => {
  form.value = {
    id: undefined,
    name: '',
    description: '',
    status: 0
  }
  if (toolFormRef.value) {
    toolFormRef.value.resetFields()
  }
}

const handleAdd = () => {
  resetForm()
  dialog.title = '添加 AI 工具'
  dialog.visible = true
}

const handleUpdate = (row: any) => {
  resetForm()
  form.value = { ...row }
  dialog.title = '修改 AI 工具'
  dialog.visible = true
}

const handleStatusChange = async (row: any) => {
  try {
    await updateTool({
      id: row.id,
      name: row.name,
      description: row.description,
      status: row.status
    })
    ElMessage.success('修改成功')
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0
  }
}

const submitForm = () => {
  toolFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      if (form.value.id !== undefined) {
        await updateTool(form.value)
        ElMessage.success('修改成功')
      } else {
        await createTool(form.value)
        ElMessage.success('新增成功')
      }
      dialog.visible = false
      getList()
    }
  })
}

const cancel = () => {
  dialog.visible = false
}

const handleDelete = (row: any) => {
  ElMessageBox.confirm('是否确认删除工具编号为 "' + row.id + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteTool(row.id)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

onMounted(() => {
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
