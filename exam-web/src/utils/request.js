import axios from 'axios'
// 走 lib 子路径，避免 `import { Message } from 'element-ui'` 把 1.2 MB 全量包
// 重新拖回主包，抵消 src/element.js 的按需引入。
import Message from 'element-ui/lib/message'
import { getToken, removeToken } from './auth'
import { apiBase, loginUrl } from './deployment'
import { normalizeHttpError, resultErrorMessage, retryAfterMs } from '@shared/errorMessages.mjs'

let lastToastMessage = ''
let lastToastAt = 0
let recentToastAt = []

/**
 * 全站提示的唯一出口：同文案 5 秒去重 + 1 秒内最多 3 条。
 *
 * <p>网络饱和或旧电脑运行异常时，失败请求可能成批到达。Element 的 Message 是
 * 叠加式 DOM 动画，几十条同时存在会明显卡顿；这里保留不同错误的信息，但限制
 * 同时涌入的提示数量。
 */
export function toastOnce (type, message) {
  const text = String(message || '')
  const now = new Date().getTime()
  if (text === lastToastMessage && now - lastToastAt < 5000) return

  recentToastAt = recentToastAt.filter(function (at) { return now - at < 1000 })
  if (recentToastAt.length >= 3) {
    if (typeof Message.closeAll === 'function') {
      try { Message.closeAll() } catch (e) { /* 清场失败不应影响错误处理 */ }
    }
    recentToastAt = []
  }

  lastToastMessage = text
  lastToastAt = now
  recentToastAt.push(now)
  Message({ type: type || 'info', message: text, showClose: true })
}

// 本地 /api 走开发代理；生产 /survey-api 与原考试系统隔离。
const service = axios.create({
  baseURL: apiBase,
  timeout: 30000
})

// 只要被踢过一次就不再处理。
// 首屏并发 3 个请求同时过期时，没有这个标志会弹 3 个提示、跳 3 次页。
// 不需要复位：下面用的是整页跳转，新页面是全新的 JS 上下文，这个变量自然回到 false。
let kicked = false

function kickToLogin () {
  if (kicked) {
    return
  }
  kicked = true
  removeToken()
  toastOnce('warning', '登录已过期，请重新登录')

  // 这里刻意不用 router.push，三个理由：
  // ① request.js 若 import router，会形成 router → 页面组件 → request.js 的循环依赖，
  //    表现是偶发的 router is undefined，靠读代码基本找不出来；
  // ② 401 说明身份已失效，页面上现有数据都不该再信，整页重载最干净；
  // ③ replace 而不是 href：不留历史记录，用户按「后退」不会又回到那个死页面。
  window.location.replace(loginUrl)
}

// 请求拦截：自动带上 token
service.interceptors.request.use(
  config => {
    const token = getToken()
    if (token) {
      config.headers.Authorization = 'Bearer ' + token
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截：统一处理业务码
service.interceptors.response.use(
  response => {
    const res = response.data

    // 非统一返回体的响应（如纯文本）原样吐出
    if (!res || typeof res !== 'object' || !('code' in res)) {
      return res
    }

    // skipAuthRedirect：调用方声明「这个接口的 401 我自己处理」。
    // 登录接口必须这样传 —— 后端把「密码错误」也归成 401，
    // 若这里无条件跳转，用户在登录页输错一次密码就会被整页刷新、输入框清空。
    const skipRedirect = response.config.skipAuthRedirect === true

    if (res.code === 401 && !skipRedirect) {
      kickToLogin()
      const err = new Error(resultErrorMessage(res, '未登录，请重新登录'))
      err.diagnosticMessage = res.message
      err.code = res.code
      return Promise.reject(err)
    }

    // 429 = 被限流（Sentinel 把 FlowException / ParamFlowException 都翻成这个码）。
    // 这里抛一个带 code 与 retryAfterMs 的错误，把「要不要重试」交给调用方：
    // 登录接口配了 retryOn429，会自己退避重试，这里就不弹红字 —— 开考瞬间几十万人
    // 同时登录，限流是正常现象，弹「请求过于频繁」只会让人以为登录失败。
    if (res.code === 429) {
      const err = new Error(resultErrorMessage(res, '请求过于频繁，请稍后重试'))
      err.diagnosticMessage = res.message
      err.code = 429
      err.status = 429
      // 服务端给了 Retry-After（秒）就照它来，没给则由调用方按指数退避自己算
      err.retryAfterMs = retryAfterMs(response.headers)
      if (!response.config.retryOn429) {
        toastOnce('error', err.message)
      }
      return Promise.reject(err)
    }

    // 后端 ResultCode.OK 就是 0（不再是 0 或 200）
    if (res.code !== 0) {
      const fallback = res.code === 401 && response.config.authProbe
        ? '登录状态已失效，请重新登录'
        : '请求未能完成，请稍后重试'
      const message = resultErrorMessage(res, fallback)
      toastOnce('error', message)
      const err = new Error(message)
      err.diagnosticMessage = res.message
      err.code = res.code
      err.status = response.status
      return Promise.reject(err)
    }

    return res.data
  },
  error => {
    error = normalizeHttpError(error)
    error.status = error.response ? error.response.status : 0
    if (error.status === 401 && !(error.config && error.config.skipAuthRedirect)) {
      kickToLogin()
      return Promise.reject(error)
    }
    if (error.status === 429) {
      error.axiosCode = error.code
      error.code = 429
      error.retryAfterMs = retryAfterMs(error.response.headers)
      if (error.config && error.config.retryOn429) return Promise.reject(error)
    }
    toastOnce('error', error.message)
    return Promise.reject(error)
  }
)

export default service
