import request from '@/utils/request'

export function createTool(data: any) {
  return request({
    url: '/admin/chat/tool/create',
    method: 'post',
    data
  })
}

export function updateTool(data: any) {
  return request({
    url: '/admin/chat/tool/update',
    method: 'put',
    data
  })
}

export function deleteTool(id: number) {
  return request({
    url: '/admin/chat/tool/delete',
    method: 'delete',
    params: { id }
  })
}

export function getTool(id: number) {
  return request({
    url: '/admin/chat/tool/get',
    method: 'get',
    params: { id }
  })
}

export function getToolPage(params: any) {
  return request({
    url: '/admin/chat/tool/page',
    method: 'get',
    params
  })
}
