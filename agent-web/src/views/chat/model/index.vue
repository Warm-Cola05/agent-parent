<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="模型名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入模型名称" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="模型标识" prop="model">
          <el-input v-model="queryParams.model" placeholder="请输入模型标识" clearable @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="模型平台" prop="platform">
          <el-select v-model="queryParams.platform" placeholder="请选择平台" clearable style="width: 180px">
            <el-option v-for="item in platforms" :key="item.platform" :label="item.name" :value="item.platform" />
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
        <el-button type="primary" icon="Plus" @click="handleAdd">新增模型</el-button>
      </div>

      <el-table v-loading="loading" :data="modelList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="模型名称" align="center" prop="name" />
        <el-table-column label="模型标识" align="center" prop="model" />
        <el-table-column label="模型平台" align="center" width="120">
          <template #default="scope">
            {{ getPlatformName(scope.row.platform) }}
          </template>
        </el-table-column>
        <el-table-column label="类型" align="center" width="120">
          <template #default="scope">
            <el-tag :type="scope.row.type === 1 ? 'primary' : scope.row.type === 5 ? 'success' : 'info'">
              {{ getModelTypeName(scope.row.type) }}
            </el-tag>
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
    <el-dialog :title="dialog.title" v-model="dialog.visible" width="800px" class="spacious-dialog" append-to-body>
      <el-form ref="modelFormRef" :model="form" :rules="rules" label-width="120px">
        <el-row :gutter="32">
          <el-col :span="12">
            <el-form-item label="模型名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入模型名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item prop="model">
              <template #label>
                <span>
                  模型标识
                  <el-tooltip
                    content="必须与对应平台官方文档中的模型 ID（例如: gpt-4o, deepseek-chat）完全一致，请勿随意填写，否则会导致 API 调用失败。"
                    placement="top"
                  >
                    <el-icon style="margin-left: 4px; vertical-align: middle; cursor: pointer; color: #909399"
                      ><QuestionFilled
                    /></el-icon>
                  </el-tooltip>
                </span>
              </template>
              <el-input v-model="form.model" placeholder="例如 gpt-4o" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="32">
          <el-col :span="12">
            <el-form-item label="模型平台" prop="platform">
              <el-select v-model="form.platform" placeholder="请选择平台" style="width: 100%">
                <el-option v-for="item in platforms" :key="item.platform" :label="item.name" :value="item.platform" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模型类型" prop="type">
              <el-select v-model="form.type" placeholder="请选择类型" style="width: 100%">
                <el-option v-for="item in modelTypes" :key="item.type" :label="item.name" :value="item.type" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="API 秘钥" prop="apikey">
          <el-input v-model="form.apikey" type="password" placeholder="请输入 API Key" show-password />
        </el-form-item>
        <el-row :gutter="32">
          <el-col :span="12">
            <el-form-item prop="maxTokens">
              <template #label>
                <span>
                  最大 Token
                  <el-tooltip content="单次请求允许模型生成的最大 Token 数量（限制单次回复的最大长度）。设置过小会导致回复截断，推荐设为 2048 或以上。" placement="top">
                    <el-icon style="margin-left: 4px; vertical-align: middle; cursor: pointer; color: #909399"><QuestionFilled /></el-icon>
                  </el-tooltip>
                </span>
              </template>
              <el-input-number v-model="form.maxTokens" :min="128" :max="1000000" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item prop="maxContexts">
              <template #label>
                <span>
                  最大 Message
                  <el-tooltip content="单次会话携带的历史消息最大条数。设置过小模型会忘记前文对话，设置过大会消耗大量输入 Token，增加 API 费用，推荐设为 10 ~ 20 条。" placement="top">
                    <el-icon style="margin-left: 4px; vertical-align: middle; cursor: pointer; color: #909399"><QuestionFilled /></el-icon>
                  </el-tooltip>
                </span>
              </template>
              <el-input-number v-model="form.maxContexts" :min="1" :max="100" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="32">
          <el-col :span="12">
            <el-form-item prop="temperature">
              <template #label>
                <span>
                  聊天温度
                  <el-tooltip placement="top">
                    <template #content>
                      <div style="line-height: 1.6; font-size: 13px">
                        <strong>温度值（Temperature）说明：</strong><br />
                        • <strong>0.0 ~ 0.3 (严谨精准)</strong>: 确定性高，适合法条分析、逻辑推理、代码生成等。<br />
                        • <strong>0.4 ~ 0.8 (平衡推荐)</strong>: 兼顾逻辑与创意，适合常规对话、摘要生成等。<br />
                        • <strong>0.9 ~ 1.3 (创意发散)</strong>: 答案更多样，适合文案策划、故事创作和头脑风暴。<br />
                        • <strong>1.4 ~ 2.0 (高度随机)</strong>: 极易胡言乱语，慎重选择。
                      </div>
                    </template>
                    <el-icon style="margin-left: 4px; vertical-align: middle; cursor: pointer; color: #909399"
                      ><QuestionFilled
                    /></el-icon>
                  </el-tooltip>
                </span>
              </template>
              <el-input-number
                v-model="form.temperature"
                :min="0"
                :max="2"
                :step="0.1"
                :precision="1"
                style="width: 100%"
              />
              <div
                class="input-tip"
                :style="{
                  marginTop: '6px',
                  fontSize: '12px',
                  color: temperatureMode.color,
                  fontWeight: '600',
                  transition: 'color 0.2s ease',
                }"
              >
                {{ temperatureMode.text }}
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="排序" prop="sort">
              <el-input-number v-model="form.sort" :min="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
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
import { ref, reactive, onMounted, computed } from 'vue';
import { getModelPage, createModel, updateModel, deleteModel, getModelMetadata } from '@/api/model';
import { ElMessage, ElMessageBox } from 'element-plus';

