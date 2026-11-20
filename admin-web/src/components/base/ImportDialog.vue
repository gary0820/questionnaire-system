<template>
  <el-dialog
    :visible="visible"
    :title="title"
    :width="width"
    :close-on-click-modal="false"
    :show-close="!loading"
    append-to-body
    @update:visible="$emit('update:visible', $event)"
    @closed="reset"
  >
    <!-- ① 选文件 -->
    <div v-if="!result" class="import">
      <el-upload
        drag
        action="#"
        :auto-upload="false"
        :show-file-list="false"
        :accept="accept"
        :disabled="loading"
        :on-change="onFileChange"
      >
        <i class="el-icon-upload"></i>
        <div class="el-upload__text">把文件拖到此处，或<em>点击选择</em></div>
        <div slot="tip" class="import__tip">
          支持 {{ accept }}，单个文件不超过 {{ maxSize }} MB
        </div>
      </el-upload>

      <div v-if="file" class="import__file">
        <i class="el-icon-document"></i>
        <span class="import__name">{{ file.name }}</span>
        <span class="import__size">{{ sizeText }}</span>
      </div>

      <div class="import__actions">
        <el-link v-if="showTemplate" type="primary" :underline="false" @click="$emit('download-template')">
          <i class="el-icon-download"></i> 下载导入模板
        </el-link>
        <span v-if="hint" class="import__hint">{{ hint }}</span>
      </div>
    </div>

    <!-- ② 导入结果 -->
    <div v-else class="result">
      <i
        class="result__icon"
        :class="result.failed ? 'el-icon-warning result__icon--warn' : 'el-icon-success'"
      ></i>
      <p class="result__title">{{ result.failed ? '导入完成，但存在失败行' : '导入成功' }}</p>

      <div class="result__stats">
        <div class="result__stat">
          <span class="result__num">{{ result.total || 0 }}</span>
          <span class="result__label">总行数</span>
        </div>
        <div class="result__stat">
          <span class="result__num result__num--ok">{{ result.success || 0 }}</span>
          <span class="result__label">成功</span>
        </div>
        <div class="result__stat">
          <span class="result__num result__num--fail">{{ result.failed || 0 }}</span>
          <span class="result__label">失败</span>
        </div>
      </div>

      <p v-if="result.message" class="result__msg">{{ result.message }}</p>

      <div v-if="result.errors && result.errors.length" class="result__errors">
        <div v-for="(error, index) in displayedErrors" :key="index" class="result__error">
          <span v-if="error.lineNo">第 {{ error.lineNo }} 行</span>
          <span v-if="error.username"> · {{ error.username }}</span>
          <span>：{{ error.reason || '数据不正确' }}</span>
        </div>
        <div v-if="result.errors.length > displayedErrors.length" class="result__more">
          仅展示前 {{ displayedErrors.length }} 条错误，其余请按行号检查文件
        </div>
      </div>

      <el-link
        v-if="result.errorFileUrl"
        type="primary"
        :href="result.errorFileUrl"
        :download="result.errorFileName || undefined"
        :underline="false"
        class="result__download"
      >
        <i class="el-icon-download"></i> 下载失败明细
      </el-link>
    </div>

    <div slot="footer">
      <template v-if="!result">
        <el-button :disabled="loading" @click="$emit('update:visible', false)">取消</el-button>
        <el-button type="primary" :loading="loading" :disabled="!file" @click="start">
          {{ loading ? '导入中…' : '开始导入' }}
        </el-button>
      </template>
      <el-button v-else type="primary" @click="$emit('update:visible', false)">知道了</el-button>
    </div>
  </el-dialog>
</template>

