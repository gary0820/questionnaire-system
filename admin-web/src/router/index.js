import Vue from 'vue'
import VueRouter from 'vue-router'
import { Message } from 'element-ui'
import Layout from '@/layout/Layout.vue'
import Home from '@/views/Home.vue'
import Login from '@/views/Login.vue'
import store from '@/store'
import { routerMode } from '@/utils/deployment'

Vue.use(VueRouter)

/**
 * 路由表现在是「两层」结构：
 *
 *   /login          独立页（不套布局）
 *   /               Layout（侧边栏 + 顶栏 + 内容区）
 *     ├ ''          首页（数据分析）
 *     └ ...         7 个业务页
 *
 * 子路由的 path 写相对路径（空串 / 'roster'），由 vue-router 自动拼上父路径。
 * 这样加页面只动 children，布局相关的代码一行都不用碰。
 *
 * meta 上的四个约定：
 *   meta.public   公开页，守卫放行（只有登录页）
 *   meta.title    浏览器标签 / 面包屑 / 侧边菜单 三处共用这一个标题
 *   meta.icon     菜单图标（Element UI 图标类名）
 *   meta.roles    允许进入的角色（admin / viewer）；不写 = 所有登录者都能进
 *   meta.hidden   不进菜单（详情页这类只能从列表点进去的）
 *
 * ⚠️ meta.roles 只是「界面上不给入口」，真正的防越权永远在后端。
 *   这里的拦截是为了让用户别点进一个注定 403 的页面，不是为了安全。
 */
const routes = [
  {
    path: '/change-password',
    component: () => import('@/views/ChangePassword.vue'),
    meta: { title: '修改密码', hidden: true }
  },
  {
    path: '/login',
    name: 'Login',
    component: Login,
    meta: { public: true }
  },
  {
    path: '/',
    component: Layout,
    children: [
      {
        path: '',
        name: 'Home',
        component: Home,
        meta: { title: '首页', icon: 'el-icon-s-home', permission: 'survey:report:view' }
      },
      {
        path: 'questionnaire',
        name: 'QuestionnaireManage',
        component: () => import('@/views/questionnaire/QuestionnaireManage.vue'),
        // 卷子是「制作」类功能，设计文档 7.7：只有管理员能制作题库、创建/发布问卷
        meta: { title: '问卷管理', icon: 'el-icon-document', roles: ['admin'], permission: 'survey:question:manage' }
      },
      {
        path: 'question',
        name: 'QuestionManage',
        component: () => import('@/views/question/QuestionManage.vue'),
        meta: { title: '题目管理', icon: 'el-icon-edit-outline', roles: ['admin'], permission: 'survey:question:manage' }
      },
      {
        path: 'rule',
        name: 'RuleManage',
        component: () => import('@/views/rule/RuleManage.vue'),
        meta: { title: '跳转规则管理', icon: 'el-icon-share', roles: ['admin'], permission: 'survey:question:manage' }
      },
      {
        path: 'role',
        name: 'RoleManage',
        component: () => import('@/views/role/RoleManage.vue'),
        meta: { title: '答卷身份与分配', icon: 'el-icon-user', roles: ['admin'], permission: 'survey:role:manage' }
      },
      {
        path: 'roster',
        name: 'RosterManage',
        component: () => import('@/views/roster/RosterManage.vue'),
        // 名单导入与分配同样属于管理员职责；viewer 通过「答卷管理」看提交情况
        meta: { title: '名单管理', icon: 'el-icon-notebook-2', roles: ['admin'], permission: 'survey:roster:manage' }
      },
      {
        path: 'answer',
        name: 'AnswerManage',
        component: () => import('@/views/answer/AnswerManage.vue'),
        meta: { title: '答卷管理', icon: 'el-icon-search', permission: 'survey:answer:manage' }
      },
      {
        path: 'answer-spool',
        name: 'AnswerSpool',
        component: () => import('@/views/answer/AnswerSpool.vue'),
        // MQ 投递失败的交卷消息在 Redis 暂存补投，这里是监控与人工干预入口；运维性质，仅管理员可见
        meta: { title: '交卷补投', icon: 'el-icon-refresh', roles: ['admin'], permission: 'survey:spool:manage' }
      },
      {
        path: 'sys-user',
        name: 'SysUserManage',
        component: () => import('@/views/sysuser/SysUserManage.vue'),
        // 后台账号维护（谁能进管理端）。仅管理员可见：只读账号能看列表，
        // 但改角色/建账号这些写操作后端也一律拒（AdminOnly）
        meta: { title: '后台账号', icon: 'el-icon-s-custom', roles: ['admin'], permission: 'system:user:manage' }
      }
    ]
  },
  { path: '*', redirect: '/' }
]

const router = new VueRouter({
  mode: routerMode,
  base: process.env.BASE_URL,
  routes
})

/**
 * 全局前置守卫：每次页面切换都先过这一关。
 *
 * 注意它是 async 的 —— restore 要发 HTTP 请求，必须等结果出来才能决定放不放行。
 * 如果写成同步不 await，守卫会在请求还没回来时就 next()，等于没拦，
 * 这是「守卫写了但不生效」最常见的原因。
 */
router.beforeEach(async (to, from, next) => {
  // ① 先把身份补上：内存里没有、但浏览器里还有 token 时，去后端换一次。
  //
  //    这一步必须在「判断是不是公开页」【之前】。
  //    原因：在地址栏直接敲 /login 回车，是整页加载 —— Vuex 全清空，
  //    isLoggedIn 恒为 false。若先判 public，已登录的人会被当成游客放进去，
  //    于是「已登录访问 /login 自动弹回首页」永远不生效。
  if (!store.getters.isLoggedIn) {
    try {
      await store.dispatch('restore')
    } catch (e) {
      // token 被后端拒绝了。restore 里已经清掉本地 token，
      // 这里不拦不跳，交给下面统一决定去哪。
    }
  }

  // ② 公开页面（登录页）
  if (to.meta.public) {
    // 已经登录了还来登录页？送回去，免得重复登录
    if (store.getters.isLoggedIn) {
      next(store.state.user.mustChangePassword ? '/change-password' : '/')
      return
    }
    next()
    return
  }

  // ③ 有身份
  if (store.getters.isLoggedIn) {
    if (to.path === '/change-password') { next(); return }
    if (store.state.user.mustChangePassword) { next('/change-password'); return }
    // ③-a 角色是否允许进这一页。
    //      注意：手输 URL 也必须拦 —— 菜单藏起来只是不给入口，
    //      地址栏照样能敲。这也是旧系统"前端藏菜单式隔离"留下的教训。
    //      真正的越权防线在后端接口，这里只是别让用户看到一脸 403。
    if (!store.getters.canAccess(to.meta)) {
      // to.path === '/' 时不能再 next('/')，会自己跳自己死循环
      if (to.path === '/') {
        next()
        return
      }
      Message.warning('你没有访问「' + (to.meta.title || to.path) + '」的权限')
      next('/')
      return
    }
    next()
    return
  }

  // ④ 换不到身份：带着「本来想去哪」去登录页，登录成功后能原路返回
  next({ path: '/login', query: { redirect: to.fullPath } })
})

/**
 * 浏览器标签标题统一在 afterEach 设，不用每个组件自己写 document.title。
 * 用 afterEach 而不是 beforeEach：跳转被拦下来时不该改标题。
 */
router.afterEach(to => {
  document.title = to.meta.title
    ? to.meta.title + ' · 贵州省义务教育质量监测'
    : '贵州省义务教育质量监测'
})

export default router
