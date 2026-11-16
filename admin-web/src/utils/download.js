import { httpErrorMessage, normalizeHttpError, resultErrorMessage } from '@shared/errorMessages.mjs'
import { protectedDownload } from './protectedDownload'

const BUFFERED_DOWNLOAD_LIMIT = 32 * 1024 * 1024

/** 触发本地下载；Blob 为 JSON 时还原后端业务错误，避免把错误信息存成 CSV。 */
export async function saveBlob (blob, fileName) {
  if (!(blob instanceof Blob)) {
    throw new Error('导出响应格式不正确')
  }

  if (blob.type && blob.type.indexOf('json') > -1) {
    let message = '导出失败'
    try {
      const body = JSON.parse(await blob.text())
      message = resultErrorMessage(body, message)
    } catch (error) {
      // 保持通用错误，避免把无法解析的响应体直接展示给用户。
    }
    throw new Error(message)
  }

  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 1000)
}

/** 本地时间文件名片段，避免浏览器下载名按 UTC 少 8 小时。 */
export function fileTimestamp (date = new Date()) {
  const pad = value => String(value).padStart(2, '0')
  return date.getFullYear()
    + pad(date.getMonth() + 1)
    + pad(date.getDate())
    + pad(date.getHours())
    + pad(date.getMinutes())
    + pad(date.getSeconds())
}

/** 校验票据；小文件监测传输，大文件交给浏览器原生下载。 */
export async function triggerUrlDownload (url, onError, fileName) {
  const controller = typeof window.AbortController === 'function' ? new window.AbortController() : null
  let timedOut = false
  const timeout = controller && window.setTimeout(() => { timedOut = true; controller.abort() }, 30000)
  let response
  try {
    response = await fetch(url, { method: 'HEAD', cache: 'no-store', ...(controller ? { signal: controller.signal } : {}) })
  } catch (error) {
    if (timedOut) throw new Error('请求超时，请稍后重试')
    throw normalizeHttpError(error)
  } finally {
    if (timeout) window.clearTimeout(timeout)
  }
  if (!response.ok) {
    const error = new Error(httpErrorMessage({ response: { status: response.status } }))
    error.status = response.status
    throw error
  }
  const contentType = (response.headers.get('content-type') || '').split(';')[0].trim().toLowerCase()
  if (contentType !== 'application/zip') throw new Error('下载链接无效或已失效，请重新导出')

  // 小文件可直接监测传输错误；大文件仍交给浏览器原生流式下载。
  const size = Number(response.headers.get('content-length'))
  if (fileName && /\.zip$/i.test(fileName) && Number.isFinite(size) && size > 0 && size <= BUFFERED_DOWNLOAD_LIMIT) {
    await protectedDownload(url, fileName, undefined, { directUrl: true, withoutAuth: true })
    return
  }

  const frame = document.createElement('iframe')
  let finished = false
  let timer
  const finish = failed => {
    if (finished) return
    finished = true
    frame.onload = null
    frame.onerror = null
    if (timer) window.clearTimeout(timer)
    if (frame.parentNode) frame.parentNode.removeChild(frame)
    if (failed && typeof onError === 'function') onError()
  }
  frame.style.display = 'none'
  frame.setAttribute('aria-hidden', 'true')
  // 附件由浏览器接管；空白页面的 load 在部分浏览器中也可能代表成功。
  frame.onload = () => {
    try {
      if (frame.contentWindow && frame.contentWindow.location.href === 'about:blank') return
      const doc = frame.contentDocument
      if (!doc || !doc.body || !String(doc.body.textContent || doc.body.innerText || '').trim()) return
    } catch (error) {
      // Edge 可能为成功的附件下载触发不可读的内部页面，不能据此判定失败。
      return
    }
    finish(true)
  }
  frame.onerror = () => finish(true)
  frame.src = url
  document.body.appendChild(frame)
  timer = window.setTimeout(() => finish(false), 10 * 60 * 1000)
}
