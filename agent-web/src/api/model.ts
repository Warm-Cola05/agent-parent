import request from '@/utils/request'

export function createModel(data: any) {
  return request({
    url: '/admin/chat/model/create',
    method: 'post',
    data
  })
}

export function updateModel(data: any) {
  return request({
    url: '/admin/chat/model/update',
    method: 'put',
    data
  })
}

export function deleteModel(id: number) {
  return request({
    url: '/admin/chat/model/delete',
    method: 'delete',
    params: { id }
  })
}

export function getModel(id: number) {
  return request({
    url: '/admin/chat/model/get',
    method: 'get',
    params: { id }
  })
}

export function getModelPage(params: any) {
  return request({
    url: '/admin/chat/model/page',
    method: 'get',
    params
  })
}

export function getModelMetadata() {
  return request({
    url: '/admin/chat/model/metadata',
    method: 'get'
  })
}
