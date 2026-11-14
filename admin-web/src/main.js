import Vue from 'vue'
import ElementUI from 'element-ui'
import 'element-ui/lib/theme-chalk/index.css'

// 全局移动适配：全部规则包在 @media 里，宽屏无副作用。
// 弹层挂在 body 上，scoped 样式够不着，必须全局引入。
import './styles/mobile.css'

import App from './App.vue'
import router from './router'
import store from './store'
import permission from './directives/permission'
import narrowScreen from './mixins/narrowScreen'

Vue.use(ElementUI)
Vue.directive('permission', permission)
// 全局窄屏标记（≤720px）：表格次要列在模板里用 v-if="!narrowScreen" 不渲染
Vue.mixin(narrowScreen)
Vue.config.productionTip = false

// 旧电脑上，抛错的定时器 / 渲染循环会让同一条异常无限叠加提示 DOM，最终把
// 页面拖到无响应（与 exam-web 同款处理）。
// 兜底层自己带 finished 防重入：应用挂载后 finished=true，这里再调也不生效。
Vue.config.errorHandler = function (err, vm, info) {
  console.error('[admin-web] 未捕获异常（' + info + '）:', err)
  if (window.__adminBootFail && !(err && typeof err === 'object' && err.status !== undefined)) {
    window.__adminBootFail('页面运行出现异常。请刷新重试；仍无法使用时，请改用 Chrome 或 Edge 最新版。')
  }
}

new Vue({
  router,
  store,
  render: h => h(App)
}).$mount('#app')

// 应用挂载成功：移除 index.html 的加载兜底层，取消 15 秒超时误报
if (window.__adminBootReady) {
  window.__adminBootReady()
}
