import Vue from 'vue'
import Vuex from 'vuex'
import { login as loginApi, logout as logoutApi, fetchProfile, selectQuestionnaire as selectQuestionnaireApi } from '@/api/exam'
import { setToken, removeToken, hasToken } from '@/utils/auth'

Vue.use(Vuex)

export default new Vuex.Store({
  state: {
    // 当前答卷者，null 表示「身份还没确认」。
    // 故意不持久化：它是 token 换来的结果，token 才是唯一凭证。
    // —— 为什么不干脆把 profile 也存 localStorage 图个省事：
    //    存了就等于允许「前端自己说了算我是谁」，改一下 localStorage 就能冒充别人答卷。
    profile: null
  },

  getters: {
    isLoggedIn: state => !!state.profile,

    displayName: state =>
      // username 是 2026-10-20 晚改回来的（exam_user.username，
      // 中间短暂叫过 loginAccount），没填姓名时才轮到它顶上
      state.profile ? (state.profile.realName || state.profile.username) : '',

    /** 应填问卷 id —— 后面进答题页要拿它去拉题目 */
    questionnaireId: state => (state.profile ? state.profile.questionnaireId : null),

    /** 问卷显示名 —— 首页优先显示它，问卷被下线时前端降级用 id */
    questionnaireName: state => (state.profile ? state.profile.questionnaireName : ''),

    /**
     * 角色显示名，如「小学学生」。
     *
     * 2026-10-20：原先叫 audienceText，靠前端一张 { student: '学生', … } 的表翻译。
     * 现在角色（含学段）已经是数据库里的一行，中文名就在 exam_role.name 里，
     * 后端随登录/档案接口一起返回 roleName —— 前端不再需要维护映射，
     * 后台新增一个角色也不用发版。
     */
    roleText: state => {
      const p = state.profile
      if (!p) {
        return ''
      }
      return p.roleName || p.roleCode || ''
    },

    /**
     * 顶栏那一行身份：例如「贵阳市第一中学 · 八年级 · 张伟」。
     *
     * 放 getter 而不是各组件各拼一遍：答题页和交卷页都要显示，
     * 两处各写一份，将来加个「班级」字段必然只改一处、漏掉另一处。
     */
    identityText: state => {
      const p = state.profile
      if (!p) {
        return '未登录'
      }
      return [p.schoolName, p.grade, p.realName].filter(Boolean).join(' · ')
    }
  },

  mutations: {
    // mutation 只做同步赋值。异步和副作用一律放 action ——
    // 这是 Vuex 的硬规矩，不是风格问题：devtools 靠这个才能画出时间线。
    SET_PROFILE (state, profile) {
      state.profile = profile
    },
    CLEAR_PROFILE (state) {
      state.profile = null
    }
  },

  actions: {
    async login ({ commit }, form) {
      const data = await loginApi(form)
      // 把 token 摘出来单独存：/exam/me 返回的档案里没有 token，
      // 不摘的话 store.profile 会随「刚登录 / 刷新后」两种路径长出不同结构，
      // 组件里写 profile.token 今天有值明天 undefined。
      const { token, ...profile } = data
      setToken(token)
      commit('SET_PROFILE', profile)
      return profile
    },

    /**
     * 选定本次要答的问卷。
     *
     * 选完之后必须刷新一次 profile：questionnaireId 是后端写进 Redis 会话的，
     * 而前端的 profile 是登录时那份快照 —— 不刷新的话 store 里 questionnaireId
     * 一直是 null，路由守卫会以为"还没选卷"，把人又踢回选卷页，
     * 表现就是「点了开始答题，页面又弹回来」。
     */
    async selectQuestionnaire ({ commit, dispatch }, questionnaireId) {
      const selected = await selectQuestionnaireApi(questionnaireId)
      // 用最新的档案覆盖：questionnaireId / questionnaireName 以服务端的为准
      const profile = await dispatch('restore', { force: true })
      return { selected, profile }
    },

    /**
     * 刷新页面后恢复身份。
     * 浏览器里 token 还在，Vuex 却空了 —— 这是唯一需要「补」的时刻。
     * 两道短路：内存里已有就不发请求；连 token 都没有就更不该发。
     */
    async restore ({ state, commit }, options) {
      // force = true：强制重新拉一次档案。
      // 「选定问卷」后要用它把新的 questionnaireId 拉回来 ——
      // 登录时那份快照里 questionnaireId 恒为 null，不刷新就一直看不到选中的卷。
      const force = options && options.force
      if (state.profile && !force) {
        return state.profile
      }
      if (!hasToken()) {
        return null
      }
      let profile
      try {
        profile = await fetchProfile({ skipAuthRedirect: true, authProbe: true })
      } catch (e) {
        // 后端明确拒绝了这个 token（过期 / 被吊销 / 伪造）→ 它已经没用了，必须清掉。
        // 不清的后果：每次刷新都要白发一次请求才能再次发现它失效，
        // 而且 localStorage 里长期躺着一个假凭证，排查问题时会误导人。
        removeToken()
        throw e
      }
      commit('SET_PROFILE', profile)
      return profile
    },

    /**
     * 登出：先请后端吊销会话，再清本地。
     * finally 是关键 —— 后端挂了、网络断了，本地也必须清干净，
     * 否则学生永远退不出去，下一节课接着用这台电脑就还是他的身份。
     *
     * catch 里什么也不做也是刻意的：登出失败只有一种可能 ——
     * token 本来就过期了，那更要安静地清掉走人，不该弹「登录已过期」吓人。
     */
    async logout ({ commit }) {
      try {
        await logoutApi()
      } catch (e) {
        // 故意吞掉：失败原因对用户没有意义，反正本地都要清
      } finally {
        removeToken()
        commit('CLEAR_PROFILE')
      }
    }
  }
})
