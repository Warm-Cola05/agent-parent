import request from '@/utils/request'

export function createGraphTemplate(data: any) {
  return request({
    url: '/admin/chat/graph/create',
    method: 'post',
    data
  })
}

export function updateGraphTemplate(data: any) {
  return request({
    url: '/admin/chat/graph/update',
    method: 'put',
    data
  })
}

export function deleteGraphTemplate(id: number) {
  return request({
    url: '/admin/chat/graph/delete',
    method: 'delete',
    params: { id }
  })
}

export function getGraphTemplate(id: number) {
  return request({
    url: '/admin/chat/graph/get',
    method: 'get',
    params: { id }
  })
}

export function getGraphTemplatePage(params: any) {
  return request({
    url: '/admin/chat/graph/page',
    method: 'get',
    params
  })
}

export function saveGraphDetails(data: any) {
  return request({
    url: '/admin/chat/graph/save-detail',
    method: 'post',
    data
  })
}

export function getGraphDetail(graphId: number) {
  return request({
    url: '/admin/chat/graph/get-detail',
    method: 'get',
    params: { graphId }
  })
}

export function getExecutionPage(params: any) {
  return request({
    url: '/admin/chat/graph/execution/page',
    method: 'get',
    params
  })
}

export function getExecution(id: number) {
  return request({
    url: '/admin/chat/graph/execution/get',
    method: 'get',
    params: { id }
  })
}

export function getCheckpointList(executionId: number) {
  return request({
    url: '/admin/chat/graph/execution/checkpoints',
    method: 'get',
    params: { executionId }
  })
}

export function triggerGraphExecution(data: { graphId: number; inputs?: Record<string, any>; autoRun?: boolean }) {
  return request({
    url: '/admin/chat/graph/execution/trigger',
    method: 'post',
    data
  })
}

export function stepGraphExecution(executionId: number) {
  return request({
    url: '/admin/chat/graph/execution/step',
    method: 'post',
    params: { executionId }
  })
}

export function getGraphTemplateList() {
  return request({
    url: '/admin/chat/graph/list',
    method: 'get'
  })
}

