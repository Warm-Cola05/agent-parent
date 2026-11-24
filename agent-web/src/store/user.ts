import { defineStore } from 'pinia'
import { ref } from 'vue'
import { login as loginApi, getUserInfo as getInfoApi, logout as logoutApi } from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('admin_token') || '')
  const username = ref('admin')
  const nickname = ref('Administrator')
  const avatar = ref('https://cube.elemecdn.com/0/88/03b0d39583f48206768a7534e55bcpng.png')

  const setToken = (newToken: string) => {
    token.value = newToken
    localStorage.setItem('admin_token', newToken)
  }

  const login = async (loginParams: any) => {
    const res = await loginApi(loginParams) as any
    if (res.data && res.data.token) {
      setToken(res.data.token)
      username.value = res.data.username
      nickname.value = res.data.nickname
      avatar.value = res.data.avatar
    }
    return res
  }

  const getInfo = async () => {
    const res = await getInfoApi() as any
    if (res.data) {
      username.value = res.data.username
      nickname.value = res.data.nickname
      avatar.value = res.data.avatar
    }
    return res
  }

  const logout = async () => {
    try {
      await logoutApi()
    } catch (error) {
      console.error(error)
    } finally {
      token.value = ''
      localStorage.removeItem('admin_token')
    }
  }

  return {
    token,
    username,
    nickname,
    avatar,
    setToken,
    login,
    getInfo,
    logout
  }
})
