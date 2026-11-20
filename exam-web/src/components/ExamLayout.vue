<template>
  <div class="exam-layout">
    <div class="bg-blob blob-a"></div>
    <div class="bg-blob blob-b"></div>

    <div class="topbar">
      <div class="brand">
        <span class="brand-dot"></span>
        贵州省义务教育质量监测 · 问卷填答
      </div>
      <div class="right">
        <span class="identity">{{ identityText }}</span>
        <el-button type="text" class="logout" @click="handleLogout">退出</el-button>
      </div>
    </div>

    <div class="body">
      <div class="hero">
        <div class="hero-icon"><i :class="heroIcon"></i></div>
        <h1 class="hero-title">{{ heroTitle }}</h1>
        <p class="hero-sub">{{ heroSub }}</p>
      </div>

      <browser-warning></browser-warning>

      <!-- 页面自己的内容（卡片、表单等）从这里注入 -->
      <slot></slot>
    </div>
  </div>
</template>

<script>
import BrowserWarning from '@/components/BrowserWarning.vue'

/**
 * 考生端的统一页面外壳：渐变背景 + 漂浮光斑 + 毛玻璃顶栏 + hero 区。
 *
 * <p>抽成布局组件的原因：选卷页 / 答卷确认页 / 后续的题目页共用同一套视觉外壳，
 * 之前在两个页面里各复制一份，改一次主题要同步改 N 遍 —— 第三份拷贝出现前必须收编。
 *
 * <p>页面只传 hero 的三件套（图标 / 标题 / 副标题），其余内容走默认插槽；
 * 退出确认与跳转也收在这里，页面不再各自写一遍。
 */
export default {
  name: 'ExamLayout',

  components: { BrowserWarning },

  props: {
    /** hero 区的 Element 图标类名，如 el-icon-edit-outline */
    heroIcon: { type: String, required: true },
    heroTitle: { type: String, required: true },
    heroSub: { type: String, default: '' }
  },

  computed: {
    identityText () {
      return this.$store.getters.identityText
    }
  },

  methods: {
    async handleLogout () {
      // 先问一句：机房公用电脑，点错一下就把自己踢出去，得重输学号姓名
      try {
        await this.$confirm('确定退出登录吗？', '提示', {
          confirmButtonText: '退出',
          cancelButtonText: '取消',
          type: 'warning'
        })
      } catch (e) {
        return // 用户点了取消
      }

      await this.$store.dispatch('logout')
      // replace 而不是 push：退出后按「后退」不该再回到答题页
      this.$router.replace('/login')
    }
  }
}
</script>

<style scoped>
.exam-layout {
  min-height: 100vh;
  background: linear-gradient(160deg, #eef4ff 0%, #e9f7f4 45%, #f4f0ff 100%);
  position: relative;
  /* 用 clip 而非 hidden：两者都裁剪溢出的装饰光斑，但 hidden 会创建滚动容器、
     让答题页 .paper-nav 的 position:sticky 失效（卡片滚走不跟随）。clip 只裁剪不建滚动容器。 */
  overflow: clip;
}
/* 背景装饰光斑：纯装饰，fixed 定位不随滚动 */
.bg-blob {
  position: fixed;
  border-radius: 50%;
  filter: blur(70px);
  opacity: 0.55;
  pointer-events: none;
  z-index: 0;
}
.blob-a {
  width: 420px;
  height: 420px;
  left: -140px;
  top: -120px;
  background: radial-gradient(circle, rgba(47, 107, 255, 0.35), transparent 65%);
  animation: floatA 14s ease-in-out infinite;
}
.blob-b {
  width: 380px;
  height: 380px;
  right: -120px;
  bottom: -100px;
  background: radial-gradient(circle, rgba(54, 207, 201, 0.32), transparent 65%);
  animation: floatB 18s ease-in-out infinite;
}
@keyframes floatA {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(30px, 24px); }
}
@keyframes floatB {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(-26px, -20px); }
}

