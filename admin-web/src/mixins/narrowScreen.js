/**
 * 全局窄屏标记：≤768px 时 narrowScreen = true（与抽屉/全局兜底同一根断点）。
 * 参考 exam-system-v2 的做法（窄屏隐藏表格次要列），但 el-table 用 CSS
 * 隐藏 th/td 会残留 colgroup 宽度（空列），所以这里用数据驱动 + 模板里
 * v-if="!narrowScreen" 直接不渲染次要列，el-table 自动重排。
 * 在 main.js 里 Vue.mixin 全局注册，所有视图模板可直接使用。
 */
export default {
  data() {
    return {
      narrowScreen: false
    }
  },
  created() {
    // SSR/测试环境兜底：没有 window 直接按宽屏处理
    if (typeof window === 'undefined' || !window.matchMedia) return
    const mq = window.matchMedia('(max-width: 768px)')
    this.narrowScreen = mq.matches
    // 旧浏览器（iOS 13 前）只有 addListener；现代浏览器用 addEventListener
    const onChange = (e) => { this.narrowScreen = e.matches }
    if (mq.addEventListener) {
      mq.addEventListener('change', onChange)
      this.$once('hook:destroyed', () => mq.removeEventListener('change', onChange))
    } else if (mq.addListener) {
      mq.addListener(onChange)
      this.$once('hook:destroyed', () => mq.removeListener(onChange))
    }
  }
}
