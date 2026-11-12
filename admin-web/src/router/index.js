import Vue from 'vue'
import VueRouter from 'vue-router'
import { Message } from 'element-ui'
import Layout from '@/layout/Layout.vue'
import Login from '@/views/Login.vue'
import store from '@/store'
import { routerMode } from '@/utils/deployment'
import { buildMenuRouteDefinitions, flattenMenuItems, menuRoutesSignature } from '@/utils/menuRoutes.mjs'

Vue.use(VueRouter)

const componentWhitelist = {
  Home: () => import('@/views/Home.vue'),
  QuestionnaireManage: () => import('@/views/questionnaire/QuestionnaireManage.vue'),
  QuestionManage: () => import('@/views/question/QuestionManage.vue'),
  RuleManage: () => import('@/views/rule/RuleManage.vue'),
  RoleManage: () => import('@/views/role/RoleManage.vue'),
  RosterManage: () => import('@/views/roster/RosterManage.vue'),
  AnswerManage: () => import('@/views/answer/AnswerManage.vue'),
  AnswerSpool: () => import('@/views/answer/AnswerSpool.vue'),
  SysUserManage: () => import('@/views/sysuser/SysUserManage.vue'),
  SysRoleManage: () => import('@/views/sysrole/SysRoleManage.vue'),
  SysMenuManage: () => import('@/views/sysmenu/SysMenuManage.vue')
}

export const constantRoutes = [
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
]

function createRouter () {
  return new VueRouter({
    mode: routerMode,
    base: process.env.BASE_URL,
    routes: constantRoutes
  })
}

const router = createRouter()

let addedRouteNames = []
let dynamicReady = false
let dynamicSignature = ''

export function buildDynamicRoutes (menus) {
  return buildMenuRouteDefinitions(menus, Object.keys(componentWhitelist)).map(route => {
    const { componentName, ...definition } = route
    return { ...definition, component: componentWhitelist[componentName] }
  })
}

export function addDynamicRoutes (menus) {
  const signature = menuRoutesSignature(menus)
  if (dynamicReady && dynamicSignature === signature) return false
  if (dynamicReady) resetDynamicRoutes()
  for (const route of buildDynamicRoutes(menus)) {
    const parentName = 'Layout_' + route.meta.menuId
    router.addRoute({
      path: route.path === '' ? '/' : '/' + route.path,
      name: parentName,
      component: Layout,
      children: [{
        path: '',
        name: route.name,
        component: route.component,
        meta: route.meta
      }]
    })
    addedRouteNames.push(parentName)
  }
  router.addRoute({ path: '*', name: 'NotFound', redirect: '/' })
  addedRouteNames.push('NotFound')
  dynamicReady = true
  dynamicSignature = signature
  return true
}

export function resetDynamicRoutes () {
  // Vue Router 3 没有 removeRoute，重建 matcher 才能同时清掉动态路由和兜底路由。
  router.matcher = createRouter().matcher
  addedRouteNames = []
  dynamicReady = false
  dynamicSignature = ''
}

router.beforeEach(async (to, from, next) => {
  if (!store.getters.isLoggedIn) {
    resetDynamicRoutes()
    try {
      await store.dispatch('restore')
    } catch (e) {
      // token 无效时 restore 已清理本地凭证，下面统一跳登录页。
    }
  }

  if (to.meta.public) {
    if (store.getters.isLoggedIn) {
      next(store.state.user.mustChangePassword ? '/change-password' : '/')
      return
    }
    next()
    return
  }

  if (store.getters.isLoggedIn) {
    if (to.path === '/change-password') {
      next()
      return
    }
    if (store.state.user.mustChangePassword) {
      next('/change-password')
      return
    }
    if (addDynamicRoutes(store.state.user.menus)) {
      next({ path: to.fullPath, replace: true })
      return
    }
    const visibleMenus = flattenMenuItems(store.state.user.menus)
    const home = visibleMenus.find(item => item.path === '/')
    const landingPath = home ? '/' : (visibleMenus[0] ? visibleMenus[0].path : '/change-password')
    if (to.matched.length === 0 || to.matched.some(record => record.name === 'NotFound')) {
      if (to.path === '/') {
        next()
      } else {
        Message.warning('你没有访问「' + to.path + '」的权限')
        next(landingPath)
      }
      return
    }
    if (!store.getters.canAccess(to.meta)) {
      Message.warning('你没有访问「' + (to.meta.title || to.path) + '」的权限')
      next(landingPath)
      return
    }
    next()
    return
  }

  next({ path: '/login', query: { redirect: to.fullPath } })
})

router.afterEach(to => {
  document.title = to.meta.title
    ? to.meta.title + ' · 贵州省义务教育质量监测'
    : '贵州省义务教育质量监测'
})

export default router
