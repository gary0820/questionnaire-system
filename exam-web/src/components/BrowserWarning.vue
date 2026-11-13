<template>
  <div v-if="warning && !dismissed" class="browser-warning" role="alert">
    <i class="el-icon-warning-outline browser-warning__icon"></i>
    <div class="browser-warning__body">
      <div class="browser-warning__title">{{ warning.title }}</div>
      <div class="browser-warning__desc">{{ warning.detail }}</div>
    </div>
    <button type="button" class="browser-warning__close" aria-label="关闭提示" @click="dismissed = true">×</button>
  </div>
</template>

<script>
import { detectLegacyBrowser } from '@/utils/browser'

export default {
  name: 'BrowserWarning',

  data () {
    return {
      warning: detectLegacyBrowser(),
      dismissed: false
    }
  }
}
</script>

<style scoped>
/* 提示条本身要在旧内核上可读，因此不用 flex 或 flex gap。 */
.browser-warning {
  position: relative;
  margin: 0 0 16px;
  padding: 12px 40px 12px 42px;
  border: 1px solid #f5dab1;
  border-radius: 6px;
  background: #fdf6ec;
  color: #8a5a00;
  font-size: 13px;
  line-height: 1.6;
  text-align: left;
}

.browser-warning__icon {
  position: absolute;
  top: 12px;
  left: 14px;
  font-size: 18px;
  color: #e6a23c;
}

.browser-warning__title {
  font-weight: 600;
  margin-bottom: 2px;
}

.browser-warning__desc {
  color: #8a6d3b;
}

.browser-warning__close {
  position: absolute;
  top: 6px;
  right: 8px;
  padding: 2px 4px;
  border: 0;
  background: transparent;
  color: #b88230;
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
}

.browser-warning__close:hover {
  color: #8a5a00;
}

@media (max-width: 640px) {
  .browser-warning {
    margin-bottom: 12px;
    padding: 11px 34px 11px 38px;
    font-size: 12px;
    line-height: 1.55;
  }
  .browser-warning__icon {
    top: 11px;
    left: 12px;
    font-size: 16px;
  }
  .browser-warning__close {
    top: 3px;
    right: 4px;
    min-width: 32px;
    min-height: 32px;
  }
}
</style>
