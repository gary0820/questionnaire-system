import 'core-js/stable'
import 'regenerator-runtime/runtime'
import Vue from 'vue'
import App from './App.vue'
import router from './router'
import ElementUI from 'element-ui';
import 'element-ui/lib/theme-chalk/index.css';

// 检查浏览器兼容性
if (!window.localStorage || !window.Proxy || !Array.prototype.includes) {
  document.body.innerHTML = `
    <div style="display: flex; flex-direction: column; align-items: center; justify-content: center; height: 100vh; font-family: sans-serif; text-align: center; background-color: #f5f7fa; color: #333;">
      <h1 style="color: #F56C6C; margin-bottom: 20px;">您的浏览器版本过低</h1>
      <p style="font-size: 18px; line-height: 1.6;">本系统使用了最新的Web技术，您的浏览器可能无法正常运行。</p>
      <p style="font-size: 16px; color: #666; margin-bottom: 30px;">为了保证您的数据安全和使用体验，请更换以下浏览器访问：</p>
      <div style="display: flex; gap: 20px;">
        <div style="padding: 15px; background: white; border-radius: 8px; box-shadow: 0 2px 12px 0 rgba(0,0,0,0.1);">
          <strong>Chrome (谷歌浏览器)</strong>
        </div>
        <div style="padding: 15px; background: white; border-radius: 8px; box-shadow: 0 2px 12px 0 rgba(0,0,0,0.1);">
          <strong>Edge (微软浏览器)</strong>
        </div>
        <div style="padding: 15px; background: white; border-radius: 8px; box-shadow: 0 2px 12px 0 rgba(0,0,0,0.1);">
          <strong>Firefox (火狐浏览器)</strong>
        </div>
      </div>
    </div>
  `;
  throw new Error("Browser not supported");
}

Vue.config.productionTip = false

Vue.use(ElementUI)

if (typeof window !== 'undefined' && window.__IE_FALLBACK__) {
  try {
    var appEl = document.getElementById('app');
    if (appEl) appEl.setAttribute('data-mounted', '1');
  } catch (e) {}
} else {
  new Vue({
    router,
    render: function(h) { return h(App) }
  }).$mount('#app')
}
