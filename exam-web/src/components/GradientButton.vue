<template>
  <el-button
    type="primary"
    class="g-btn"
    :disabled="disabled"
    :loading="loading"
    v-on="$listeners"
  >
    <slot></slot>
  </el-button>
</template>

<script>
/**
 * 考生端的渐变主按钮：全宽、圆角、蓝青渐变、hover 上浮。
 *
 * <p>选卷页的「开始答题」和确认页的同款按钮共用；点击事件通过
 * {@code v-on="$listeners"} 透传给页面，loading / disabled 由 props 控制。
 * 样式不能加 scoped —— hover 里的箭头位移要作用到页面传入的 slot 内容。
 */
export default {
  name: 'GradientButton',

  props: {
    disabled: { type: Boolean, default: false },
    loading: { type: Boolean, default: false }
  }
}
</script>

<style>
.g-btn {
  width: 100%;
  height: 48px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 6px;
  border: none !important;
  border-radius: 14px !important;
  background: linear-gradient(135deg, #2f6bff, #36cfc9) !important;
  box-shadow: 0 10px 24px rgba(47, 107, 255, 0.32);
  transition: all 0.22s ease;
}
.g-btn:hover:not(.is-disabled) {
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(47, 107, 255, 0.42);
}
.g-btn.is-disabled {
  background: #c3cfe2 !important;
  box-shadow: none;
}
.g-btn .g-arrow {
  margin-left: 6px;
  letter-spacing: 0;
  font-weight: 700;
  transition: transform 0.22s ease;
}
.g-btn:hover:not(.is-disabled) .g-arrow {
  transform: translateX(4px);
}
</style>
