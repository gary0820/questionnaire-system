import request from '@/utils/request'

/**
 * 登录。
 *
 * 第三个参数 { skipAuthRedirect: true } 是在告诉 request.js 的响应拦截器：
 * 「这个接口返回 401，我自己处理，你别跳页」。
 * 因为后端把「密码错误」也归成 401，若拦截器照常跳转，
 * 用户在登录页输错一次密码就会被整页刷新、输入框清空，看起来像点了没反应。
 */
export function login (data) {
  return request.post('/auth/login', data, { skipAuthRedirect: true })
}

/** 登出：让后端把 Redis 里的会话吊销掉，不只是前端删 token */
export function logout () {
  return request.post('/auth/logout')
}

/**
 * 取当前登录者信息：刷新页面后靠它把 Vuex 补回来。
 * 允许传 config —— 路由守卫会传 { skipAuthRedirect: true }，
 * 因为守卫里调 /auth/me 是「探测」：没登录时 401 是正常结果，
 * 不该让 request.js 整页刷走，跳转由守卫自己决定。
 */
export function fetchMe (config) {
  return request.get('/auth/me', config)
}
