/** 触发本地下载；Blob 为 JSON 时还原后端业务错误，避免把错误信息存成 CSV。 */
export async function saveBlob (blob, fileName) {
  if (!(blob instanceof Blob)) {
    throw new Error('导出响应格式不正确')
  }

  if (blob.type && blob.type.indexOf('json') > -1) {
    let message = '导出失败'
    try {
      const body = JSON.parse(await blob.text())
      message = body.message || message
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

/** 使用浏览器原生下载处理大文件，避免 axios 把整个 ZIP 读进页面内存。 */
export function triggerUrlDownload (url) {
  const link = document.createElement('a')
  link.href = url
  document.body.appendChild(link)
  link.click()
  link.remove()
}
