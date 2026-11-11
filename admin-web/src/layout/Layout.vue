<template>
  <el-container class="layout">
    <!-- ============ 左侧菜单 ============ -->
    <el-aside :width="isCollapse ? '64px' : '220px'" class="aside">
      <div class="logo">
        <span class="logo-mark">贵</span>
        <span v-show="!isCollapse" class="logo-text">{{ demo ? '质量监测·演示' : '质量监测' }}</span>
      </div>

      <!--
        :default-active 绑当前路由 —— 刷新页面后菜单高亮能自动对上，
        不需要额外写「根据路径算高亮」的代码。

        router 属性让 el-menu 自己调 $router.push(index)，
        省掉给每个菜单项写 @click。
      -->
      <el-menu
        :default-active="$route.path"
        :collapse="isCollapse"
        :collapse-transition="false"
        background-color="#2b3a4a"
        text-color="#c3ccd8"
        active-text-color="#ffffff"
        router
      >
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <i :class="m.icon"></i>
          <span slot="title">{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <!-- ============ 顶栏 ============ -->
      <el-header height="56px" class="header">
        <div class="header-left">
          <i
            class="collapse-btn"
            :class="isCollapse ? 'el-icon-s-unfold' : 'el-icon-s-fold'"
            @click="isCollapse = !isCollapse"
          ></i>

          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="$route.path !== '/'">
              {{ $route.meta.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <!-- 把自己的权限范围常驻显示出来：这套系统的数据是分级的，
               用户随时看得见「我现在是哪一级」比事后解释有用得多。 -->
          <el-tag size="small" type="info" class="scope-tag">{{ identityText }}</el-tag>

          <el-dropdown trigger="click" @command="onCommand">
            <span class="user">
              <i class="el-icon-user-solid"></i>
              {{ displayName || '—' }}
              <i class="el-icon-arrow-down"></i>
            </span>
            <el-dropdown-menu slot="dropdown">
              <el-dropdown-item disabled>{{ identityText }}</el-dropdown-item>
              <el-dropdown-item command="password">修改密码</el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </el-dropdown>
        </div>
      </el-header>

      <!-- ============ 主内容区 ============ -->
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script>
export default {
  name: 'LayoutView',

  data() {
    return {
      isCollapse: false,
      demo: process.env.VUE_APP_PERMISSION_DEMO === 'true'
    }
  },

  computed: {
    /**
     * 从路由表生成菜单 —— 只维护一份数据。
     *
     * 为什么不另写一个 menu 数组：菜单和路由写两份，加页面时必然有人只改一边，
     * 结果是「菜单点进去 404」或「页面能访问但菜单上看不见」。
     * 让菜单直接长在路由表上，物理上不可能不同步。
     *
     * 约定：子路由的 meta.title 有值才进菜单；meta.hidden 为 true 的（比如详情页）不进；
     * meta.roles 不包含当前身份的不进（viewer 看不到「问卷管理」等制作类菜单）。
     */
    menus() {
      const root = this.$router.options.routes.find(r => r.path === '/' && r.children)
      if (!root) {
        return []
      }
      const prefix = root.path === '/' ? '' : root.path
      return root.children
        .filter(c => c.meta && c.meta.title && !c.meta.hidden)
        // 这里和路由守卫用的是同一个判断（store.getters.canAccess），
        // 所以永远不会出现「菜单里有、点进去被踢」的错位。
        .filter(c => this.$store.getters.canAccess(c.meta))
        .map(c => ({
          // 子路由 path 为空串表示「父路径本身」，拼出来就是 '/'
          path: prefix + '/' + (c.path || ''),
          title: c.meta.title,
          icon: c.meta.icon || 'el-icon-menu'
        }))
    },

    // 顶栏显示的名字与身份描述都来自 store 的 getter，组件里不重复算
    displayName() {
      return this.$store.getters.displayName
    },
    identityText() {
      return this.$store.getters.identityText
    }
  },

  methods: {
    async onCommand(cmd) {
      if (cmd === 'password') { this.$router.push('/change-password'); return }
      if (cmd !== 'logout') {
        return
      }
      try {
        await this.$confirm('确定退出登录吗？', '提示', { type: 'warning' })
      } catch (e) {
        return // 点了取消
      }

      // 先让后端吊销 Redis 里的会话，再跳登录页。
      // 顺序反了的话，跳转后 token 已被删、吊销请求发不出去，
      // 那个 token 在剩下的有效期内仍然能被人拿去做请求。
      await this.$store.dispatch('logout')
      this.$router.replace('/login')
    }
  }
}
</script>

<style scoped>
.layout {
  height: 100vh;
}

/* ---------- 侧边栏 ---------- */
.aside {
  background: #2b3a4a;
  transition: width 0.2s;
  overflow-x: hidden;
}

.logo {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 18px;
  color: #fff;
  white-space: nowrap;
  overflow: hidden;
}

.logo-mark {
  flex: none;
  width: 28px;
  height: 28px;
  line-height: 28px;
  text-align: center;
  border-radius: 6px;
  background: #c0392b;
  font-size: 15px;
  font-weight: 600;
}

.logo-text {
  font-size: 15px;
  letter-spacing: 1px;
}

/* el-menu 默认带右边框，深色下会露出一条白线 */
.aside >>> .el-menu {
  border-right: none;
}

.aside >>> .el-menu-item:hover {
  background: #35485c !important;
}

.aside >>> .el-menu-item.is-active {
  background: #c0392b !important;
}

/* ---------- 顶栏 ---------- */
.header {
  background: #fff;
  border-bottom: 1px solid #e6e8eb;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
}

.collapse-btn {
  font-size: 20px;
  color: #606266;
  cursor: pointer;
  margin-right: 16px;
}

.collapse-btn:hover {
  color: #c0392b;
}

.scope-tag {
  margin-right: 16px;
}

.user {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  color: #303133;
  cursor: pointer;
}

.user:hover {
  color: #c0392b;
}

/* ---------- 内容区 ---------- */
.main {
  background: #f0f2f5;
  padding: 20px;
  overflow-y: auto;
}
</style>
