import request from '@/utils/request'

export function createChatRole(data: any) {
  return request({
    url: '/admin/chat/role/create',
    method: 'post',
    data
  })
}

export function updateChatRole(data: any) {
  return request({
    url: '/admin/chat/role/update',
    method: 'put',
    data
  })
}

export function deleteChatRole(id: number) {
  return request({
    url: '/admin/chat/role/delete',
    method: 'delete',
    params: { id }
  })
}

export function getChatRole(id: number) {
  return request({
    url: '/admin/chat/role/get',
    method: 'get',
    params: { id }
  })
}

export function getChatRolePage(params: any) {
  return request({
    url: '/admin/chat/role/page',
    method: 'get',
    params
  })
}
