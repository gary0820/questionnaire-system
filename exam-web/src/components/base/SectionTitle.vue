<template>
  <div class="section-title">
    <span class="section-title__text">{{ text }}</span>
  </div>
</template>

<script>
/**
 * 分区标题（"第一部分 基本信息"）
 *
 * 试卷是按 section 分段下发的（question.section），
 * 段落标题必须显眼但不要抢题干的视觉权重，所以做成浅底横条。
 */
export default {
  name: 'SectionTitle',

  props: {
    text: { type: String, required: true }
  }
}
</script>

<style scoped>
.section-title {
  margin: 24px 0 12px;
  padding: 8px 14px;
  background: #f0f6ff;
  border-left: 3px solid #409eff;
  border-radius: 4px;
}

.section-title:first-child {
  margin-top: 0;
}

.section-title__text {
  font-size: 14px;
  font-weight: 600;
  color: #2c5f9e;
  letter-spacing: 0.5px;
}
</style>
