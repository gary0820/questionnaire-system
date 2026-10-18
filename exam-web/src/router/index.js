import Vue from 'vue'
import VueRouter from 'vue-router'
import store from '@/store'
import { hasToken } from '@/utils/auth'
import Home from '@/views/Home.vue'
import Login from '@/views/Login.vue'

Vue.use(VueRouter)

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: Login,
    // public 标记让守卫知道这页不需要身份。
    // 写在 meta 里而不是靠 if (path === '/login') 硬编码 ——
    // 以后加「忘记密码」「公告页」时只需打标记，守卫一行都不用改。
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    name: 'Home',
    component: Home,
    meta: { title: '答卷' }
  },
  // 兜底：学生手输了个错地址，别给他一张白屏
  {
    path: '*',
    redirect: '/'
  }
]

const router = new VueRouter({
  mode: 'history',
  base: process.env.BASE_URL,
  routes
})

router.beforeEach(async (to, from, next) => {
  // ① 先补身份，这一步必须在所有判断之前。
  //
  // 刷新页面时 Vuex 是空的（内存嘛），而 token 还在 localStorage 里。
  // 若不先恢复，isLoggedIn 恒为 false —— 已经登录的人在地址栏敲 /login，
  // 会被当成「没登录」乖乖留在登录页，看起来像登录状态丢了。
  // 这个 bug 从界面上完全看不出来，只有手动敲地址才会暴露。
  if (!store.getters.isLoggedIn && hasToken()) {
    try {
      await store.dispatch('restore')
    } catch (e) {
      // token 过期 / 被吊销 / 伪造。
      // store.restore 内部已经 removeToken 了，这里只需让流程继续往下走，
      // 下面那个 !loggedIn 分支会把他送到登录页。
    }
  }

  const loggedIn = store.getters.isLoggedIn

  // ② 公开页：已登录就没必要再看登录页，直接送回答题页
  if (to.meta.public) {
    return loggedIn ? next('/') : next()
  }

  // ③ 需要身份但没有 → 去登录页，并记住原本想去哪
  if (!loggedIn) {
    // 目标是首页时不带 redirect，免得地址栏出现 /login?redirect=%2F 这种噪声
    return next({
      path: '/login',
      query: to.fullPath === '/' ? {} : { redirect: to.fullPath }
    })
  }

  next()
})

router.afterEach(to => {
  document.title = (to.meta.title ? to.meta.title + ' · ' : '') + '贵州省义务教育质量监测'
})

export default router
