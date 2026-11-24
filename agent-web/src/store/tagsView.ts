import { defineStore } from 'pinia'
import { ref } from 'vue'

export interface TagView {
  name: string
  path: string
  title: string
  meta: any
}

export const useTagsViewStore = defineStore('tagsView', () => {
  const visitedViews = ref<TagView[]>([])

  const addView = (view: TagView) => {
    if (visitedViews.value.some((v) => v.path === view.path)) return
    // Ensure dashboard or index routes are always at the start or handled neatly
    visitedViews.value.push(view)
  }

  const delView = (view: TagView) => {
    const index = visitedViews.value.findIndex((v) => v.path === view.path)
    if (index > -1) {
      visitedViews.value.splice(index, 1)
    }
  }

  const delAllViews = () => {
    visitedViews.value = []
  }

  return {
    visitedViews,
    addView,
    delView,
    delAllViews
  }
})
