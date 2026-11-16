import axios from 'axios'
import { Message } from 'element-ui'
import { getToken, removeToken } from './auth'
import { apiBase, loginUrl } from './deployment'
import { normalizeHttpError, resultErrorMessage } from '@shared/errorMessages.mjs'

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
  Message.warning('登录已过期，请重新登录')

  // 这里刻意不用 router.push，三个理由：
  // ① request.js 若 import router，会形成 router → Login.vue → request.js 的循环依赖，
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
    // 目前只有登录接口用 —— 密码错后端也返回 401，
    // 若这里无条件跳转，用户在登录页输错密码就会被整页刷新、输入框清空。
    const skipRedirect = response.config.skipAuthRedirect === true

    if (res.code === 401 && !skipRedirect) {
      kickToLogin()
      const error = new Error(resultErrorMessage(res, '未登录，请重新登录'))
      error.diagnosticMessage = res.message
      error.code = res.code
      return Promise.reject(error)
    }

    // 后端 ResultCode.OK 就是 0（不再是 0 或 200）
    if (res.code !== 0) {
      const fallback = res.code === 401 && response.config.authProbe
        ? '登录状态已失效，请重新登录'
        : '请求未能完成，请稍后重试'
      const message = resultErrorMessage(res, fallback)
      if (!response.config.skipErrorMessage) {
        Message.error(message)
      }
      const error = new Error(message)
      error.diagnosticMessage = res.message
      error.code = res.code
      error.status = response.status
      return Promise.reject(error)
    }

    return res.data
  },
  error => {
    error = normalizeHttpError(error)
    const status = error.response && error.response.status
    if (status === 401 && !(error.config && error.config.skipAuthRedirect)) {
      kickToLogin()
      return Promise.reject(error)
    }
    if (!error.config || !error.config.skipErrorMessage) {
      Message.error(error.message)
    }
    return Promise.reject(error)
  }
)

export default service
