import request from '@/utils/request'

/**
 * 可答问卷清单：登录页两级下拉的数据源，**免登录**。
 *
 * 后端是 `SELECT ... GROUP BY audience, stage` 实时算出来的，
 * 不是前端写死的常量 —— 后台新加一套问卷（status=1），
 * 这里刷新一下就会多一个选项，前端一行代码都不用动。
 */
export function fetchQuestionnaires () {
  return request.get('/exam/questionnaires')
}

/**
 * 答卷端登录：选中的问卷编号 + 账号。
 *
 * 第三个参数 { skipAuthRedirect: true } 是在告诉 request.js 的响应拦截器：
 * 「这个接口返回 401，我自己处理，你别跳页」。
 * 后端把「账号不存在 / 与所选身份不符」也归成 401，若拦截器照常跳转，
 * 用户输错一次账号就会被整页刷新、选好的问卷和输入框全清空，看起来像点了没反应。
 */
export function login (data) {
  return request.post('/exam/login', data, { skipAuthRedirect: true })
}

/**
 * 取当前答卷者信息：刷新页面后靠它把 Vuex 补回来。
 *
 * 允许传 config —— 路由守卫会传 { skipAuthRedirect: true }，
 * 因为守卫里调它是「探测」：没登录时 401 是正常结果，
 * 不该让 request.js 整页刷走，跳转由守卫自己决定。
 */
export function fetchProfile (config) {
  return request.get('/exam/me', config)
}

/**
 * 登出：让后端把 Redis 里的会话吊销掉。
 *
 * 只清前端 localStorage 是不够的 —— 那个 token 在服务端还能用满 12 小时，
 * 机房公用电脑上，下一个学生打开浏览器就是上一个人的身份。
 */
export function logout () {
  return request.post('/exam/logout')
}
