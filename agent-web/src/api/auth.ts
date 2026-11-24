import request from '@/utils/request'

export function login(data: any) {
  return request({
    url: '/admin/system/auth/login',
    method: 'post',
    data
  })
}

export function getUserInfo() {
  return request({
    url: '/admin/system/auth/get-info',
    method: 'get'
  })
}

export function logout() {
  return request({
    url: '/admin/system/auth/logout',
    method: 'post'
  })
}

export function loginGuest() {
  return request({
    url: '/admin/system/auth/login/guest',
    method: 'post'
  })
}
