import request from '@/utils/request'

export function createUser(data: any) {
  return request({
    url: '/admin/system/user/create',
    method: 'post',
    data
  })
}

export function updateUser(data: any) {
  return request({
    url: '/admin/system/user/update',
    method: 'put',
    data
  })
}

export function deleteUser(id: number) {
  return request({
    url: '/admin/system/user/delete',
    method: 'delete',
    params: { id }
  })
}

export function getUser(id: number) {
  return request({
    url: '/admin/system/user/get',
    method: 'get',
    params: { id }
  })
}

export function getUserPage(params: any) {
  return request({
    url: '/admin/system/user/page',
    method: 'get',
    params
  })
}
