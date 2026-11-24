import request from '@/utils/request'

export function getConversationList() {
  return request({
    url: '/chat/conversation/list',
    method: 'get'
  })
}

export function createConversation(data: any) {
  return request({
    url: '/chat/conversation/create',
    method: 'post',
    data
  })
}

export function getConversationDetail(id: number) {
  return request({
    url: '/chat/conversation/get',
    method: 'get',
    params: { id }
  })
}

export function updateConversationTitle(data: any) {
  return request({
    url: '/chat/conversation/update-title',
    method: 'put',
    data
  })
}

export function updateConversationPinned(data: any) {
  return request({
    url: '/chat/conversation/update-pinned',
    method: 'put',
    data
  })
}

export function deleteConversation(id: number) {
  return request({
    url: '/chat/conversation/delete',
    method: 'delete',
    params: { id }
  })
}

export function getConversationPage(params: any) {
  return request({
    url: '/admin/chat/conversation/page',
    method: 'get',
    params
  })
}

export function adminDeleteConversation(id: number) {
  return request({
    url: '/admin/chat/conversation/delete',
    method: 'delete',
    params: { id }
  })
}

export function getAdminConversationDetail(id: number) {
  return request({
    url: '/admin/chat/conversation/get',
    method: 'get',
    params: { id }
  })
}
