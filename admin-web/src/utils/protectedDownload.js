import { getToken } from './auth'
import { apiBase } from './deployment'

// 文件接口也可能返回 HTTP200 的业务错误，识别JSON，不能把错误当CSV下载。
export async function protectedDownload (url, filename, body) {
  const response = await fetch(apiBase + url, {
    method: body ? 'POST' : 'GET',
    headers: { Authorization: 'Bearer ' + getToken(), ...(body ? { 'Content-Type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
    cache: 'no-store'
  })
  if ((response.headers.get('content-type') || '').includes('application/json')) {
    const error = await response.json()
    throw new Error(error.message || '下载未授权')
  }
  if (!response.ok) throw new Error('下载失败')
  const blob = await response.blob()
  const link = document.createElement('a')
  const objectUrl = URL.createObjectURL(blob)
  link.href = objectUrl
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(objectUrl)
}
