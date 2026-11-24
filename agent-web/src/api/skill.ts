import request from '@/utils/request'

export interface AiSkillVO {
  id?: number
  name: string
  displayName: string
  description?: string
  scriptType: string
  scriptCode: string
  inputSchema?: string
  status: number
  createTime?: string
}

export function getSkillPage(params: any) {
  return request({
    url: '/admin/chat/skill/page',
    method: 'get',
    params
  })
}

export function getSkillList() {
  return request({
    url: '/admin/chat/skill/list',
    method: 'get'
  })
}

export function getSkill(id: number) {
  return request({
    url: '/admin/chat/skill/get',
    method: 'get',
    params: { id }
  })
}

export function createSkill(data: AiSkillVO) {
  return request({
    url: '/admin/chat/skill/create',
    method: 'post',
    data
  })
}

export function updateSkill(data: AiSkillVO) {
  return request({
    url: '/admin/chat/skill/update',
    method: 'put',
    data
  })
}

export function deleteSkill(id: number) {
  return request({
    url: '/admin/chat/skill/delete',
    method: 'delete',
    params: { id }
  })
}

export function executeSkill(id: number, argumentsStr?: string) {
  return request({
    url: '/admin/chat/skill/execute',
    method: 'post',
    params: { id },
    data: argumentsStr || '',
    headers: {
      'Content-Type': 'application/json'
    }
  })
}

export function importSkillMarkdown(markdownContent: string) {
  return request({
    url: '/admin/chat/skill/import-markdown',
    method: 'post',
    data: markdownContent,
    headers: {
      'Content-Type': 'text/plain;charset=UTF-8'
    }
  })
}

export function importSkillZip(formData: FormData) {
  return request({
    url: '/admin/chat/skill/import-zip',
    method: 'post',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
