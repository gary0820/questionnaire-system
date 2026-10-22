<template>
  <div class="query-bar">
    <div class="query-bar__body" :class="{ 'is-collapsed': isCollapsed }" :style="bodyStyle">
      <el-form inline size="small" @submit.native.prevent>
        <slot></slot>
      </el-form>
    </div>

    <div class="query-bar__actions">
      <el-button type="primary" size="small" :loading="loading" @click="$emit('search')">
        查询
      </el-button>
      <el-button size="small" :disabled="loading" @click="$emit('reset')">重置</el-button>
      <el-button v-if="collapsible" type="text" size="small" @click="toggle">
        {{ isCollapsed ? '展开' : '收起' }}
        <i :class="isCollapsed ? 'el-icon-arrow-down' : 'el-icon-arrow-up'"></i>
      </el-button>
    </div>
  </div>
</template>

<script>
/**
 * 查询条件栏
 *
 * 只做三件事：排布条件、查询/重置按钮、可选的折叠。
 * 具体有哪些条件由页面用 el-form-item 塞进默认插槽 ——
 * 组件不认识任何业务字段，所以名单页能用、题库页也能用。
 *
 * 折叠的实现说明（不是懒，是有意的）：
 * 插槽内容无法按"第几个"裁剪，只能按高度夹住。
 * 所以 rows 表示"收起时显示几行"，行高按 Element small 尺寸估算 46px。
 * 条件里如果有日期区间这类高一点的控件，收起时可能被切掉半行 ——
 * 这种页面把 collapsible 关掉即可。
 */
export default {
  name: 'QueryBar',

  props: {
    loading: { type: Boolean, default: false },
    /** 是否显示「展开/收起」 */
    collapsible: { type: Boolean, default: false },
    /** 收起状态时显示几行 */
    rows: { type: Number, default: 1 },
    /** 默认是否收起 */
    defaultCollapsed: { type: Boolean, default: true }
  },

  data () {
    return {
      isCollapsed: this.defaultCollapsed
    }
  },

  computed: {
    bodyStyle () {
      if (!this.collapsible || !this.isCollapsed) return {}
      return { maxHeight: this.rows * 46 + 'px' }
    }
  },

  methods: {
    toggle () {
      this.isCollapsed = !this.isCollapsed
    }
  }
}
</script>

<style scoped>
.query-bar {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px 16px 0;
  background: #fff;
  border-radius: 8px;
  margin-bottom: 12px;
}

.query-bar__body {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  transition: max-height 0.2s ease;
}

.query-bar__actions {
  flex: none;
  display: flex;
  align-items: center;
  gap: 4px;
  padding-top: 1px;
}

/* 条件项统一收紧：默认 el-form-item 在 inline 模式下间距偏大 */
.query-bar__body ::v-deep .el-form-item {
  margin-bottom: 12px;
  margin-right: 16px;
}

.query-bar__body ::v-deep .el-form-item__label {
  padding-right: 8px;
  color: #606266;
}
</style>
