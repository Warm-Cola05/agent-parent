import request from '@/utils/request'

export function getMessagePage(params: { conversationId: number; pageNo: number; pageSize: number }) {
  return request({
    url: '/chat/message/page',
    method: 'get',
    params
  })
}

export function getAdminMessagePage(params: { conversationId: number; pageNo: number; pageSize: number }) {
  return request({
    url: '/admin/chat/message/page',
    method: 'get',
    params
  })
}
