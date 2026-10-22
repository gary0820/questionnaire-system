<template>
  <el-button
    :type="type"
    :size="size"
    :loading="loading"
    :disabled="disabled"
    class="confirm-button"
    @click="onClick"
  >
    {{ text }}
  </el-button>
</template>

<script>
/**
 * 带二次确认的按钮（删除 / 停用 / 清空）
 *
 * 抽出来的理由很实在：后台的破坏性操作有 6~8 处，
 * 靠每个页面自己记得写 $confirm，迟早漏一处 ——
 * 而漏掉的那一处，往往就是"误删一批名单"。
 *
 * 用 $confirm 而不是自己画弹窗：
 * 全站确认框的按钮文案、颜色、遮罩行为保持一致，用户的判断成本最低。
 */
export default {
  name: 'ConfirmButton',

  props: {
    text: { type: String, required: true },
    /** 确认框标题 */
    title: { type: String, default: '操作确认' },
    /** 确认框正文 */
    message: { type: String, default: '' },
    confirmText: { type: String, default: '确定' },
    cancelText: { type: String, default: '取消' },
    type: { type: String, default: 'text' },
    size: { type: String, default: 'small' },
    loading: { type: Boolean, default: false },
    disabled: { type: Boolean, default: false },
    /** 确认框类型：warning（默认，红色图标）/ info */
    confirmType: { type: String, default: 'warning' }
  },

  methods: {
    onClick () {
      const body = this.message || ('确定要' + this.text + '吗？')
      this.$confirm(body, this.title, {
        confirmButtonText: this.confirmText,
        cancelButtonText: this.cancelText,
        type: this.confirmType
      }).then(() => {
        this.$emit('confirm')
      }).catch(() => {
        // 用户点了取消，什么都不做（不 catch 会在控制台抛未处理的 rejection）
      })
    }
  }
}
</script>

<style scoped>
.confirm-button {
  padding: 0 4px;
}
</style>
