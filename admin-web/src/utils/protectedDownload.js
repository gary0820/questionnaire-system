import { getToken } from './auth'
import { apiBase } from './deployment'
import { httpErrorMessage, normalizeHttpError, resultErrorMessage } from '@shared/errorMessages.mjs'

const DOWNLOAD_IDLE_TIMEOUT_MS = 30000

// 保持浏览器原生 Blob 读取方式；每收到一段数据就刷新超时，慢速但有进度的下载不受影响。
function readDownloadBlob (response, onProgress) {
  if (!response.body || typeof response.body.getReader !== 'function' ||
      typeof ReadableStream !== 'function' || typeof Response !== 'function') return response.blob()
  const reader = response.body.getReader()
  const stream = new ReadableStream({
    async pull (target) {
      try {
        const chunk = await reader.read()
        if (chunk.done) target.close()
        else {
          onProgress()
          target.enqueue(chunk.value)
        }
      } catch (error) { target.error(error) }
    },
    cancel (reason) { return reader.cancel(reason) }
  })
  return new Response(stream, { headers: { 'Content-Type': response.headers.get('content-type') || '' } }).blob()
}

// 文件接口也可能返回 HTTP200 的业务错误，识别JSON，不能把错误当CSV下载。
export async function protectedDownload (url, filename, body, options = {}) {
  const controller = typeof AbortController === 'function' ? new AbortController() : null
  let timer
  let timedOut = false
  let closed = false
  let rejectTimeout
  const timeout = new Promise((resolve, reject) => { rejectTimeout = reject })
  const resetTimeout = () => {
    if (closed || timedOut) return
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => {
      timedOut = true
      if (controller) controller.abort()
      rejectTimeout(new Error('请求超时，请稍后重试'))
    }, DOWNLOAD_IDLE_TIMEOUT_MS)
  }
  const wait = promise => Promise.race([promise, timeout])
  const timeoutError = error => {
    const result = new Error('请求超时，请稍后重试')
    result.diagnosticMessage = error && error.message
    return result
  }
  resetTimeout()
  try {
    let response
    try {
      response = await wait(fetch(options.directUrl ? url : apiBase + url, {
        method: body ? 'POST' : 'GET',
        headers: { ...(options.withoutAuth ? {} : { Authorization: 'Bearer ' + getToken() }), ...(body ? { 'Content-Type': 'application/json' } : {}) },
        body: body ? JSON.stringify(body) : undefined,
        cache: 'no-store',
        ...(controller ? { signal: controller.signal } : {})
      }))
    } catch (error) {
      throw timedOut ? timeoutError(error) : normalizeHttpError(error)
    }
    resetTimeout()
    const contentType = (response.headers.get('content-type') || '').split(';')[0].trim().toLowerCase()
    if (contentType === 'application/json' || contentType.endsWith('+json')) {
      let result
      try { result = await wait(response.json()) } catch (error) {
        if (timedOut) throw timeoutError(error)
        const failure = new Error('下载失败，请稍后重试')
        failure.diagnosticMessage = error && error.message
        throw failure
      }
      if (response.ok === false) {
        const error = new Error(httpErrorMessage({ response: { status: response.status, data: result } }))
        error.status = response.status
        error.diagnosticMessage = result && result.message
        throw error
      }
      const fallback = result && Number(result.code) === 401 ? '登录已过期，请重新登录' : '下载失败，请稍后重试'
      const error = new Error(resultErrorMessage(result, fallback))
      error.diagnosticMessage = result && result.message
      error.code = result && result.code
      throw error
    }
    if (!response.ok) {
      const error = new Error(httpErrorMessage({ response: { status: response.status } }))
      error.status = response.status
      throw error
    }
    const allowedTypes = /\.csv$/i.test(filename)
      ? ['text/csv', 'application/csv', 'application/vnd.ms-excel', 'application/octet-stream']
      : /\.xlsx$/i.test(filename)
        ? ['application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', 'application/zip', 'application/octet-stream']
        : /\.zip$/i.test(filename)
          ? ['application/zip', 'application/octet-stream']
          : ['application/octet-stream']
    if (!allowedTypes.includes(contentType)) throw new Error('下载失败，请稍后重试')
    let blob
    try { blob = await wait(readDownloadBlob(response, resetTimeout)) } catch (error) {
      throw timedOut ? timeoutError(error) : normalizeHttpError(error)
    }
    if (contentType === 'application/octet-stream') {
      const prefix = await blob.slice(0, 256).text()
      if (/^\s*(?:<!doctype\s+html|<html(?:\s|>))/i.test(prefix)) throw new Error('下载失败，请稍后重试')
    }
    const link = document.createElement('a')
    const objectUrl = URL.createObjectURL(blob)
    link.href = objectUrl
    link.download = filename
    document.body.appendChild(link)
    link.click()
    link.remove()
    // 立即 revoke 在部分浏览器会让下载刚启动就失去 Blob，延迟释放更稳。
    setTimeout(() => URL.revokeObjectURL(objectUrl), 1000)
  } finally {
    closed = true
    if (timer) clearTimeout(timer)
  }
}
