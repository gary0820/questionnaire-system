<template>
  <el-card shadow="never" class="section-card">
    <div slot="header" class="section-card__head">
      <div class="section-card__titles">
        <span class="section-card__title">{{ title }}</span>
        <span v-if="desc" class="section-card__desc">{{ desc }}</span>
      </div>
      <div v-if="$slots.extra" class="section-card__extra">
        <slot name="extra"></slot>
      </div>
    </div>

    <slot></slot>
  </el-card>
</template>

<script>
/**
 * 带标题的操作卡片
 *
 * 后台内容页基本是"一块一块"的：基本信息 / 题目列表 / 提交记录。
 * 用 SectionCard 统一卡片的圆角、标题字号、上下留白，
 * 页面里就不会出现三种不同内边距的 el-card。
 */
export default {
  name: 'SectionCard',

  props: {
    title: { type: String, required: true },
    desc: { type: String, default: '' }
  }
}
</script>

<style scoped>
.section-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.section-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.section-card__titles {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.section-card__title {
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.section-card__desc {
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.section-card__extra {
  flex: none;
}
</style>