.topbar {
  height: 60px;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid rgba(47, 107, 255, 0.10);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
  position: sticky;
  top: 0;
  z-index: 10;
}
.brand {
  font-size: 15px;
  font-weight: 600;
  color: #24457e;
  background: linear-gradient(90deg, #24457e, #1f8fa8);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  display: flex;
  align-items: center;
}
.brand-dot {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  background: linear-gradient(135deg, #2f6bff, #36cfc9);
  margin-right: 10px;
  box-shadow: 0 2px 8px rgba(47, 107, 255, 0.45);
}
.right {
  display: flex;
  align-items: center;
}
.identity {
  font-size: 13px;
  color: #5a6a85;
  background: rgba(47, 107, 255, 0.08);
  border-radius: 999px;
  padding: 4px 14px;
  margin-right: 8px;
}
.logout {
  color: #8a97ad;
}

/* 垂直居中且略偏上：视口减去顶栏，底部留大缓冲把视觉重心抬到 45% 左右 */
.body {
  max-width: 680px;
  margin: 0 auto;
  padding: 24px 24px 26vh;
  min-height: calc(100vh - 60px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  position: relative;
  z-index: 1;
}
.hero {
  text-align: center;
  margin-bottom: 26px;
  animation: fadeUp 0.5s ease both;
}
.hero-icon {
  width: 64px;
  height: 64px;
  margin: 0 auto 16px;
  border-radius: 20px;
  background: linear-gradient(135deg, #2f6bff, #36cfc9);
  display: flex;
  align-items: center;
  justify-content: center;
  animation: breathe 3.2s ease-in-out infinite;
}
@keyframes breathe {
  0%, 100% { box-shadow: 0 12px 28px rgba(47, 107, 255, 0.35), 0 0 0 8px rgba(47, 107, 255, 0.07); }
  50% { box-shadow: 0 12px 28px rgba(47, 107, 255, 0.45), 0 0 0 14px rgba(47, 107, 255, 0.05); }
}
.hero-icon i {
  font-size: 32px;
  color: #fff;
}
.hero-title {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 700;
  color: #1f2d3d;
  letter-spacing: 1px;
}
.hero-sub {
  margin: 0;
  font-size: 14px;
  color: #7d8ba1;
}

@media (max-width: 640px) {
  .topbar {
    height: auto;
    min-height: 56px;
    padding: 8px 12px;
    padding: max(8px, env(safe-area-inset-top)) 12px 8px;
  }
  .brand {
    flex: 1;
    min-width: 0;
    font-size: 13px;
    line-height: 1.35;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .brand-dot { flex: none; }
  .right {
    flex: none;
    margin-left: 8px;
  }
  .identity {
    display: none;
  }
  .logout {
    white-space: nowrap;
  }
  .body {
    padding: 18px 12px;
    padding: 18px 12px max(18px, env(safe-area-inset-bottom));
    min-height: calc(100vh - 56px);
  }
  .hero {
    margin-bottom: 18px;
  }
  .hero-icon {
    width: 52px;
    height: 52px;
    margin-bottom: 10px;
    border-radius: 16px;
  }
  .hero-icon i {
    font-size: 27px;
  }
  .hero-title {
    font-size: 21px;
    line-height: 1.35;
    letter-spacing: 0;
  }
  .hero-sub {
    font-size: 13px;
    line-height: 1.6;
    padding: 0 6px;
  }
  .exam-card {
    padding: 18px 14px;
    border-radius: 14px;
  }
}

/* 页面注入的卡片共用这一套材质；具体内容样式归各页面。
   ⚠️ 这块不能进上面的 scoped：slot 内容属于页面作用域，scoped 罩不到，
   所以拆成独立的全局块，类名用 exam-card 前缀避免污染。 */
</style>

<style>
.exam-card {
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(6px);
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 18px;
  padding: 26px;
  box-shadow: 0 18px 50px rgba(31, 70, 140, 0.10), 0 2px 8px rgba(31, 70, 140, 0.05);
  animation: exam-fade-up 0.55s ease 0.1s both;
}
@keyframes exam-fade-up {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
