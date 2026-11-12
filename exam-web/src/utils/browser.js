/**
 * 学生端旧浏览器检测。
 *
 * 只提示品牌明确的旧版 360：这类机器常见“页面能打开，但静态资源或图片
 * 因旧内核、旧根证书或省流量模式加载失败”。检测只展示提示，不拦截答题。
 */
const MIN_CHROME_MAJOR = 70

function chromeMajor (ua) {
  const matched = /(?:Chrome|CriOS)\/(\d+)/i.exec(ua || '')
  return matched ? parseInt(matched[1], 10) : 0
}

export function detectLegacyBrowser () {
  if (typeof navigator === 'undefined') return null
  const ua = navigator.userAgent || ''
  const major = chromeMajor(ua)
  const is360 = /QIHU\s*360(?:EE|SE)/i.test(ua)
  if (!is360 || (major && major >= MIN_CHROME_MAJOR)) return null

  return {
    title: '浏览器版本较旧，可能无法完整显示页面',
    detail: '建议改用 Chrome 或 Edge 最新版。如继续使用 360，请关闭无图/省流量模式并切换到极速模式。'
  }
}
