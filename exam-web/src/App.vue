<template>
  <div id="app">
    <router-view />
  </div>
</template>

<script>
export default {
  name: 'App'
}
</script>

<style>
html, body, #app {
  height: 100%;
  margin: 0;
  padding: 0;
}

html {
  -webkit-text-size-adjust: 100%;
  text-size-adjust: 100%;
}

body {
  background: #f2f6fc;
  color: #303133;
  font-family: "Microsoft YaHei", "PingFang SC", Arial, sans-serif;
  overflow-x: hidden;
  -webkit-tap-highlight-color: rgba(47, 107, 255, 0.12);
}

button,
input,
textarea,
select {
  font-family: inherit;
}

/* 刘海屏横屏时给左右内容留安全区；不支持 env() 的旧浏览器会忽略该声明。 */
#app {
  padding-left: env(safe-area-inset-left);
  padding-right: env(safe-area-inset-right);
}
</style>