<script>
/**
 * 导入弹窗：选文件 → 导入中 → 结果汇总
 *
 * 职责边界（很重要）：
 *   本组件**不发请求**。选好文件后 emit('upload', file)，
 *   由父组件调接口、拿到结果后通过 ref 调 setResult(...) 回填。
 *   这样做的好处是同一个弹窗能给"名单导入""题库导入""问卷导入"三处复用，
 *   各自接自己的接口，组件本身不认识任何业务。
 *
 * 用法：
 *   <import-dialog ref="importDlg" :visible.sync="open" show-template
 *     @download-template="downloadTemplate" @upload="doImport" />
 *   async doImport(file) {
 *     const res = await api.importUsers(file)
 *     this.$refs.importDlg.setResult({ total: res.total, success: res.success, failed: res.failed })
 *   }
 *
 * 为什么要"结果汇总"这一屏：
 *   27 万条名单一次导入，失败十几行是常态。只弹一句"导入完成"，
 *   用户根本不知道哪几行没进去，只能整批重来。
 */
export default {
  name: 'ImportDialog',

  props: {
    visible: { type: Boolean, default: false },
    title: { type: String, default: '批量导入' },
    width: { type: String, default: '520px' },
    showTemplate: { type: Boolean, default: false },
    accept: { type: String, default: '.xlsx,.xls' },
    maxSize: { type: Number, default: 10 },
    hint: { type: String, default: '' },
    loading: { type: Boolean, default: false }
  },

  data () {
    return {
      file: null,
      result: null
    }
  },

  computed: {
    sizeText () {
      if (!this.file) return ''
      const kb = this.file.size / 1024
      return kb > 1024 ? (kb / 1024).toFixed(1) + ' MB' : Math.round(kb) + ' KB'
    },
    displayedErrors () {
      return Array.isArray(this.result && this.result.errors)
        ? this.result.errors.slice(0, 20)
        : []
    }
  },

  methods: {
    onFileChange (file) {
      const name = (file.name || '').toLowerCase()
      const extOk = this.accept.split(',').some(ext => name.endsWith(ext.trim().toLowerCase()))
      if (!extOk) {
        this.$message.error('文件格式不支持，请选择 ' + this.accept + ' 文件')
        return
      }
      if (file.size / 1024 / 1024 > this.maxSize) {
        this.$message.error('文件超过 ' + this.maxSize + ' MB，请拆分后再导入')
        return
      }
      // el-upload 的 file 是包装对象，raw 才是原生 File
      this.file = file.raw || file
      this.result = null
    },

    start () {
      if (!this.file) return
      this.$emit('upload', this.file)
    },

    /**
     * 父组件导入完成后调用
     * @param {{total?: number, success?: number, failed?: number, message?: string, errorFileUrl?: string}} res
     */
    setResult (res) {
      this.result = Object.assign({ total: 0, success: 0, failed: 0 }, res || {})
    },

    reset () {
      this.file = null
      this.result = null
    }
  }
}
</script>

<style scoped>
.import__tip {
  font-size: 12px;
  color: #909399;
  margin-top: 6px;
}

.import__file {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 14px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-radius: 4px;
  font-size: 13px;
  color: #606266;
}

.import__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.import__size {
  flex: none;
  color: #909399;
  font-size: 12px;
}

.import__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  font-size: 12px;
}

.import__hint {
  color: #c0c4cc;
  text-align: right;
}

.result {
  text-align: center;
  padding: 8px 0 4px;
}

.result__icon {
  font-size: 44px;
  color: #67c23a;
}

.result__icon--warn {
  color: #e6a23c;
}

.result__title {
  margin: 10px 0 18px;
  font-size: 15px;
  color: #303133;
}

.result__stats {
  display: flex;
  justify-content: center;
  gap: 36px;
}

.result__stat {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.result__num {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
  font-variant-numeric: tabular-nums;
}

.result__num--ok {
  color: #67c23a;
}

.result__num--fail {
  color: #f56c6c;
}

.result__label {
  font-size: 12px;
  color: #909399;
  margin-top: 2px;
}

.result__msg {
  margin: 16px 0 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.6;
}

.result__errors {
  max-height: 180px;
  overflow: auto;
  margin: 14px auto 0;
  padding: 10px 12px;
  max-width: 440px;
  background: #fff7e6;
  border-radius: 4px;
  text-align: left;
}

.result__error,
.result__more {
  font-size: 12px;
  line-height: 1.7;
  color: #b26b00;
}

.result__more {
  margin-top: 4px;
  color: #909399;
}

.result__download {
  margin-top: 14px;
  font-size: 13px;
}
</style>
