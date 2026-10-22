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
        :value="opt.score"
        size="small"
        :controls="false"
        placeholder="分值"
        class="opt-row__score"
        @change="patch(index, { score: $event })"
      />

      <el-checkbox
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
        选项编号自动生成（A、B、C…），「其他」最多一个。分值可留空。
      </span>
    </div>
  </div>
</template>

<script>
/**
 * 选项编辑器
 *
 * 三条规则写死在组件里（不是防呆，是数据契约）：
 * 1. **key 自动生成且不允许手改** —— key 会进 answer.answers 的 value，
 *    人工填 key 迟早出现重复或错位（"选了 B 却记成 C"这种事故查不出来）。
 * 2. **「其他」最多一个** —— 答案值用 "other:文本" 表示，
 *    有两个「其他」时无法区分是哪一项被填了。
 * 3. **增删后重排 key** —— 删掉 B 之后，原来的 C 会变成 B，
 *    看着不连续但语义正确：一套卷的选项 key 必须是从 A 开始的连续序列。
 *    ⚠️ 已发布问卷改选项会导致历史答案 key 对不上，界面上要提示（题库页负责）。
 */
export default {
  name: 'OptionEditor',

  props: {
    /** [{ key, label, score, isOther }] */
    value: { type: Array, default: () => [] }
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
      // 重排 key，保证从 A 开始连续
      const next = rows.map((row, i) => Object.assign({}, row, { key: keyAt(i) }))
      this.$emit('input', next)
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
      this.commit(this.list.concat([{ key: '', label: '', score: null, isOther: false }]))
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

/** 序号 → 选项 key：0→A、25→Z、26→A1、27→B1… */
function keyAt (index) {
  const letter = String.fromCharCode(65 + (index % 26))
  const round = Math.floor(index / 26)
  return round === 0 ? letter : letter + round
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
