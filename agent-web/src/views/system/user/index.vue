<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="用户账号" prop="username">
          <el-input v-model="queryParams.username" placeholder="请输入用户账号" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="用户昵称" prop="nickname">
          <el-input v-model="queryParams.nickname" placeholder="请输入用户昵称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="手机号码" prop="mobile">
          <el-input v-model="queryParams.mobile" placeholder="请输入手机号码" clearable @keyup.enter="handleQuery" />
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
        <el-button type="primary" icon="Plus" @click="handleAdd">新增用户</el-button>
      </div>

      <el-table v-loading="loading" :data="userList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="用户账号" align="center" prop="username" />
        <el-table-column label="用户昵称" align="center" prop="nickname" />
        <el-table-column label="手机号码" align="center" prop="mobile" />
        <el-table-column label="邮箱" align="center" prop="email" />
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
      <el-form ref="userFormRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="用户账号" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户账号" :disabled="form.id !== undefined" />
        </el-form-item>
        <el-form-item label="登录密码" prop="password" v-if="form.id === undefined">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" show-password />
        </el-form-item>
        <el-form-item label="用户昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="请输入用户昵称" />
        </el-form-item>
        <el-form-item label="手机号码" prop="mobile">
          <el-input v-model="form.mobile" placeholder="请输入手机号码" />
        </el-form-item>
        <el-form-item label="邮箱地址" prop="email">
          <el-input v-model="form.email" placeholder="请输入电子邮箱" />
        </el-form-item>
        <el-form-item label="性别" prop="sex">
          <el-radio-group v-model="form.sex">
            <el-radio :value="1">男</el-radio>
            <el-radio :value="2">女</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :value="0">正常</el-radio>
            <el-radio :value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" placeholder="请输入内容" />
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
import { getUserPage, createUser, updateUser, deleteUser } from '@/api/user'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const total = ref(0)
const userList = ref([])

const queryFormRef = ref()
const userFormRef = ref()

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  username: '',
  nickname: '',
  mobile: ''
})

const dialog = reactive({
  title: '',
  visible: false
})

const form = ref<any>({})

const rules = {
  username: [{ required: true, message: '用户账号不能为空', trigger: 'blur' }],
  password: [{ required: true, message: '登录密码不能为空', trigger: 'blur' }],
  nickname: [{ required: true, message: '用户昵称不能为空', trigger: 'blur' }]
}

const getList = async () => {
  loading.value = true
  try {
    const res = await getUserPage(queryParams) as any
    userList.value = res.data.list || []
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
    username: '',
    password: '',
    nickname: '',
    mobile: '',
    email: '',
    sex: 1,
    status: 0,
    remark: ''
  }
  if (userFormRef.value) {
    userFormRef.value.resetFields()
  }
}

const handleAdd = () => {
  resetForm()
  dialog.title = '添加用户'
  dialog.visible = true
}

const handleUpdate = (row: any) => {
  resetForm()
  form.value = { ...row }
  dialog.title = '修改用户'
  dialog.visible = true
}

const handleStatusChange = async (row: any) => {
  try {
    await updateUser({
      id: row.id,
      status: row.status
    })
    ElMessage.success('修改成功')
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0
  }
}

const submitForm = () => {
  userFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      if (form.value.id !== undefined) {
        await updateUser(form.value)
        ElMessage.success('修改成功')
      } else {
        await createUser(form.value)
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
  ElMessageBox.confirm('是否确认删除用户编号为 "' + row.id + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    await deleteUser(row.id)
    ElMessage.success('删除成功')
    getList()
  }).catch(() => {})
}

onMounted(() => {
  getList()
})
</script>
