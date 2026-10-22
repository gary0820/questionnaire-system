<template>
  <div class="empty-block">
    <i class="el-icon-document empty-block__icon"></i>
    <p class="empty-block__text">{{ text }}</p>
    <div v-if="$slots.default" class="empty-block__extra">
      <slot></slot>
    </div>
  </div>
</template>

<script>
/**
 * 空态：暂无题目 / 问卷未发布 / 加载出空数组
 *
 * 硬编码一句"暂无数据"最省事，但对考生毫无帮助 ——
 * 他需要知道"是我操作错了，还是系统确实没题"，
 * 所以 text 必须由调用方给出具体原因，且允许在下面放一个操作按钮。
 */
export default {
  name: 'EmptyBlock',

  props: {
    text: { type: String, default: '暂无内容' }
  }
}
</script>

<style scoped>
.empty-block {
  padding: 56px 20px;
  text-align: center;
}

.empty-block__icon {
  font-size: 40px;
  color: #dcdfe6;
}

.empty-block__text {
  margin: 12px 0 0;
  font-size: 14px;
  color: #909399;
  line-height: 1.7;
}

.empty-block__extra {
  margin-top: 16px;
}
</style>
