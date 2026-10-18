import Vue from 'vue'
import Vuex from 'vuex'
import { login as loginApi, logout as logoutApi, fetchMe } from '@/api/auth'
import { setToken, removeToken, hasToken } from '@/utils/auth'

Vue.use(Vuex)

export default new Vuex.Store({
  state: {
    // 当前登录者，null 表示「身份还没确认」。
    // 故意不持久化：它是 token 换来的结果，token 才是唯一凭证。
    user: null
  },

  getters: {
    isLoggedIn: state => !!state.user,
    displayName: state =>
      state.user ? (state.user.realName || state.user.username) : '',
    isAdmin: state => !!state.user && state.user.role === 'admin',

    /**
     * 身份描述：角色 + 管辖范围，例如「管理员 · 全省」「区县级 · 云岩区」。
     *
     * 放在 getter 里而不是各组件各写一遍：顶栏和首页都要显示它，
     * 两处各写一份的话，将来加一个角色（比如校级）必然只改一处、漏掉另一处。
     * 派生数据集中算一次，是 Vuex getter 的典型用法。
     */
    identityText: state => {
      const u = state.user
      if (!u) {
        return '未登录'
      }
      if (u.role === 'admin') {
        return '管理员 · 全省'
      }
      const labels = { province: '省级', city: '市级', county: '区县级', school: '学校' }
      const base = labels[u.scopeType] || u.scopeType || '范围未知'
      // 省级账号的 scope_value 是空的；其余级别按约定必须有值
      return u.scopeType === 'province'
        ? base + ' · 全省'
        : base + ' · ' + (u.scopeValue || '未配置')
    },

    /**
     * 能不能进某个页面 —— 菜单过滤和路由守卫共用这一个判断。
     *
     * 用法：store.getters.canAccess(route.meta)
     *
     * meta.roles 的每一项既可以是「角色」（admin / viewer），
     * 也可以是「数据范围」（province / city / county / school），
     * 因为设计文档里的权限是按这两个维度交叉定义的：
     *   管理员        → 全部功能
     *   省级 viewer   → 全省的统计、分析、导出
     *   市/区 viewer  → 本辖区的统计、分析、导出
     *
     * 不写 meta.roles = 所有登录者都能进（比如数据看板）。
     */
    canAccess: state => meta => {
      const u = state.user
      if (!u) {
        return false
      }
      // 管理员全权（这是 7 项拍板决策之一，不是默认值）
      if (u.role === 'admin') {
        return true
      }
      const need = meta && Array.isArray(meta.roles) ? meta.roles : null
      if (!need || need.length === 0) {
        return true
      }
      return need.some(t => t === u.role || t === u.scopeType)
    }
  },

  mutations: {
    // mutation 只做同步赋值。异步和副作用一律放 action ——
    // 这是 Vuex 的硬规矩，不是风格问题：devtools 靠这个才能画出时间线。
    SET_USER (state, user) {
      state.user = user
    },
    CLEAR_USER (state) {
      state.user = null
    }
  },

  actions: {
    async login ({ commit }, form) {
      const data = await loginApi(form)
      // 把 token 摘出来单独存：/auth/me 返回的 LoginUser 里没有 token，
      // 不摘的话 store.user 会随「刚登录 / 刷新后」两种路径长出不同结构。
      const { token, ...user } = data
      setToken(token)
      commit('SET_USER', user)
      return user
    },


    /**
     * 刷新页面后恢复身份。
     * 浏览器里 token 还在，Vuex 却空了 —— 这是唯一需要「补」的时刻。
     * 两道短路：内存里已有就不发请求；连 token 都没有就更不该发。
     */
    async restore ({ state, commit }) {
      if (state.user) {
        return state.user
      }
      if (!hasToken()) {
        return null
      }
      // 带 skipAuthRedirect：这是「探测」，401 是正常结果之一，
      // 不该让 request.js 抢着整页跳走，跳哪由路由守卫决定。
      let user
      try {
        user = await fetchMe({ skipAuthRedirect: true })
      } catch (e) {
        // 后端明确拒绝了这个 token（过期 / 被吊销 / 伪造）→ 它已经没用了，必须清掉。
        // 不清的后果：每次刷新都要白发一次 /auth/me 才能再次发现它失效，
        // 而且 localStorage 里长期躺着一个假凭证，排查问题时会误导人。
        removeToken()
        throw e
      }
      commit('SET_USER', user)
      return user
    },

    /**
     * 登出：先请后端吊销会话，再清本地。
     * finally 是关键 —— 后端挂了、网络断了，本地也必须清干净，
     * 否则用户永远退不出去，只能去清浏览器缓存。
     */
    async logout ({ commit }) {
      try {
        await logoutApi()
      } finally {
        removeToken()
        commit('CLEAR_USER')
      }
    }
  }
})
