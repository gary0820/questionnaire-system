<template>
  <div class="exam-header">
    <div class="exam-header__brand">
      <span class="exam-header__title">{{ title }}</span>
      <span v-if="subtitle" class="exam-header__subtitle">{{ subtitle }}</span>
    </div>

    <div class="exam-header__right">
      <span v-if="identity" class="exam-header__identity">{{ identity }}</span>
      <el-button type="text" class="exam-header__logout" @click="$emit('logout')">
        退出
      </el-button>
    </div>
  </div>
</template>

<script>
/**
 * 答卷端顶栏
 *
 * 抽出来的理由：答题页、须知页、完成页三处都要这条顶栏，
 * 若各写一遍，"退出"按钮的二次确认就会有一处忘记加 ——
 * 机房公用电脑上，误点一次退出要重新输账号密码，考生会直接喊老师。
 * 所以退出确认收在页面里（只保留一个入口），顶栏只负责 emit。
 */
export default {
  name: 'ExamHeader',

  props: {
    title: { type: String, default: '贵州省义务教育质量监测' },
    subtitle: { type: String, default: '' },
    identity: { type: String, default: '' }
  }
}
</script>

<style scoped>
.exam-header {
  height: 56px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  flex: none;
}

.exam-header__brand {
  display: flex;
  align-items: baseline;
  min-width: 0;
}

.exam-header__title {
  font-size: 15px;
  font-weight: 500;
  color: #303133;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.exam-header__subtitle {
  font-size: 13px;
  color: #909399;
  margin-left: 10px;
  white-space: nowrap;
}

.exam-header__right {
  display: flex;
  align-items: center;
  flex: none;
}

.exam-header__identity {
  font-size: 13px;
  color: #606266;
  margin-right: 12px;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.exam-header__logout {
  color: #909399;
  padding: 0;
}
</style>
