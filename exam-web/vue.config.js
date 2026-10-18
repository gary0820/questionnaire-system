// exam-web · vue-cli 5 配置
module.exports = {
  // 关闭保存时 lint（当前工程未装 ESLint，保持安静）
  lintOnSave: false,

  devServer: {
    // 开发端口：8090
    port: 8090,
    // 允许局域网访问（同机多端调试方便）
    host: '0.0.0.0',
    // 只让真错误弹遮罩。
    // vue-cli5 + Vue2 每次构建都会打两条 export 'default' ... not found 的 WARNING，
    // 保持 overlay: true 会把它们也当错误弹成全屏黑底遮罩，直接盖住页面。
    client: {
      overlay: { warnings: false, errors: true }
    },
    proxy: {
      // 所有 /api 请求代理到后端，避免开发期跨域
      '/api': {
        target: 'http://localhost:8190',
        changeOrigin: true
      }
    }
  }
}
