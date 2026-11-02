<template>
  <div class="option-editor">
    <div v-for="(opt, index) in list" :key="index" class="opt-row">
      <span class="opt-row__key">{{ opt.key }}</span>

      <el-input
        :value="opt.label"
        size="small"
        placeholder="选项内容"
        class="opt-row__label"
        @input="patch(index, { label: $event })"
      />

      <el-input-number
        v-if="scoringEnabled"
        :value="opt.score"
        size="small"
        :controls="false"
        placeholder="分值"
        class="opt-row__score"
        @change="patch(index, { score: $event })"
      />

      <el-checkbox
        v-if="allowOther"
        :value="!!opt.isOther"
        class="opt-row__other"
        @change="patch(index, { isOther: $event })"
      >
        其他
      </el-checkbox>

      <el-tooltip content="上移" placement="top">
        <el-button
          type="text"
          size="small"
          icon="el-icon-top"
          :disabled="index === 0"
          @click="move(index, -1)"
        />
      </el-tooltip>
      <el-tooltip content="下移" placement="top">
        <el-button
          type="text"
          size="small"
          icon="el-icon-bottom"
          :disabled="index === list.length - 1"
          @click="move(index, 1)"
        />
      </el-tooltip>
      <el-tooltip content="删除" placement="top">
        <el-button
          type="text"
          size="small"
          icon="el-icon-delete"
          class="opt-row__del"
          @click="remove(index)"
        />
      </el-tooltip>
    </div>

    <div class="option-editor__foot">
      <el-button size="small" icon="el-icon-plus" @click="add">添加选项</el-button>
      <span class="option-editor__tip">
        选项 key 保持稳定，移动/删除不会重编号；单选、多选最多一个「其他」。计分题须填写分值。
      </span>
    </div>
  </div>
</template>

<script>
/**
 * 选项编辑器
 *
 * key 是答案/规则引用，不能因编辑文本、移动或删除其他选项而改变；新增才分配未使用的 key。
 */
import { nextOptionKey } from '@/utils/questionContract.mjs'

export default {
  name: 'OptionEditor',

  props: {
    /** [{ key, label, score, isOther }] */
    value: { type: Array, default: () => [] },
    scoringEnabled: { type: Boolean, default: true },
    allowOther: { type: Boolean, default: true }
  },

  computed: {
    list () {
      return (this.value || []).map(item => ({
        key: item.key,
        label: item.label === undefined || item.label === null ? '' : String(item.label),
        score: item.score === undefined ? null : item.score,
        isOther: !!item.isOther
      }))
    }
  },

  methods: {
    /**
     * 统一的回写入口：复制一份新数组再 emit。
     * 直接改 this.value（props 里的数组）Vue 侦听不到 push/splice，
     * 父组件的表单也不会变脏，保存时会把改动丢掉。
     */
    commit (rows) {
      this.$emit('input', rows.map(row => Object.assign({}, row)))
    },

    patch (index, changes) {
      const rows = this.list.slice()
      rows[index] = Object.assign({}, rows[index], changes)
      // 「其他」只能有一个：勾上新的就把旧的取消
      if (changes.isOther === true) {
        rows.forEach((row, i) => {
          if (i !== index) row.isOther = false
        })
      }
      this.commit(rows)
    },

    add () {
      this.commit(this.list.concat([{ key: nextOptionKey(this.list), label: '', score: null, isOther: false }]))
    },

    remove (index) {
      const rows = this.list.slice()
      rows.splice(index, 1)
      this.commit(rows)
    },

    move (index, offset) {
      const target = index + offset
      if (target < 0 || target >= this.list.length) return
      const rows = this.list.slice()
      const tmp = rows[index]
      rows[index] = rows[target]
      rows[target] = tmp
      this.commit(rows)
    }
  }
}

</script>

<style scoped>
.opt-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.opt-row__key {
  flex: none;
  width: 22px;
  text-align: center;
  font-size: 12px;
  color: #909399;
  font-weight: 600;
}

.opt-row__label {
  flex: 1;
  min-width: 0;
}

.opt-row__score {
  flex: none;
  width: 76px;
}

.opt-row__other {
  flex: none;
  margin-right: 0;
}

.opt-row__del {
  color: #f56c6c;
}

.option-editor__foot {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 4px;
}

.option-editor__tip {
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.5;
}
</style>
