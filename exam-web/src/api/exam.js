import request from '@/utils/request'

/**
 * 可答问卷清单：登录页两级下拉的数据源，**免登录**。
 *
 * 后端按「角色 → 该角色挂的已发布问卷」实时算出来（exam_role + exam_role_questionnaire），
 * 不是前端写死的常量 —— 后台新加一套问卷（status=1）或给角色挂一套卷，
 * 这里刷新一下就会多一个选项，前端一行代码都不用动。
 *
 * 返回结构：[{ value: 'student_primary', label: '小学学生', children: [{value:'1', label:'…'}] }]
 * 一级 value 是角色码（exam_role.code）；二级 value 是<b>问卷 id 的字符串形式</b>
 * —— 2026-10-20 晚 questionnaire.code 列已删除，没有可读编号了，只能按 id 指认。
 */
export function fetchQuestionnaires () {
  return request.get('/exam/questionnaires')
}

/**
 * 答卷端登录：选中的问卷 id + 账号 + 密码。
 *
 * 第三个参数 { skipAuthRedirect: true } 是在告诉 request.js 的响应拦截器：
 * 「这个接口返回 401，我自己处理，你别跳页」。
 * 后端把「账号不存在 / 密码错 / 与所选身份不符」也归成 401，若拦截器照常跳转，
 * 用户输错一次密码就会被整页刷新、选好的问卷和输入框全清空，看起来像点了没反应。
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
