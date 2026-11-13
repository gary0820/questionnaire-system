<template>
  <el-dialog
    :visible="visible"
    title="交卷确认"
    width="440px"
    custom-class="submit-confirm-dialog"
    :close-on-click-modal="false"
    :show-close="!loading"
    append-to-body
    @update:visible="$emit('update:visible', $event)"
  >
    <div v-if="missing.length" class="confirm">
      <p class="confirm__lead">
        <i class="el-icon-warning confirm__icon"></i>
        还有 <b>{{ missing.length }}</b> 道题没有作答：
      </p>

      <div class="confirm__list">
        <span v-for="item in shownMissing" :key="item.id" class="confirm__chip">
          {{ item.qNo || ('第 ' + item.index + ' 题') }}
        </span>
        <span v-if="missing.length > shownMissing.length" class="confirm__chip confirm__chip--more">
          等 {{ missing.length }} 题
        </span>
      </div>

      <p class="confirm__note">请返回补充所有必答题后再提交。</p>
    </div>

    <p v-else class="confirm__lead">
      <i class="el-icon-success confirm__icon confirm__icon--ok"></i>
      可见必答题均已完成，确认提交吗？
    </p>

    <div slot="footer">
      <el-button :disabled="loading" @click="$emit('update:visible', false)">
        {{ missing.length ? '返回补答' : '再检查一下' }}
      </el-button>
      <el-button type="primary" :loading="loading" :disabled="missing.length > 0" @click="$emit('confirm')">
        确认提交
      </el-button>
    </div>
  </el-dialog>
</template>

<script>
/**
 * 交卷确认弹窗
 *
 * 两件事必须说清楚，否则考生会反复来问：
 * 1. 还有几题没答（列出题号，别只说"有 5 题未答"）
 * 2. 选答题允许留空，提交后也仍可再次填写
 *
 * 未答清单只显示前 8 个题号：全列出来在小屏上会把按钮挤出视口，
 * 反正总数已经写明了。
 */
export default {
  name: 'SubmitConfirmDialog',

  props: {
    visible: { type: Boolean, default: false },
    /** 未答题目：[{ id, index, qNo, title }] */
    missing: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false }
  },

  computed: {
    shownMissing () {
      return this.missing.slice(0, 8)
    }
  }
}
</script>

<style scoped>
.confirm__lead {
  font-size: 14px;
  color: #303133;
  line-height: 1.7;
  margin: 0 0 12px;
}

.confirm__lead b {
  color: #e6a23c;
  font-size: 16px;
  padding: 0 2px;
}

.confirm__icon {
  color: #e6a23c;
  margin-right: 4px;
}

.confirm__icon--ok {
  color: #67c23a;
}

.confirm__list {
  font-size: 0;
  margin: 0 -3px 10px;
}

.confirm__chip {
  display: inline-block;
  vertical-align: top;
  margin: 0 3px 6px;
  padding: 1px 8px;
  border: 1px solid #f5dab1;
  background: #fdf6ec;
  border-radius: 3px;
  font-size: 12px;
  color: #b88230;
  font-variant-numeric: tabular-nums;
}

.confirm__chip--more {
  border-style: dashed;
  background: transparent;
}

.confirm__note {
  font-size: 12px;
  color: #909399;
  margin: 0;
}

</style>
<style>
.submit-confirm-dialog {
  max-width: calc(100vw - 32px);
}

@media (max-width: 640px) {
  .submit-confirm-dialog {
    width: calc(100vw - 24px) !important;
    max-width: calc(100vw - 24px);
    margin-top: 8vh !important;
  }
  .submit-confirm-dialog .el-dialog__header {
    padding: 16px 18px 8px;
  }
  .submit-confirm-dialog .el-dialog__body {
    padding: 12px 18px;
  }
  .submit-confirm-dialog .el-dialog__footer {
    padding: 8px 18px 16px;
  }
}
</style>
