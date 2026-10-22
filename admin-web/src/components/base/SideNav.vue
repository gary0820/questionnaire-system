<template>
  <nav class="side-nav" :class="{ 'is-sticky': sticky }" :style="wrapStyle">
    <div v-if="title" class="side-nav__title">
      {{ title }}
      <span v-if="total" class="side-nav__total">{{ total }}</span>
    </div>

    <div v-for="(group, gi) in groups" :key="gi" class="side-nav__group">
      <div v-if="group.label" class="side-nav__group-label">{{ group.label }}</div>

      <button
        v-for="item in group.items"
        :key="item.key"
        type="button"
        class="side-nav__item"
        :class="{ 'is-active': active === item.key, 'is-disabled': item.disabled }"
        :disabled="item.disabled"
        @click="$emit('select', item.key)"
      >
        <i v-if="item.icon" :class="item.icon" class="side-nav__icon"></i>
        <span class="side-nav__label">{{ item.label }}</span>
        <span v-if="item.badge !== undefined && item.badge !== ''" class="side-nav__badge">
          {{ item.badge }}
        </span>
      </button>
    </div>

    <slot name="footer"></slot>
  </nav>
</template>

<script>
/**
 * 左侧锚点导航
 *
 * 只负责两件事：把分组列表画出来、把当前项点亮。
 * **不负责滚动** —— 点击只 emit('select', key)，跳到哪里由调用方决定。
 * 这样同一个组件既能做"页内锚点"（scrollIntoView），
 * 也能做"切换右侧内容"（v-if 换面板），两种用法都不用改组件。
 *
 * 支持的 items 形态（二选一，自动识别）：
 *   扁平：[{ key, label, icon, badge }]
 *   分组：[{ label: '基础组件', items: [{ key, label }] }, ...]
 *
 * ⚠️ 不要把这里当成全局菜单用。全站一级菜单在 layout/Layout.vue 里，
 *    那边是靠路由表自动生成的；这个只管页面内的二级定位。
 */
export default {
  name: 'SideNav',

  props: {
    /**
     * 导航项。扁平数组或分组数组都行，见上方说明
     */
    items: { type: Array, default: () => [] },
    /** 当前激活项的 key */
    active: { type: String, default: '' },
    /** 顶部标题，留空则不显示 */
    title: { type: String, default: '' },
    /** 是否吸顶跟随滚动 */
    sticky: { type: Boolean, default: true },
    /** 吸顶时距顶部多少（给固定头部留位置） */
    stickyTop: { type: String, default: '16px' }
  },

  computed: {
    groups () {
      const list = this.items || []
      if (!list.length) return []
      // 有一项带 items 就当成已分组，全部按分组渲染
      const isGrouped = list.some(item => Array.isArray(item.items))
      if (isGrouped) return list
      return [{ label: '', items: list }]
    },

    total () {
      return this.groups.reduce((sum, g) => sum + (g.items ? g.items.length : 0), 0)
    },

    wrapStyle () {
      if (!this.sticky) return {}
      return {
        top: this.stickyTop,
        maxHeight: 'calc(100vh - ' + (parseInt(this.stickyTop, 10) || 16) * 2 + 'px)'
      }
    }
  }
}
</script>

<style scoped>
.side-nav {
  background: #fff;
  border-radius: 8px;
  padding: 10px 8px;
  overflow-y: auto;
  box-sizing: border-box;
}

.side-nav.is-sticky {
  position: sticky;
}

.side-nav__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 2px 10px 8px;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}

.side-nav__total {
  font-size: 12px;
  font-weight: 400;
  color: #c0c4cc;
}

.side-nav__group + .side-nav__group {
  margin-top: 6px;
  padding-top: 6px;
  border-top: 1px solid #f5f7fa;
}

.side-nav__group-label {
  padding: 6px 10px 4px;
  font-size: 12px;
  color: #a8abb2;
  letter-spacing: 0.5px;
}

.side-nav__item {
  position: relative;
  display: flex;
  align-items: center;
  width: 100%;
  padding: 6px 10px;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #606266;
  font-size: 13px;
  line-height: 1.5;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.15s, color 0.15s;
}

.side-nav__item:hover {
  background: #f5f7fa;
  color: #409eff;
}

.side-nav__item.is-active {
  background: #ecf5ff;
  color: #409eff;
  font-weight: 500;
}

/* 激活项左侧的竖条：比整块变色更耐看，也不会把行高撑开 */
.side-nav__item.is-active::before {
  content: '';
  position: absolute;
  left: 0;
  top: 7px;
  bottom: 7px;
  width: 2px;
  border-radius: 1px;
  background: #409eff;
}

.side-nav__item.is-disabled {
  color: #c0c4cc;
  cursor: not-allowed;
}

.side-nav__item.is-disabled:hover {
  background: transparent;
  color: #c0c4cc;
}

.side-nav__icon {
  flex: none;
  margin-right: 6px;
  font-size: 14px;
}

.side-nav__label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.side-nav__badge {
  flex: none;
  margin-left: 8px;
  padding: 0 5px;
  border-radius: 8px;
  background: #f0f2f5;
  color: #909399;
  font-size: 11px;
  line-height: 16px;
  font-weight: 400;
}

.side-nav__item.is-active .side-nav__badge {
  background: #d9ecff;
  color: #409eff;
}
</style>
