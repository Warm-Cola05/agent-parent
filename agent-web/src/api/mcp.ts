import request from '@/utils/request'

export interface McpServerVO {
  id?: number
  name: string
  description?: string
  transportType: 1 | 2 | 3 // 1: SSE, 2: Streamable HTTP, 3: Stdio
  endpoint?: string
  command?: string
  args?: string[]
  envVars?: Record<string, string>
  authType?: 0 | 1 | 2 | 3 // 0: None, 1: API Key, 2: Bearer, 3: OAuth
  authConfig?: Record<string, any> | null
  status?: 'connected' | 'disconnected' | 'error'
  capabilities?: string[]
  lastConnectDt?: string
  createTime?: string
}

export function createMcpServer(data: Partial<McpServerVO>) {
  return request({
    url: '/admin/mcp-server/create',
    method: 'post',
    data
  })
}

export function updateMcpServer(data: Partial<McpServerVO>) {
  return request({
    url: '/admin/mcp-server/update',
    method: 'put',
    data
  })
}

export function deleteMcpServer(id: number) {
  return request({
    url: '/admin/mcp-server/delete',
    method: 'delete',
    params: { id }
  })
}

export function getMcpServer(id: number) {
  return request({
    url: '/admin/mcp-server/get',
    method: 'get',
    params: { id }
  })
}

export function getMcpServerPage(params: any) {
  return request({
    url: '/admin/mcp-server/page',
    method: 'get',
    params
  })
}

export function getMcpServerList() {
  return request({
    url: '/admin/mcp-server/list',
    method: 'get'
  })
}

export function testMcpServerConnection(id: number) {
  return request({
    url: '/admin/mcp-server/test-connection',
    method: 'post',
    params: { id }
  })
}
