import Vue from 'vue'

// 必须早于所有 .vue：Element UI 官方样式要先落地，业务组件样式才能稳定覆盖它。
import './element'

// 全局移动兜底：弹层（dialog/message-box）挂在 body 上，scoped 样式够不着。
// 全部规则包在 @media 里，宽屏无副作用。
import './styles/mobile.css'

import App from './App.vue'
import router from './router'
import store from './store'
import { toastOnce } from './utils/request'

Vue.config.productionTip = false

// 旧电脑上，抛错的定时器 / 渲染循环会让同一条异常无限叠加提示 DOM，最终把
// 页面拖到无响应。统一走 toastOnce：同文案 5 秒去重、1 秒最多 3 条。
Vue.config.errorHandler = function (err, vm, info) {
  console.error('[exam-web] 未捕获异常（' + info + '）:', err)
  // 请求拦截器已经给出具体提示，并给错误挂了 status；这里不要再叠一条泛化提示。
  if (err && typeof err === 'object' && err.status !== undefined) return
  toastOnce('error', '页面出现异常，请刷新重试')
}

const app = new Vue({
  router,
  store,
  render: h => h(App)
}).$mount('#app')

if (window.__examBootReady) {
  window.__examBootReady()
}

export default app
