module.exports = {
  presets: [
    ['@vue/cli-plugin-babel/preset', {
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
