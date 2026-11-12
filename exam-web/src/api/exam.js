import request from '@/utils/request'

/**
 * 我可答的问卷清单：登录后「选择问卷」页的数据源，**需登录**。
 *
 * 后端按「当前登录者所属角色挂了哪些卷」实时算出来（exam_role_questionnaire JOIN exam_role），
 * 不是前端写死的常量 —— 后台给角色挂一套卷，这里刷新一下就会多一个选项。
 *
 * 返回结构：[{ roleId, roleCode, roleName, questionnaireId, questionnaireName, status: 1 }]
 *
 * 后端只返回 status=1 的已发布问卷；问卷服务不可用时失败关闭。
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

/** 学生读取会话中已选的已发布整卷；返回 { questionnaire, questions, rules }。 */
export function fetchQuestionPaper (questionnaireId) {
  return request.get('/question/paper', { params: { questionnaireId } })
}

/**
 * 正式交卷。submissionId 表示一次用户交卷意图：
 * 超时/断网重试必须复用，用户主动再次填写时重新生成。
 */
export function submitAnswers (answers, submissionId) {
  return request.post('/exam/answer/submit', { submissionId, answers })
}

/**
 * 答卷端登录：账号 + 密码。
 *
 * 第三个参数是在告诉 request.js 的响应拦截器两件事：
 * ① skipAuthRedirect —— 「这个接口返回 401 我自己处理，你别跳页」。
 *    后端把「账号不存在 / 密码错」也归成 401，若拦截器照常跳转，
 *    用户输错一次密码就会被整页刷新、输入框全清空，看起来像点了没反应。
 * ② retryOn429 —— 「被限流我自己退避重试，你别先弹红字」。
 *    开考瞬间几十万人同时登录，服务端限流是正常现象而不是故障，
 *    弹一次「请求过于频繁」会让学生以为登录失败，转头去刷新或找老师。
 */
export function login (data) {
  return request.post('/exam/login', data, { skipAuthRedirect: true, retryOn429: true })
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
