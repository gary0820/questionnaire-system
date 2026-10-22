<template>
  <el-dialog
    :visible="visible"
    title="交卷确认"
    width="440px"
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

      <p class="confirm__note">未作答的题不会提交，也不会计入统计。</p>
    </div>

    <p v-else class="confirm__lead">
      <i class="el-icon-success confirm__icon confirm__icon--ok"></i>
      全部题目已作答，确认提交吗？
    </p>

    <p v-if="!allowMultiple" class="confirm__warn">
      本问卷<b>只能提交一次</b>，提交后不能修改，请确认无误。
    </p>

    <div slot="footer">
      <el-button :disabled="loading" @click="$emit('update:visible', false)">再检查一下</el-button>
      <el-button type="primary" :loading="loading" @click="$emit('confirm')">
        {{ missing.length ? '仍要提交' : '确认提交' }}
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
 * 2. 能不能重交（allow_multiple=0 的卷子要显式警告 ——
 *    这是唯一一处能让考生在提交前意识到"交了就改不了"的机会）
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
    loading: { type: Boolean, default: false },
    /** 是否允许同一人多次提交（questionnaire.allow_multiple） */
    allowMultiple: { type: Boolean, default: true }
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
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}

.confirm__chip {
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

.confirm__warn {
  margin: 14px 0 0;
  padding: 8px 12px;
  background: #fef0f0;
  border-radius: 4px;
  font-size: 13px;
  color: #f56c6c;
  line-height: 1.6;
}
</style>
