<template>
  <div class="not-found">
    <div class="not-found__code">404</div>
    <p class="not-found__text">页面不存在，或你没有访问权限</p>
    <el-button type="primary" size="small" @click="goBack">返回可访问页面</el-button>
  </div>
</template>

<script>
/**
 * 兜底路由页面。
 *
 * ⚠️ 这里必须是「组件」而不是 redirect：曾经写成 { path:'*', redirect:'/' }，
 * 当登录角色没有「首页」菜单时 '/' 根本没有注册，redirect 会指向自己 →
 * vue-router 在 matchRoute 阶段无限递归，直接 Maximum call stack size exceeded，
 * 连路由守卫都进不去。有 component 就不会再解析 redirect。
 */
export default {
  name: 'NotFoundView',
  methods: {
    goBack () {
      this.$router.replace('/')
    }
  }
}
</script>

<style scoped>
.not-found {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #5a6a85;
}
.not-found__code {
  font-size: 64px;
  font-weight: 700;
  color: #c7d2e4;
  letter-spacing: 4px;
}
.not-found__text {
  margin: 8px 0 20px;
  font-size: 14px;
}
</style>
