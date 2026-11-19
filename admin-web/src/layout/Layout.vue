<template>
  <el-container class="layout">
    <!-- ============ 移动端抽屉遮罩 ============ -->
    <div
      v-if="isMobile && drawerOpen"
      class="drawer-mask"
      @click="drawerOpen = false"
    ></div>

    <!-- ============ 左侧菜单 ============ -->
    <el-aside
      :width="asideWidth"
      class="aside"
      :class="{ 'aside--drawer': isMobile, 'aside--open': isMobile && drawerOpen }"
    >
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
        :collapse="isCollapse && !isMobile"
        :collapse-transition="false"
        background-color="#2b3a4a"
        text-color="#c3ccd8"
        active-text-color="#ffffff"
        :default-openeds="openedGroups"
        router
      >
        <sidebar-menu-item v-for="m in menus" :key="m.id" :item="m" />
      </el-menu>
    </el-aside>

    <el-container>
      <!-- ============ 顶栏 ============ -->
      <el-header height="56px" class="header">
        <div class="header-left">
        <i
          class="collapse-btn"
          :class="isMobile ? 'el-icon-s-unfold' : (isCollapse ? 'el-icon-s-unfold' : 'el-icon-s-fold')"
          @click="onToggleSidebar"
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
              <span v-if="!isMobile" class="user-name">{{ displayName || '—' }}</span>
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
import SidebarMenuItem from './SidebarMenuItem.vue'
import { buildSidebarMenus } from '@/utils/menuRoutes.mjs'

export default {
  name: 'LayoutView',

  components: { SidebarMenuItem },

  data() {
    return {
      isCollapse: false,
      // 移动端：≤700px 侧边栏变抽屉；drawerOpen 控制滑出
      isMobile: false,
      drawerOpen: false,
      demo: process.env.VUE_APP_PERMISSION_DEMO === 'true'
    }
  },

  computed: {
    /**
     * 菜单来自后端角色授权；前端不维护第二份角色到菜单的映射。
     */
    menus() {
      return buildSidebarMenus(this.$store.state.user ? this.$store.state.user.menus : [])
    },

    asideWidth() {
      if (this.isMobile) return '220px'
      return this.isCollapse ? '64px' : '220px'
    },

    openedGroups() {
      return this.menus.filter(item => item.children && item.children.length).map(item => item.index)
    },

    // 顶栏显示的名字与身份描述都来自 store 的 getter，组件里不重复算
    displayName() {
      return this.$store.getters.displayName
    },
    identityText() {
      return this.$store.getters.identityText
    }
  },

  watch: {
    // 手机上点菜单跳页后自动收起抽屉，别让菜单一直盖着内容
    $route() {
      if (this.isMobile) this.drawerOpen = false
    }
  },

  mounted() {
    // matchMedia：窄屏进入抽屉模式；同一根断点（768px）与列隐藏/全局兜底一致
    var mq = window.matchMedia('(max-width: 768px)')
    this.isMobile = mq.matches
    var handler = function (e) { this.isMobile = e.matches }.bind(this)
    if (mq.addEventListener) {
      mq.addEventListener('change', handler)
    } else if (mq.addListener) {
      mq.addListener(handler)
    }
  },

  methods: {
    onToggleSidebar() {
      if (this.isMobile) {
        this.drawerOpen = !this.drawerOpen
      } else {
        this.isCollapse = !this.isCollapse
      }
    },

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

.aside >>> .el-submenu__title:hover {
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

/* ---------- 移动端抽屉（≤700px） ---------- */
/* 参考 exam-system-v2 的 MainLayout：窄屏侧边栏滑出 + 遮罩，
   不再沿用「收成 64px 图标条」——手机上图标条仍占宽度且多了一步操作。 */
.drawer-mask {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 1998;
  background: rgba(0, 0, 0, 0.45);
}

@media (max-width: 768px) {
  .aside--drawer {
    position: fixed;
    top: 0;
    bottom: 0;
    left: 0;
    z-index: 1999;
    height: 100vh;
    transform: translateX(-100%);
    transition: transform 0.2s;
  }

  .aside--drawer.aside--open {
    transform: none;
  }

  .logo {
    justify-content: flex-start;
    padding: 0 18px;
  }
  .logo-text,
  .aside >>> .el-menu-item span,
  .aside >>> .el-submenu__title span {
    display: inline;
  }
  .aside >>> .el-menu-item {
    padding: 0 18px !important;
  }
  .aside >>> .el-submenu__title {
    padding: 0 18px !important;
  }
  .header {
    padding: 0 10px;
  }
  .header-left .el-breadcrumb,
  .scope-tag {
    display: none;
  }
  .collapse-btn {
    margin-right: 8px;
  }
  .user {
    max-width: 150px;
    white-space: nowrap;
    overflow: hidden;
  }
  .main {
    padding: 12px;
  }
}
</style>
