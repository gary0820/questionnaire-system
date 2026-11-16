<template>
  <div class="rule-manage">
    <page-header title="跳转规则管理">
      <template #actions>
        <el-button v-permission="'survey:rule:add'" size="small" type="primary" icon="el-icon-plus" :disabled="busy || questions.length < 2 || !!loadError" @click="openCreate">新增规则</el-button>
        <el-button size="small" icon="el-icon-refresh" :disabled="busy" @click="reload">刷新</el-button>
      </template>
    </page-header>
    <el-alert class="rule-manage__notice" type="warning" :closable="false" show-icon
              title="规则增改删会使已发布问卷回草稿，须重新发布。同一目标题最多一条规则；不允许跨卷、反向或自引用。" />
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" />
    <el-alert v-if="!loading && !questionnaires.length && !loadError" title="暂无问卷，请先创建问卷并录入题目。" type="info" :closable="false" />
    <div class="rule-manage__body">
      <aside class="rule-manage__aside"><side-nav :items="questionnaireNav" :active="String(currentId || '')" title="问卷" @select="selectQuestionnaire" /></aside>
      <div v-if="currentId" class="rule-manage__main">
        <section-card :title="currentQuestionnaire.name || '加载中'">
          <pro-table :data="rules" :loading="loading" :total="rules.length" :show-pager="false" :page-size="rules.length || 1" row-key="id">
            <el-table-column label="源题" min-width="210">
              <template #default="{ row }">{{ questionOrderLabel(row.sourceQuestionId) }}</template>
            </el-table-column>
            <el-table-column v-if="!narrowScreen" label="条件" min-width="180">
              <template #default="{ row }">{{ conditionLabel(row) }}</template>
            </el-table-column>
            <el-table-column label="目标题" min-width="210">
              <template #default="{ row }">{{ questionOrderLabel(row.targetQuestionId) }}</template>
            </el-table-column>
            <el-table-column label="动作" width="90">
              <template #default="{ row }">{{ actionLabel(row.action) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140">
              <template #default="{ row }">
                <el-button v-permission="'survey:rule:edit'" type="text" size="mini" :disabled="busy" @click="openEdit(row)">编辑</el-button>
                <confirm-button v-permission="'survey:rule:remove'" text="删除" :disabled="busy" message="将物理删除此规则；已发布问卷回草稿，重新发布后才对新作答生效。确定删除？" @confirm="remove(row)" />
              </template>
            </el-table-column>
            <template #empty>
              <empty-state text="当前问卷还没有跳转规则">
                <el-button v-permission="'survey:rule:add'" size="small" type="primary"
                  :disabled="questions.length < 2" @click="openCreate">新增第一条规则</el-button>
              </empty-state>
            </template>
          </pro-table>
        </section-card>
      </div>
    </div>
    <form-dialog :visible.sync="formOpen" :title="isEdit ? '编辑规则' : '新增规则'" :model="form" :loading="saving" width="640px" @submit="save">
      <el-form-item label="源题">
        <el-select v-model="form.sourceQuestionId" placeholder="请选择源题" style="width:100%" @change="sourceChanged">
          <el-option v-for="item in questions" :key="item.id" :label="questionLabel(item.id)" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="触发选项">
        <el-select v-model="triggerKeys" multiple clearable :disabled="!choiceSource" placeholder="留空表示源题任意有效作答" style="width:100%">
          <el-option v-for="item in sourceOptions" :key="item.key" :label="item.key + ' · ' + item.label" :value="item.key" />
        </el-select>
        <div class="rule-manage__hint">多个选项任意一个命中即可；填空/矩阵源题只允许任意有效作答。未答不是命中。</div>
      </el-form-item>
      <el-form-item label="目标题">
        <el-select v-model="form.targetQuestionId" placeholder="请选择源题之后、尚未被其他规则控制的题目" style="width:100%">
          <el-option v-for="item in targetQuestions" :key="item.id" :label="questionLabel(item.id)" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="动作">
        <el-radio-group v-model="form.action">
          <el-radio :label="1">显示</el-radio><el-radio :label="2">隐藏</el-radio>
          <el-radio :label="3">必答</el-radio><el-radio :label="4">免答</el-radio>
        </el-radio-group>
        <div class="rule-manage__hint">显示/隐藏不改变基础必答；必答/免答不改变可见性。具体命中/未命中语义以题库契约为准。</div>
      </el-form-item>
    </form-dialog>
  </div>
</template>

<script>
import PageHeader from '@/components/base/PageHeader.vue'
import SideNav from '@/components/base/SideNav.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import EmptyState from '@/components/base/EmptyState.vue'
import {
  listQuestionnaireOptions,
  listQuestionOptions,
  listRules,
  createRule,
  updateRule,
  deleteRule
} from '@/api/question'
import { ruleRequest } from '@/utils/questionContract.mjs'
import { displayErrorMessage } from '@shared/errorMessages.mjs'

