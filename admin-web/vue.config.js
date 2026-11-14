// admin-web · vue-cli 5 配置
const path = require('path')

const resolve = dir => path.resolve(__dirname, dir)

module.exports = {
  publicPath: process.env.NODE_ENV === 'production' ? '/questionnairemanager/' : '/',
  productionSourceMap: false,

  /**
   * axios 1.x 的浏览器构建仍包含 const、箭头函数和解构等现代语法；
   * echarts 5 / zrender 的 lib 也是 ES6+（class、箭头函数）。
   * 默认 node_modules 不过 Babel，旧浏览器（IE10 / Chromium 49）加载 vendor 时
   * 直接语法报错白屏。只转译这三个包，避免把整个依赖树拖进 Babel。
   */
  transpileDependencies: ['axios', 'echarts', 'zrender'],

  // 关闭保存时 lint（当前工程未装 ESLint，保持安静）
  lintOnSave: false,

  devServer: {
    // 开发端口：8091
    port: 8091,
    // 允许局域网访问（同机多端调试方便）
    host: '0.0.0.0',
    // 路由是 history 模式，必须开回退：否则直接访问 /dev/components
    // 这类深链接会 404。生产使用 hash 路由，不依赖源站回退。
    historyApiFallback: true,
    // 编译遮罩：只对「错误」弹全屏，警告不弹（style0 那条已知警告已由
    // chainWebpack 的 ignore-style-warnings 插件过滤，其余警告仍打在终端里）。
    client: { overlay: { errors: true, warnings: false } },
    proxy: {
      // 所有 /api 请求代理到后端，避免开发期跨域
      '/api': {
        target: process.env.SURVEY_API_TARGET || 'http://localhost:8190',
        changeOrigin: true
      }
    }
  },

  chainWebpack: config => {
    /**
     * @shared 指向仓库根的 web-shared/。
     *
     * 后台有两处必须和考生端长得一模一样：
     *   · 题库管理的「题目预览」
     *   · 数据查询的「答卷详情」
     * 所以它与 exam-web 共用同一份渲染器，不复制。
     */
    config.resolve.alias.set('@shared', resolve('../web-shared'))

    /**
     * ⚠️ 不要给 js 规则追加 include.add(web-shared)！
     *
     * webpack 的 include 与 exclude 同时存在时，文件必须同时满足两者：
     * include 只有 web-shared 一项后，src 下所有业务 .vue/.js 都不再匹配，
     * 全部绕过 Babel —— 产物保留 const / 箭头函数 / 方法简写，legacy 包
     * 在 IE10 / Chromium 49 上解析阶段直接白屏（check-legacy-dist.cjs 曾抓到
     * 14 个 chunk 非 ES5）。
     *
     * web-shared 在 node_modules 之外，默认 exclude（node_modules）不会命中它，
     * Babel 本来就会处理，无需 include。transpileDependencies（axios/echarts/
     * zrender）也依赖默认 exclude 机制生效，同样不能动 include。
     * 与 exam-web 同名配置保持一致。
     */

    /**
     * 过滤 vue-style-loader 的已知噪音警告。
     *
     * 背景：vue-loader 15 给每个 <style> 生成 `import style0 from '...?vue&type=style...'`，
     * 而 vue-style-loader 的生成模块只在 CSS Modules（content.locals）时才赋
     * module.exports —— 普通样式模块没有任何导出，webpack 5 严格 ESM 检查便报
     * `export 'default' (imported as 'style0') was not found`。纯噪音：
     * 这个导入值只在 CSS Modules 场景被用到，样式照常注入。
     *
     * 为什么不用 webpack 5 的 ignoreWarnings：它只作用于 compilation.getWarnings()，
     * 而 vue-cli 构建期的 friendly-errors 插件直接读 compilation.warnings 原始数组
     * （绕过了过滤），这里改为 seal 后原地剔除，dev / build 两种输出都干净。
     */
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
