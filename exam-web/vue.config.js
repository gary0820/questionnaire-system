// exam-web · vue-cli 5 配置
const path = require('path')

const resolve = dir => path.resolve(__dirname, dir)

module.exports = {
  publicPath: process.env.NODE_ENV === 'production' ? '/questionnaire/' : '/',
  productionSourceMap: false,

  // 关闭保存时 lint（当前工程未装 ESLint，保持安静）
  lintOnSave: false,

  devServer: {
    // 开发端口：8090
    port: 8090,
    // 允许局域网访问（同机多端调试方便）
    host: '0.0.0.0',
    // 路由用的是 history 模式，必须开回退：
    // 否则直接访问 /demo、/login 这类深链接会 404（只有 / 能进）。
    // 生产使用 hash 路由，OSS 不需要 history 深链接回退。
    historyApiFallback: true,
    // 只让真错误弹遮罩（style0 那条已知警告已由 chainWebpack 的
    // ignore-style-warnings 插件过滤，保留 warnings: false 防止别的构建噪音弹遮罩）。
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
  },

  chainWebpack: config => {
    /**
     * @shared 指向仓库根的 web-shared/ —— 题型渲染器在那里，
     * 与 admin-web 共用同一份实现（后台的题目预览、答卷详情靠它）。
     *
     * 用别名而不是复制文件：复制两份必然漂移，
     * 「后台预览正常、考生端错位」这类问题排查代价极高。
     */
    config.resolve.alias.set('@shared', resolve('../web-shared'))

    /**
     * web-shared 在 src 之外，默认不过 babel。
     * 不过 babel 的后果：语法保持原样进入打包结果，
     * 机房那些没更新的浏览器（老 Chrome / 国产内核）可能直接白屏。
     */
    config.module.rule('js').include.add(resolve('../web-shared'))

    // 过滤 vue-style-loader 的已知噪音警告，原因见 admin-web 同名配置
    // （vue-loader 15 + vue-style-loader 4 + webpack 5 的固有声纹，无害）。
    config.plugin('ignore-style-warnings').use({
      apply(compiler) {
        compiler.hooks.compilation.tap('IgnoreStyleWarnings', compilation => {
          compilation.hooks.afterSeal.tap('IgnoreStyleWarnings', () => {
            compilation.warnings = compilation.warnings.filter(
              w => !/imported as 'style\d+'/.test(w.message)
            )
          })
        })
      }
    })
  }
}
