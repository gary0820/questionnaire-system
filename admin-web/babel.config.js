module.exports = {
  presets: [
    ['@vue/cli-plugin-babel/preset', {
      // 定点 polyfill（与 exam-web 同一份清单）：旧内核只缺这几个 API，
      // 全量 core-js 会白拖 200KB。echarts/element-ui 内部用到 Promise/Map/Set/Symbol，
      // 这些不靠 usage 检测（Vue/Element 的动态用法静态识别不到），必须显式列出。
      polyfills: [
        'es.array.from',
        'es.array.find',
        'es.array.find-index',
        'es.array.iterator',
        'es.object.assign',
        'es.number.is-finite',
        'es.number.is-nan',
        'es.promise',
        'es.promise.finally',
        'es.set',
        'es.map',
        'es.weak-map',
        'es.weak-set',
        'es.symbol',
        'es.string.includes',
        'es.string.starts-with',
        'es.string.ends-with'
      ]
    }]
  ]
}
