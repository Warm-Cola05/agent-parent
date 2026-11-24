import router from './router'
import { useTagsViewStore } from './store/tagsView'
import { useUserStore } from './store/user'

const whiteList = ['/login', '/index']

router.beforeEach(async (to, _from) => {
  const token = localStorage.getItem('admin_token')

  if (token) {
    if (to.path === '/login') {
      return { path: '/' }
    } else {
      const userStore = useUserStore()
      // If store info is not fully loaded, fetch it
      if (userStore.token && (!userStore.username || userStore.username === 'admin')) {
        try {
          await userStore.getInfo()
        } catch (err) {
          await userStore.logout()
          return `/login?redirect=${to.fullPath}`
        }
      }

      // Add route to tags view history
      const tagsViewStore = useTagsViewStore()
      if (to.name && !to.meta.hidden) {
        tagsViewStore.addView({
          name: to.name as string,
          path: to.path,
          title: (to.meta.title as string) || 'no-name',
          meta: to.meta
        })
      }
      return true
    }
  } else {
    if (whiteList.indexOf(to.path) !== -1) {
      return true
    } else {
      return `/login?redirect=${to.fullPath}`
    }
  }
})