const loading = ref(false);
const total = ref(0);
const modelList = ref([]);
const platforms = ref<any[]>([]);
const modelTypes = ref<any[]>([]);

const queryFormRef = ref();
const modelFormRef = ref();

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  model: '',
  platform: '',
});

const dialog = reactive({
  title: '',
  visible: false,
});

const form = ref<any>({});

const temperatureMode = computed(() => {
  const t = form.value.temperature;
  if (t === undefined || t === null) {
    return { text: '未设置温度 (默认 0.7)', color: '#909399' };
  }
  if (t <= 0.3) {
    return { text: `严谨精准模式 (${t.toFixed(1)}) - 适合法条分析、逻辑推理`, color: '#409eff' };
  } else if (t <= 0.8) {
    return { text: `平衡推荐模式 (${t.toFixed(1)}) - 适合通用对话、摘要生成`, color: '#67c23a' };
  } else if (t <= 1.3) {
    return { text: `创意发散模式 (${t.toFixed(1)}) - 适合故事创作、文案策划`, color: '#e6a23c' };
  } else {
    return { text: `高度随机模式 (${t.toFixed(1)}) - 极易胡言乱语，慎重选择`, color: '#f56c6c' };
  }
});

const rules = {
  name: [{ required: true, message: '模型名称不能为空', trigger: 'blur' }],
  model: [{ required: true, message: '模型标识不能为空', trigger: 'blur' }],
  platform: [{ required: true, message: '模型平台不能为空', trigger: 'change' }],
  type: [{ required: true, message: '模型类型不能为空', trigger: 'change' }],
  apikey: [{ required: true, message: 'API秘钥不能为空', trigger: 'blur' }],
};

const getList = async () => {
  loading.value = true;
  try {
    const res = (await getModelPage(queryParams)) as any;
    const list = res.data.list || [];
    modelList.value = list.map((item: any) => ({
      ...item,
      type: item.type !== null && item.type !== undefined ? Number(item.type) : item.type
    }));
    total.value = res.data.total || 0;
  } catch (error) {
    console.error(error);
  } finally {
    loading.value = false;
  }
};

const handleQuery = () => {
  queryParams.pageNo = 1;
  getList();
};

const resetQuery = () => {
  queryFormRef.value.resetFields();
  handleQuery();
};

const resetForm = () => {
  form.value = {
    id: undefined,
    name: '',
    model: '',
    platform: 'OpenAI',
    type: 1,
    apikey: '',
    maxTokens: 4096,
    maxContexts: 10,
    temperature: 0.7,
    sort: 1,
    status: 0,
  };
  if (modelFormRef.value) {
    modelFormRef.value.resetFields();
  }
};

const handleAdd = () => {
  resetForm();
  dialog.title = '添加模型配置';
  dialog.visible = true;
};

const handleUpdate = (row: any) => {
  resetForm();
  form.value = { ...row };
  dialog.title = '修改模型配置';
  dialog.visible = true;
};

const handleStatusChange = async (row: any) => {
  try {
    await updateModel({
      id: row.id,
      apikey: row.apikey,
      name: row.name,
      model: row.model,
      platform: row.platform,
      type: row.type,
      sort: row.sort,
      status: row.status,
    });
    ElMessage.success('修改成功');
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0;
  }
};

const submitForm = () => {
  modelFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      if (form.value.id !== undefined) {
        await updateModel(form.value);
        ElMessage.success('修改成功');
      } else {
        await createModel(form.value);
        ElMessage.success('新增成功');
      }
      dialog.visible = false;
      getList();
    }
  });
};

const cancel = () => {
  dialog.visible = false;
};

const handleDelete = (row: any) => {
  ElMessageBox.confirm('是否确认删除模型编号为 "' + row.id + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      await deleteModel(row.id);
      ElMessage.success('删除成功');
      getList();
    })
    .catch(() => {});
};

const getModelTypeName = (type: any) => {
  if (type === undefined || type === null) return '未知';
  const typeVal = Number(type);
  const match = modelTypes.value.find((item) => Number(item.type) === typeVal);
  return match ? match.name : '未知';
};

const getPlatformName = (platform: string) => {
  const match = platforms.value.find((item) => item.platform === platform);
  return match ? match.name : platform;
};

const loadMetadata = async () => {
  try {
    const res = (await getModelMetadata()) as any;
    platforms.value = res.data.platforms || [];
    modelTypes.value = res.data.modelTypes || [];
  } catch (error) {
    console.error(error);
  }
};

onMounted(() => {
  getList();
  loadMetadata();
});
</script>

<style lang="scss">
.spacious-dialog {
  border-radius: 16px !important;
  overflow: hidden;

  .el-dialog__header {
    margin-right: 0;
    padding: 24px 32px 16px !important;
    border-bottom: 1px solid var(--el-border-color-lighter);

    .el-dialog__title {
      font-weight: 600;
      font-size: 18px;
    }
  }

  .el-dialog__body {
    padding: 32px 32px 24px !important;
  }

  .el-dialog__footer {
    padding: 16px 32px 24px !important;
    border-top: 1px solid var(--el-border-color-lighter);
  }

  .el-form-item {
    margin-bottom: 28px;
  }

  .el-form-item__label {
    white-space: nowrap;
  }
}
</style>
