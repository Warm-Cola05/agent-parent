import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import Layout from '@/layout/index.vue'

export const routes: Array<RouteRecordRaw> = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', hidden: true }
  },
  {
    path: '/index',
    name: 'ChatIndex',
    component: () => import('@/views/chat/index/index.vue'),
    meta: { title: 'AI 助手大屏', hidden: true }
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '首页', icon: 'HomeFilled' }
      }
    ]
  },
  {
    path: '/system',
    component: Layout,
    meta: { title: '系统管理', icon: 'Setting' },
    children: [
      {
        path: 'user',
        name: 'User',
        component: () => import('@/views/system/user/index.vue'),
        meta: { title: '用户管理', icon: 'User' }
      }
    ]
  },
  {
    path: '/chat',
    component: Layout,
    meta: { title: 'AI 聊天管理', icon: 'ChatLineSquare' },
    children: [
      {
        path: 'conversation',
        name: 'ChatConversation',
        component: () => import('@/views/chat/conversation/index.vue'),
        meta: { title: '会话管理', icon: 'ChatLineRound' }
      },
      {
        path: 'conversation/detail',
        name: 'ChatConversationDetail',
        component: () => import('@/views/chat/conversation/detail.vue'),
        meta: { title: '会话详情', hidden: true }
      },
      {
        path: 'model',
        name: 'ChatModel',
        component: () => import('@/views/chat/model/index.vue'),
        meta: { title: '模型配置', icon: 'Cpu' }
      },
      {
        path: 'role',
        name: 'ChatRole',
        component: () => import('@/views/chat/role/index.vue'),
        meta: { title: '角色管理', icon: 'Avatar' }
      },
      {
        path: 'tool',
        name: 'ChatTool',
        component: () => import('@/views/chat/tool/index.vue'),
        meta: { title: '工具管理', icon: 'Tools' }
      },
      {
        path: 'skill',
        name: 'ChatSkill',
        component: () => import('@/views/chat/skill/index.vue'),
        meta: { title: '动态技能', icon: 'Lightning' }
      },
      {
        path: 'mcp',
        name: 'ChatMcp',
        component: () => import('@/views/chat/mcp/index.vue'),
        meta: { title: 'MCP 集成', icon: 'Connection' }
      }
    ]
  },
  {
    path: '/knowledge',
    component: Layout,
    meta: { title: 'RAG 知识库', icon: 'Notebook' },
    children: [
      {
        path: 'base',
        name: 'KnowledgeBase',
        component: () => import('@/views/knowledge/index.vue'),
        meta: { title: '知识库管理', icon: 'Collection' }
      },
      {
        path: 'document',
        name: 'KnowledgeDocument',
        component: () => import('@/views/knowledge/document.vue'),
        meta: { title: '文档管理', icon: 'Document' }
      }
    ]
  },
  {
    path: '/workflow',
    component: Layout,
    meta: { title: '工作流管理', icon: 'Connection' },
    children: [
      {
        path: 'design',
        name: 'WorkflowDesign',
        component: () => import('@/views/workflow/design/index.vue'),
        meta: { title: '工作流编排', icon: 'Grid' }
      },
      {
        path: 'monitor',
        name: 'WorkflowMonitor',
        component: () => import('@/views/workflow/monitor/index.vue'),
        meta: { title: '工作流监控', icon: 'Histogram' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router
