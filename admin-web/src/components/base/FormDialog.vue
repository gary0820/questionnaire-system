<template>
  <el-dialog
    :visible="visible"
    :title="title"
    :width="width"
    :close-on-click-modal="false"
    :close-on-press-escape="!loading"
    :show-close="!loading"
    append-to-body
    @update:visible="$emit('update:visible', $event)"
    @closed="onClosed"
  >
    <el-form
      ref="form"
      :model="model"
      :rules="rules"
      :label-width="labelWidth"
      :disabled="loading"
      @submit.native.prevent
    >
      <slot></slot>
    </el-form>

    <div slot="footer">
      <slot name="footer">
        <el-button :disabled="loading" @click="close">取消</el-button>
        <el-button type="primary" :loading="loading" @click="onSubmit">
          {{ confirmText }}
        </el-button>
      </slot>
    </div>
  </el-dialog>
</template>

<script>
/**
 * 表单弹窗：可见性 + 校验 + 提交 loading + 关闭清理
 *
 * 用法：
 *   <form-dialog :visible.sync="open" :model="form" :rules="rules" :loading="saving" @submit="save">
 *     <el-form-item label="姓名" prop="realName"><el-input v-model="form.realName" /></el-form-item>
 *   </form-dialog>
 *
 * ⚠️ 故意不调用 resetFields：el-form-item 的"初始值"是它 mounted 那一刻抓的，
 *    弹窗不销毁时，第二次打开用 resetFields 会退回第一次的旧数据 ——
 *    表现是"编辑 A 保存后再编辑 B，表单里还是 A 的内容"。
 *    正确做法：父组件每次打开时重新赋值 model，本组件只负责校验和关闭。
 *
 * 提交成功后由父组件把 visible 置 false，本组件不自己关 ——
 * 否则接口失败时弹窗已经关了，用户看不到错误提示。
 */
export default {
  name: 'FormDialog',

  props: {
    visible: { type: Boolean, default: false },
    title: { type: String, default: '' },
    width: { type: String, default: '520px' },
    labelWidth: { type: String, default: '96px' },
    model: { type: Object, default: () => ({}) },
    rules: { type: Object, default: () => ({}) },
    loading: { type: Boolean, default: false },
    confirmText: { type: String, default: '保存' }
  },

  methods: {
    onSubmit () {
      const form = this.$refs.form
      if (!form) {
        this.$emit('submit')
        return
      }
      form.validate(valid => {
        if (valid) this.$emit('submit')
      })
    },

    close () {
      this.$emit('update:visible', false)
    },

    onClosed () {
      // 只清校验痕迹，不清数据（数据由父组件负责）
      if (this.$refs.form) this.$refs.form.clearValidate()
      this.$emit('closed')
    },

    /** 父组件需要手动触发校验时用 */
    validate () {
      return this.$refs.form ? this.$refs.form.validate() : Promise.resolve(false)
    }
  }
}
</script>