export default {
  name: 'RuleManageView',
  components: { PageHeader, SideNav, SectionCard, ProTable, FormDialog, ConfirmButton, EmptyState },
  data () {
    return {
      questionnaires: [], currentId: null, questions: [], rules: [],
      loading: false, loadError: '', saving: false, loadVersion: 0, formOpen: false, isEdit: false,
      form: { id: null, sourceQuestionId: null, targetQuestionId: null, triggerValue: '', action: 1 }
    }
  },
  computed: {
    busy () { return this.loading || this.saving },
    questionnaireNav () { return this.questionnaires.map(item => ({ key: String(item.id), label: item.name, disabled: this.busy })) },
    currentQuestionnaire () { return this.questionnaires.find(item => item.id === this.currentId) || {} },
    sourceQuestion () { return this.questions.find(item => item.id === this.form.sourceQuestionId) },
    choiceSource () { return !!this.sourceQuestion && [1, 2, 3, 6, 8, 9].includes(this.sourceQuestion.qType) },
    sourceOptions () { return this.choiceSource ? this.sourceQuestion.options : [] },
    targetQuestions () {
      if (!this.sourceQuestion) return []
      return this.questions.filter(item => item.orderNo > this.sourceQuestion.orderNo &&
        !this.rules.some(rule => rule.id !== this.form.id && rule.targetQuestionId === item.id))
    },
    triggerKeys: {
      get () { return this.form.triggerValue ? this.form.triggerValue.split(',') : [] },
      set (keys) { this.form.triggerValue = keys.join(',') }
    }
  },
  created () { this.reload() },
  beforeDestroy () { this.loadVersion++ },
  watch: {
    '$route.query.questionnaireId' (value) {
      const id = Number(value)
      if (id !== this.currentId && this.questionnaires.some(item => item.id === id)) this.selectQuestionnaire(String(id))
    }
  },
  methods: {
    actionLabel (action) { return { 1: '显示', 2: '隐藏', 3: '必答', 4: '免答' }[action] || '未知' },
    questionLabel (id) {
      const question = this.questions.find(item => item.id === id)
      return question ? (question.qNo || '#' + question.orderNo) + ' · ' + question.title : '题目 #' + id
    },
    questionOrderLabel (id) {
      const question = this.questions.find(item => item.id === id)
      if (!question) return '第 ? 题'
      return '第 ' + question.orderNo + ' 题 · ' + (question.qNo || question.title)
    },
    conditionLabel (row) {
      const source = this.questions.find(item => item.id === row.sourceQuestionId)
      if (!source || !row.triggerValue) return '有效作答'
      const labels = String(row.triggerValue).split(',').map(key => {
        const option = (source.options || []).find(item => item.key === key)
        return option ? option.label : key
      })
      return '选择 ' + labels.join(' / ')
    },
    async reload () {
      const version = ++this.loadVersion
      this.loading = true
      this.loadError = ''
      try {
        const rows = await listQuestionnaireOptions()
        if (version !== this.loadVersion) return
        this.questionnaires = rows
        const wanted = this.currentId || Number(this.$route.query.questionnaireId)
        this.currentId = rows.some(item => item.id === wanted) ? wanted : (rows[0] ? rows[0].id : null)
        await this.loadRules()
      } catch (error) {
        if (version === this.loadVersion) this.loadError = '问卷加载失败，请刷新：' + displayErrorMessage(error)
      } finally { if (version === this.loadVersion) this.loading = false }
    },
    async loadRules () {
      const version = ++this.loadVersion
      const id = this.currentId
      this.loading = true
      this.loadError = ''
      this.questions = []
      this.rules = []
      try {
        const [questions, rules] = id ? await Promise.all([listQuestionOptions(id), listRules(id)]) : [[], []]
        if (version === this.loadVersion && id === this.currentId) {
          this.questions = questions
          this.rules = rules
        }
      } catch (error) {
        if (version === this.loadVersion) this.loadError = '规则加载失败，请刷新：' + displayErrorMessage(error)
      } finally { if (version === this.loadVersion) this.loading = false }
    },
    selectQuestionnaire (key) {
      if (this.saving) return
      this.currentId = Number(key)
      this.loadRules()
    },
    sourceChanged () {
      this.form.targetQuestionId = null
      this.form.triggerValue = ''
    },
    openCreate () {
      this.isEdit = false
      this.form = { id: null, sourceQuestionId: null, targetQuestionId: null, triggerValue: '', action: 1 }
      this.formOpen = true
    },
    openEdit (row) {
      this.isEdit = true
      this.form = { ...row, triggerValue: row.triggerValue || '' }
      this.formOpen = true
    },
    async save () {
      if (this.saving) return
      let payload
      try { payload = ruleRequest(this.form, this.questions, this.rules) } catch (error) {
        this.$message.warning(displayErrorMessage(error, '请检查规则信息'))
        return
      }
      this.saving = true
      try {
        if (this.isEdit) await updateRule(this.form.id, payload)
        else await createRule(payload)
        this.formOpen = false
        this.$message.success('规则已保存；如原卷已发布，现已回草稿，请重新发布')
        await this.reload()
      } catch (error) {
        // 服务端校验失败保留表单；不静默修改本地规则。
      } finally { this.saving = false }
    },
    async remove (row) {
      if (this.busy) return
      this.saving = true
      try {
        await deleteRule(row.id)
        this.$message.success('规则已物理删除，请核对后重新发布')
        await this.reload()
      } catch (error) {
        // request.js 负责展示后端错误；失败不移除列表行。
      } finally { this.saving = false }
    }
  }
}
</script>

<style scoped>
.rule-manage__notice { margin-bottom: 16px; }
.rule-manage__body { display: flex; gap: 20px; align-items: flex-start; }
.rule-manage__aside { width: 208px; flex: none; }
.rule-manage__main { flex: 1; min-width: 0; }
.rule-manage__hint { font-size: 12px; color: #909399; line-height: 1.6; }
@media (max-width: 1100px) {
  .rule-manage__body { flex-direction: column; }
  .rule-manage__aside, .rule-manage__main { width: 100%; }
}
</style>
