<template>
  <div class="empty-state">
    <i :class="icon" class="empty-state__icon"></i>
    <p class="empty-state__text">{{ text }}</p>
    <div v-if="$slots.default" class="empty-state__extra">
      <slot></slot>
    </div>
  </div>
</template>

<script>
/**
 * 空态（后台版）
 *
 * 和答卷端的 EmptyBlock 长得像但语义不同：
 * 后台的空态经常需要"下一步指引"（如"还没有名单，点这里导入"），
 * 所以默认文案偏管理动作，并且允许在下面塞一个操作按钮。
 */
export default {
  name: 'EmptyState',

  props: {
    text: { type: String, default: '暂无数据' },
    icon: { type: String, default: 'el-icon-folder-opened' }
  }
}
</script>

<style scoped>
.empty-state {
  padding: 40px 20px;
  text-align: center;
}

.empty-state__icon {
  font-size: 36px;
  color: #dcdfe6;
}

.empty-state__text {
  margin: 10px 0 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}

.empty-state__extra {
  margin-top: 14px;
}
</style>
