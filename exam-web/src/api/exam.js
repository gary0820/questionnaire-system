import request from '@/utils/request'

/**
 * 我可答的问卷清单：登录后「选择问卷」页的数据源，**需登录**。
 *
 * 后端按「当前登录者所属角色挂了哪些卷」实时算出来（exam_role_questionnaire JOIN exam_role），
 * 不是前端写死的常量 —— 后台给角色挂一套卷，这里刷新一下就会多一个选项。
 *
 * 返回结构：[{ roleId: 1, roleCode: 'student_primary', roleName: '小学学生', questionnaireId: 1 }]
 *
 * ⚠️ 每条只有<b>问卷 id</b>，没有问卷名：问卷名与发布状态在 survey_question 库
 * （question 服务的地盘），auth 连不到。等 question 服务提供接口后，
 * 前端拿这批 id 去换名字；在那之前显示「问卷 #id」。
 */
export function fetchMyQuestionnaires () {
  return request.get('/exam/my-questionnaires')
}

/**
 * 选定本次要答的问卷。
 *
 * 后端会校验「这套卷在不在你这个角色的清单里」，通过后把选定的 id 写回会话 ——
 * 之后的答题、交卷都以它为准。
 */
export function selectQuestionnaire (questionnaireId) {
  return request.post(`/exam/questionnaire/${questionnaireId}`)
}

/**
 * 答卷端登录：账号 + 密码。
 *
 * 第三个参数 { skipAuthRedirect: true } 是在告诉 request.js 的响应拦截器：
 * 「这个接口返回 401，我自己处理，你别跳页」。
 * 后端把「账号不存在 / 密码错」也归成 401，若拦截器照常跳转，
 * 用户输错一次密码就会被整页刷新、输入框全清空，看起来像点了没反应。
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
