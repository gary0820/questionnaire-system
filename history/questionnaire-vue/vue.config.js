const { defineConfig } = require('@vue/cli-service')
module.exports = defineConfig({
  publicPath: './',
  transpileDependencies: true,
  devServer: {
    port: 8084,
    proxy: {
      '/api': {
        // target: 'http://localhost:8182',
        target: 'http://localhost:8182',

        changeOrigin: true,
        pathRewrite: {
          '^/api': ''
        },
      }
    }
  },
  configureWebpack: {
    resolve: {
      fallback: {
        "buffer": require.resolve("buffer"),
        "stream": require.resolve("stream-browserify")
      }
    }
  }
})
