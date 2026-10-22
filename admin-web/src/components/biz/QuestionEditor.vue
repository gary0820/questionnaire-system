<template>
  <el-form label-width="96px" size="small" class="question-editor" @submit.native.prevent>
    <el-form-item label="题型">
      <el-select :value="value.qType" class="full" @change="patch('qType', $event)">
        <el-option
          v-for="item in typeOptions"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
      <span v-if="typeChanged" class="question-editor__warn">
        切换题型会清空已配置的选项，请确认。
      </span>
    </el-form-item>

    <el-form-item label="题号">
      <el-input
        :value="value.qNo"
        placeholder="如 A1-1，留空则按顺序显示数字"
        class="full"
        @input="patch('qNo', $event)"
      />
    </el-form-item>

    <el-form-item label="所属部分">
      <el-input
        :value="value.section"
        placeholder="如 第一部分 基本信息"
        class="full"
        @input="patch('section', $event)"
      />
      <span class="question-editor__hint">连续多题填同一个部分名，答题页会自动合并成一个分段标题。</span>
    </el-form-item>

    <el-form-item label="题干">
      <el-input
        :value="value.title"
        type="textarea"
        :rows="2"
        maxlength="600"
        show-word-limit
        placeholder="请输入题目内容"
        @input="patch('title', $event)"
      />
    </el-form-item>

    <el-form-item label="必答">
      <el-switch
        :value="value.isRequired"
        :active-value="1"
        :inactive-value="0"
        @change="patch('isRequired', $event)"
      />
      <span class="question-editor__hint">必答题未作答时，交卷前会被拦下。</span>
    </el-form-item>

    <el-form-item label="计分方向">
      <el-select :value="value.scoreType" clearable placeholder="不参与计分" class="full" @change="patch('scoreType', $event)">
        <el-option label="正向计分" value="positive" />
        <el-option label="反向计分" value="negative" />
        <el-option label="注意力检测" value="attention" />
      </el-select>
    </el-form-item>

    <el-form-item v-if="hasOptions" label="选项">
      <option-editor :value="value.options" @input="patch('options', $event)" />
    </el-form-item>

    <el-form-item v-if="isMatrix" label="矩阵行">
      <el-input
        :value="rowsText"
        type="textarea"
        :rows="3"
        placeholder="一行一个，如：&#10;我喜欢上学&#10;我能按时完成作业"
        @input="patchMatrixRows($event)"
      />
    </el-form-item>

    <el-form-item v-if="isMatrix" label="矩阵列">
      <el-input
        :value="colsText"
        type="textarea"
        :rows="2"
        placeholder="一行一个，如：&#10;不同意&#10;一般&#10;同意"
        @input="patchMatrixCols($event)"
      />
    </el-form-item>
  </el-form>
</template>

<script>
/**
 * 题目编辑器（题干 + 题型 + 选项 / 矩阵配置）
 *
 * 只管"一道题的内容"，不管保存 —— 保存由题库页调接口。
 * 这样同一块 UI 既能放进弹窗，也能放在右侧抽屉里。
 *
 * 字段用后端口径（qType / isRequired / matrixCfg），
 * 不在这里转成前端归一后的形状：归一（normalizeQuestion）是渲染时做的，
 * 编辑态要能原样回传后端，多转一道容易丢字段。
 */
import { Q_TYPE, Q_TYPE_OPTIONS } from '@shared/question'
import OptionEditor from './OptionEditor.vue'

const EMPTY_OPTIONS = [
  { key: 'A', label: '', score: null, isOther: false },
  { key: 'B', label: '', score: null, isOther: false }
]

export default {
  name: 'QuestionEditor',

  components: { OptionEditor },

  props: {
    value: { type: Object, required: true }
  },

  computed: {
    typeOptions () {
      return Q_TYPE_OPTIONS
    },

    hasOptions () {
      // 单选 / 多选 / 量表 / 注意力检测 都需要选项；填空和矩阵不需要
      return [Q_TYPE.SINGLE, Q_TYPE.MULTIPLE, Q_TYPE.SCALE, Q_TYPE.ATTENTION]
        .indexOf(Number(this.value.qType)) > -1
    },

    isMatrix () {
      return Number(this.value.qType) === Q_TYPE.MATRIX
    },

    typeChanged () {
      return Number(this.value.qType) !== Number(this.value._originalType || this.value.qType)
    },

    rowsText () {
      const rows = (this.value.matrixCfg && this.value.matrixCfg.rows) || []
      return rows.map(row => row.label).join('\n')
    },

    colsText () {
      const cols = (this.value.matrixCfg && this.value.matrixCfg.cols) || []
      return cols.map(col => col.label).join('\n')
    }
  },

  methods: {
    patch (field, val) {
      const next = Object.assign({}, this.value, { [field]: val })

      if (field === 'qType') {
        // 换题型要把上一种题型的配置清掉，否则会出现
        // "单选题带着矩阵行列"这种脏数据，后端存进去之后渲染端会读出多余的字段
        next.options = this.needOptions(val) ? (this.value.options && this.value.options.length ? this.value.options : cloneOptions(EMPTY_OPTIONS)) : []
        next.matrixCfg = this.needMatrix(val) ? (this.value.matrixCfg || { rows: [], cols: [] }) : { rows: [], cols: [] }
      }

      this.$emit('input', next)
    },

    needOptions (qType) {
      return [Q_TYPE.SINGLE, Q_TYPE.MULTIPLE, Q_TYPE.SCALE, Q_TYPE.ATTENTION]
        .indexOf(Number(qType)) > -1
    },

    needMatrix (qType) {
      return Number(qType) === Q_TYPE.MATRIX
    },

    patchMatrixRows (text) {
      const rows = splitLines(text).map((label, i) => ({ key: 'r' + (i + 1), label }))
      this.patch('matrixCfg', Object.assign({ cols: [] }, this.value.matrixCfg, { rows }))
    },

    patchMatrixCols (text) {
      const cols = splitLines(text).map((label, i) => ({
        key: String.fromCharCode(65 + (i % 26)),
        label
      }))
      this.patch('matrixCfg', Object.assign({ rows: [] }, this.value.matrixCfg, { cols }))
    }
  }
}

function splitLines (text) {
  return String(text || '')
    .split('\n')
    .map(line => line.trim())
    .filter(line => line !== '')
}

function cloneOptions (options) {
  return options.map(opt => Object.assign({}, opt))
}
</script>

<style scoped>
.question-editor {
  max-width: 720px;
}

.full {
  width: 100%;
}

.question-editor__hint {
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.5;
}

.question-editor__warn {
  font-size: 12px;
  color: #e6a23c;
  line-height: 1.5;
}
</style>
