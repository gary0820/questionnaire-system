<template>
  <div class="page-header">
    <div class="page-header__main">
      <h2 class="page-header__title">{{ title }}</h2>
      <p v-if="desc" class="page-header__desc">{{ desc }}</p>
    </div>

    <div v-if="$slots.actions" class="page-header__actions">
      <slot name="actions"></slot>
    </div>
  </div>
</template>

<script>
/**
 * 页头：标题 + 说明 + 右侧操作区
 *
 * 后台 8 个页面每个都要这一块。不抽出来的话，
 * 标题字号、说明颜色、按钮与标题的间距会各写一个版本，
 * 页面之间来回切换时视觉会"跳"。
 */
export default {
  name: 'PageHeader',

  props: {
    title: { type: String, required: true },
    desc: { type: String, default: '' }
  }
}
</script>

<style scoped>
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.page-header__main {
  min-width: 0;
}

.page-header__title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
  color: #303133;
  line-height: 1.4;
}

.page-header__desc {
  margin: 6px 0 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.6;
}

.page-header__actions {
  flex: none;
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
