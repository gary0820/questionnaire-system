// admin-web · vue-cli 5 配置
module.exports = {
  // 关闭保存时 lint（当前工程未装 ESLint，保持安静）
  lintOnSave: false,

  devServer: {
    // 开发端口：8091
    port: 8091,
    // 允许局域网访问（同机多端调试方便）
    host: '0.0.0.0',
    // 编译遮罩：只对「错误」弹全屏，警告不弹。
    //
    // 为什么必须这样配：vue-cli 5 + Vue 2 会为每个带 <style scoped> 的 .vue
    // 报一条 `export 'default' (imported as 'style0') was not found` 警告 ——
    // 这是已知的、无害的（样式照常生效）。但 overlay 设为 true 时，
    // 警告也会弹全屏红色遮罩，把整个页面盖住，开发时几乎没法看界面。
    // 关掉 warnings 只影响遮罩，警告本身仍会打在终端和 console 里。
    client: { overlay: { errors: true, warnings: false } },
    proxy: {
      // 所有 /api 请求代理到后端，避免开发期跨域
      '/api': {
        target: 'http://localhost:8190',
        changeOrigin: true
      }
    }
  }
}
