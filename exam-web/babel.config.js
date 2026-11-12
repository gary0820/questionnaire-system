module.exports = {
  presets: [
    ['@vue/cli-plugin-babel/preset', {
      polyfills: [
        'es.array.from',
        'es.array.iterator',
        'es.object.assign',
        'es.promise',
        'es.promise.finally',
        'es.set',
        'es.map',
        'es.weak-map',
        'es.weak-set',
        'es.symbol'
      ]
    }]
  ]
}
