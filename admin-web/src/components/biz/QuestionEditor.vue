<template>
  <el-form :label-position="narrowScreen ? 'top' : 'right'" label-width="96px" size="small" class="question-editor" @submit.native.prevent>
    <el-form-item label="题目顺序">
      <el-input-number :value="value.orderNo" :min="1" :precision="0" @change="patch('orderNo', $event)" />
      <span class="question-editor__hint">同卷须为不重复的正整数；有规则引用时源题必须在前。</span>
    </el-form-item>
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
        切换题型会清空已配置的选项和填空，请确认。
      </span>
    </el-form-item>

    <el-form-item label="题号">
      <el-input
        :value="value.qNo"
        maxlength="24"
        placeholder="如 A1-1，留空则按顺序显示数字"
        class="full"
        @input="patch('qNo', $event)"
      />
    </el-form-item>

    <el-form-item label="所属部分">
      <el-input
        :value="value.section"
        maxlength="120"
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
      <el-select :value="value.scoreType" clearable :disabled="!hasOptions || value.qType === 6 || value.qType >= 7"
                 placeholder="不参与计分" class="full" @change="patch('scoreType', $event)">
        <el-option v-if="value.qType !== 6" label="正向计分" value="positive" />
        <el-option v-if="value.qType !== 6" label="反向计分" value="negative" />
        <el-option v-if="value.qType === 6" label="注意力检测" value="attention" />
      </el-select>
      <span class="question-editor__hint">分值为最终分值，不自动反转。注意力题必须仅一个选项得 1 分，其余为 0 分。</span>
    </el-form-item>

    <el-form-item v-if="hasOptions" label="选项">
      <option-editor :value="value.options" :scoring-enabled="!!value.scoreType" :allow-other="[1, 2].includes(value.qType)"
                     @input="patch('options', $event)" />
    </el-form-item>

    <el-form-item v-if="value.qType >= 7 && value.inputCfg" label="填空配置">
      <input-config-editor :value="value.inputCfg" :q-type="value.qType" :options="value.options"
                           @input="patch('inputCfg', $event)" />
    </el-form-item>

    <el-form-item v-if="isMatrix" label="矩阵行">
      <div v-for="(item, index) in matrixRows" :key="item.key" class="question-editor__axis">
        <span>{{ item.key }}</span>
        <el-input :value="item.label" maxlength="600" placeholder="行文本" @input="patchAxis('rows', index, $event)" />
        <el-button icon="el-icon-delete" :disabled="matrixRows.length <= 1" @click="removeAxis('rows', index)" />
      </div>
      <el-button size="mini" icon="el-icon-plus" @click="addAxis('rows')">添加矩阵行</el-button>
    </el-form-item>

    <el-form-item v-if="isMatrix" label="矩阵列">
      <div v-for="(item, index) in matrixCols" :key="item.key" class="question-editor__axis">
        <span>{{ item.key }}</span>
        <el-input :value="item.label" maxlength="600" placeholder="列文本" @input="patchAxis('cols', index, $event)" />
        <el-button icon="el-icon-delete" :disabled="matrixCols.length <= 2" @click="removeAxis('cols', index)" />
      </div>
      <el-button size="mini" icon="el-icon-plus" @click="addAxis('cols')">添加矩阵列</el-button>
      <span class="question-editor__hint">行列 key 不随文本修改或删除重排，避免改变答案引用。</span>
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
import InputConfigEditor from './InputConfigEditor.vue'
import { changeQuestionType, nextAxisKey } from '@/utils/questionContract.mjs'

export default {
  name: 'QuestionEditor',

  components: { OptionEditor, InputConfigEditor },

  props: {
    value: { type: Object, required: true }
  },

  computed: {
    typeOptions () {
      return Q_TYPE_OPTIONS
    },

    hasOptions () {
      // 选择类和选项附填需要选项；多项填空和矩阵不需要。
      return [Q_TYPE.SINGLE, Q_TYPE.MULTIPLE, Q_TYPE.SCALE, Q_TYPE.ATTENTION, Q_TYPE.MULTIPLE_INPUT, Q_TYPE.SINGLE_NUMBER]
        .indexOf(Number(this.value.qType)) > -1
    },

    isMatrix () {
      return Number(this.value.qType) === Q_TYPE.MATRIX
    },

    typeChanged () {
      return Number(this.value.qType) !== Number(this.value._originalType || this.value.qType)
    },

    matrixRows () {
      return (this.value.matrixCfg && this.value.matrixCfg.rows) || []
    },

    matrixCols () {
      return (this.value.matrixCfg && this.value.matrixCfg.cols) || []
    }
  },

  methods: {
    patch (field, val) {
      if (field === 'qType') {
        if (val !== this.value.qType) this.$emit('input', changeQuestionType(this.value, val))
        return
      }
      const next = Object.assign({}, this.value, { [field]: val })
      if (field === 'options' && next.inputCfg) {
        const keys = new Set(val.map(option => option.key))
        if (next.qType === Q_TYPE.MULTIPLE_INPUT) {
          next.inputCfg = { ...next.inputCfg, fields: next.inputCfg.fields.filter(item => keys.has(item.key)).map(item => {
            const option = val.find(entry => entry.key === item.key)
            return { ...item, label: option.label || ('选项 ' + item.key) }
          }) }
        }
        if (next.qType === Q_TYPE.SINGLE_NUMBER) {
          const fixedValues = { ...next.inputCfg.fixedValues }
          Object.keys(fixedValues).forEach(key => { if (!keys.has(key)) delete fixedValues[key] })
          next.inputCfg = { ...next.inputCfg, fixedValues }
        }
      }
      if (field === 'scoreType' && !val) {
        next.scoreType = null
        next.options = (this.value.options || []).map(item => ({ ...item, score: null }))
      }
      this.$emit('input', next)
    },

    patchAxis (axis, index, label) {
      const values = this.value.matrixCfg[axis].map((item, i) => i === index ? { ...item, label } : item)
      this.patch('matrixCfg', { ...this.value.matrixCfg, [axis]: values })
    },

    addAxis (axis) {
      const values = this.value.matrixCfg[axis]
      const key = nextAxisKey(values, axis === 'rows' ? 'r' : 'c')
      this.patch('matrixCfg', { ...this.value.matrixCfg, [axis]: values.concat({ key, label: '' }) })
    },

    removeAxis (axis, index) {
      this.patch('matrixCfg', { ...this.value.matrixCfg, [axis]: this.value.matrixCfg[axis].filter((_, i) => i !== index) })
    }
  }
}

</script>

<style scoped>
.question-editor {
  max-width: 720px;
}

.full {
  width: 100%;
}

.question-editor__axis {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.question-editor__axis > span {
  min-width: 30px;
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
/* 手机端标签已改为顶部对齐（见模板 label-position），控件独占整行；
   说明文字改成块级另起一行，不再挤在数字框/开关旁边飘着。仅窄屏生效，PC 不变。 */
@media (max-width: 768px) {
  .question-editor__hint, .question-editor__warn { display: block; margin-top: 6px; }
}
</style>
