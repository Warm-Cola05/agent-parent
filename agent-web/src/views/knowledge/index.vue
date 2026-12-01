<template>
  <div class="app-container">
    <!-- Search filters -->
    <div class="search-card">
      <el-form :inline="true" :model="queryParams" ref="queryFormRef">
        <el-form-item label="知识库名称" prop="name">
          <el-input v-model="queryParams.name" placeholder="请输入知识库名称" clearable @keyup.enter="handleQuery" />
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
        <el-button type="primary" icon="Plus" @click="handleAdd">创建知识库</el-button>
      </div>

      <el-table v-loading="loading" :data="knowledgeList" border style="width: 100%">
        <el-table-column label="编号" align="center" prop="id" width="80" />
        <el-table-column label="知识库名称" align="center" prop="name" width="200" />
        <el-table-column label="描述" align="left" prop="description" show-overflow-tooltip />
        <el-table-column label="召回上限 (TopK)" align="center" prop="topK" width="130" />
        <el-table-column label="相似度阈值" align="center" prop="similarityThreshold" width="130" />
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
        <el-table-column label="操作" align="center" width="280">
          <template #default="scope">
            <el-button link type="success" icon="Document" @click="handleManageDocs(scope.row)">管理文档</el-button>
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
      <el-form ref="knowledgeFormRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="知识库名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入知识库名称" />
        </el-form-item>
        <el-form-item label="知识库描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="描述该知识库主要包含的内容类型" />
        </el-form-item>
        <el-form-item label="向量模型" prop="embeddingModelId">
          <el-select v-model="form.embeddingModelId" placeholder="选择计算向量的 Embedding 模型" style="width: 100%">
            <el-option v-for="model in embeddingModels" :key="model.id" :label="model.name" :value="model.id" />
          </el-select>
        </el-form-item>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="Top K" prop="topK">
              <el-input-number v-model="form.topK" :min="1" :max="20" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="相似度阈值" prop="similarityThreshold">
              <el-input-number
                v-model="form.similarityThreshold"
                :min="0.1"
                :max="1"
                :step="0.05"
                style="width: 100%"
              />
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
import { ref, reactive, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { getKnowledgePage, createKnowledge, updateKnowledge, deleteKnowledge } from '@/api/knowledge';
import { getModelPage } from '@/api/model';
import { ElMessage, ElMessageBox } from 'element-plus';

const router = useRouter();
const loading = ref(false);
const total = ref(0);
const knowledgeList = ref([]);

const queryFormRef = ref();
const knowledgeFormRef = ref();

const embeddingModels = ref<any[]>([]);

const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  name: '',
  status: undefined,
});

const dialog = reactive({
  title: '',
  visible: false,
});

const form = ref<any>({});

const rules = {
  name: [{ required: true, message: '知识库名称不能为空', trigger: 'blur' }],
  embeddingModelId: [{ required: true, message: '请选择向量模型', trigger: 'change' }],
  topK: [{ required: true, message: '请输入 Top K 召回数量', trigger: 'blur' }],
  similarityThreshold: [{ required: true, message: '请输入相似性过滤阈值', trigger: 'blur' }],
  status: [{ required: true, message: '请选择启用状态', trigger: 'change' }],
};

const getList = async () => {
  loading.value = true;
  try {
    const res = (await getKnowledgePage(queryParams)) as any;
    knowledgeList.value = res.data.list || [];
    total.value = res.data.total || 0;
  } catch (error) {
    console.error(error);
  } finally {
    loading.value = false;
  }
};

const loadModels = async () => {
  try {
    const res = (await getModelPage({ pageNo: 1, pageSize: 100 })) as any;
    // Filters models of type 2 (Vector/Embedding)
    embeddingModels.value = (res.data.list || []).filter((m: any) => m.type === 2);
    // Fallback: If no type=2 model, allow select all
    if (embeddingModels.value.length === 0) {
      embeddingModels.value = res.data.list || [];
    }
  } catch (err) {
    console.error(err);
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
    description: '',
    embeddingModelId: undefined,
    topK: 3,
    similarityThreshold: 0.5,
    status: 0,
  };
  if (knowledgeFormRef.value) {
    knowledgeFormRef.value.resetFields();
  }
};

const handleAdd = () => {
  resetForm();
  dialog.title = '创建知识库';
  dialog.visible = true;
};

const handleUpdate = (row: any) => {
  resetForm();
  form.value = { ...row };
  dialog.title = '修改知识库';
  dialog.visible = true;
};

const handleStatusChange = async (row: any) => {
  try {
    await updateKnowledge({
      id: row.id,
      name: row.name,
      description: row.description,
      embeddingModelId: row.embeddingModelId,
      topK: row.topK,
      similarityThreshold: row.similarityThreshold,
      status: row.status,
    });
    ElMessage.success('修改成功');
  } catch (error) {
    row.status = row.status === 0 ? 1 : 0;
  }
};

const submitForm = () => {
  knowledgeFormRef.value.validate(async (valid: boolean) => {
    if (valid) {
      if (form.value.id !== undefined) {
        await updateKnowledge(form.value);
        ElMessage.success('修改成功');
      } else {
        await createKnowledge(form.value);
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
  ElMessageBox.confirm('是否确认删除知识库编号为 "' + row.id + '" 的数据项？', '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
  })
    .then(async () => {
      await deleteKnowledge(row.id);
      ElMessage.success('删除成功');
      getList();
    })
    .catch(() => {});
};

const handleManageDocs = (row: any) => {
  router.push({
    path: '/knowledge/document',
    query: { knowledgeId: row.id },
  });
};

onMounted(() => {
  loadModels();
  getList();
});
</script>
