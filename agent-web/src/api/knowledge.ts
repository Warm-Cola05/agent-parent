import request from '@/utils/request'

// ========== Knowledge Base (知识库) ==========

export function createKnowledge(data: any) {
  return request({
    url: '/admin/knowledge/create',
    method: 'post',
    data
  })
}

export function updateKnowledge(data: any) {
  return request({
    url: '/admin/knowledge/update',
    method: 'put',
    data
  })
}

export function deleteKnowledge(id: number) {
  return request({
    url: '/admin/knowledge/delete',
    method: 'delete',
    params: { id }
  })
}

export function getKnowledge(id: number) {
  return request({
    url: '/admin/knowledge/get',
    method: 'get',
    params: { id }
  })
}

export function getKnowledgePage(params: any) {
  return request({
    url: '/admin/knowledge/page',
    method: 'get',
    params
  })
}

// ========== Knowledge Document (知识库文档) ==========

export function createDocument(data: any) {
  return request({
    url: '/admin/knowledge/document/create',
    method: 'post',
    data
  })
}

export function createDocumentList(data: any) {
  return request({
    url: '/admin/knowledge/document/create-list',
    method: 'post',
    data
  })
}

export function updateDocument(data: any) {
  return request({
    url: '/admin/knowledge/document/update',
    method: 'put',
    data
  })
}

export function updateDocumentStatus(data: any) {
  return request({
    url: '/admin/knowledge/document/update-status',
    method: 'put',
    data
  })
}

export function deleteDocument(id: number) {
  return request({
    url: '/admin/knowledge/document/delete',
    method: 'delete',
    params: { id }
  })
}

export function getDocument(id: number) {
  return request({
    url: '/admin/knowledge/document/get',
    method: 'get',
    params: { id }
  })
}

export function getDocumentPage(params: any) {
  return request({
    url: '/admin/knowledge/document/page',
    method: 'get',
    params
  })
}

export function getSplitStrategies() {
  return request({
    url: '/admin/knowledge/document/split-strategies',
    method: 'get'
  })
}
