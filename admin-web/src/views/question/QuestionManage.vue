<template>
  <div class="q-manage">
    <page-header title="题目管理">
      <template #actions>
        <el-button v-permission="'survey:question:add'" size="small" type="primary" icon="el-icon-plus" :disabled="busy || !currentId || !!loadError" @click="openCreate">新增题目</el-button>
        <el-button v-permission="'survey:rule:view'" size="small" icon="el-icon-share"
          :disabled="!currentId" @click="$router.push('/rule?questionnaireId=' + currentId)">跳转规则</el-button>
        <el-button size="small" icon="el-icon-refresh" :disabled="busy" @click="reload">刷新</el-button>
      </template>
    </page-header>
    <el-alert class="q-manage__notice" type="warning" :closable="false" show-icon
              title="编辑已发布题目会使整卷回草稿，须到问卷管理重新发布。单版本题库无法保证历史答案按原题回显。" />
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" />
    <el-alert v-if="!loading && !questionnaires.length && !loadError" title="暂无问卷，请先到问卷管理创建草稿。" type="info" :closable="false" />
    <div class="q-manage__body">
      <aside class="q-manage__aside"><side-nav :items="questionnaireNav" :active="String(currentId || '')" title="问卷" @select="selectQuestionnaire" /></aside>
      <div v-if="currentId" class="q-manage__main">
        <section-card :title="currentQuestionnaire.name || '加载中'">
          <template #extra><el-tag size="small" :type="currentQuestionnaire.status === 1 ? 'success' : 'info'">{{ statusLabel }}</el-tag></template>
          <pro-table :data="filteredQuestions" :loading="loading" :total="filteredQuestions.length" :show-pager="false"
                     :page-size="filteredQuestions.length || 1" :index="!narrowScreen" row-key="id">
            <template #toolbar>
              <el-select v-if="narrowScreen" v-model="typeFilter" size="mini" class="q-manage__type-select" placeholder="全部题型">
                <el-option label="全部题型" value="" />
                <el-option v-for="item in typeOptions" :key="item.value" :label="item.label" :value="String(item.value)" />
              </el-select>
              <el-radio-group v-else v-model="typeFilter" size="mini" class="q-manage__type-tabs">
                <el-radio-button label="">全部</el-radio-button>
                <el-radio-button v-for="item in typeOptions" :key="item.value" :label="String(item.value)">{{ item.label }}</el-radio-button>
              </el-radio-group>
            </template>
            <el-table-column v-if="!narrowScreen" prop="qNo" label="题号" width="90" />
            <!-- 手机端：把「操作」挪到第一列，不用横滚到表格最右就能触发 -->
            <el-table-column v-if="narrowScreen" label="操作" width="92" align="center">
              <template #default="{ row }">
                <el-button type="primary" size="mini" @click="openActions(row)">操作</el-button>
              </template>
            </el-table-column>
            <el-table-column label="题型" :width="narrowScreen ? 80 : 90"><template #default="{ row }">{{ typeLabel(row.qType) }}</template></el-table-column>
            <el-table-column prop="title" label="题干" :min-width="narrowScreen ? 120 : 180" show-overflow-tooltip />
            <el-table-column v-if="!narrowScreen" prop="section" label="所属部分" width="150" show-overflow-tooltip />
            <el-table-column v-if="!narrowScreen" label="必答" width="65"><template #default="{ row }">{{ row.isRequired === 1 ? '是' : '否' }}</template></el-table-column>
            <el-table-column v-if="!narrowScreen" label="操作" width="140">
              <template #default="{ row }">
                <div class="q-manage__ops">
                  <el-button v-permission="'survey:question:edit'" type="text" size="mini" :disabled="busy" @click="openEdit(row)">编辑</el-button>
                  <confirm-button v-permission="'survey:question:remove'" text="删除" :disabled="busy" message="将不可恢复地物理删除该题及以它为源/目的规则；已发布问卷会回草稿。历史答案不删除，但可能无法回显原题。" @confirm="removeQuestion(row)" />
                </div>
              </template>
            </el-table-column>
          </pro-table>
        </section-card>
      </div>
    </div>
    <el-drawer :visible.sync="drawerVisible" :title="isEdit ? '编辑题目' : '新增题目'" size="92%"
               :wrapper-closable="false" :before-close="closeDrawer" destroy-on-close>
      <div v-loading="saving" class="q-manage__editor-wrap">
        <div class="q-manage__drawer">
          <div class="q-manage__drawer-main"><question-editor v-model="draft" /></div>
          <div class="q-manage__drawer-side"><h4>答卷端预览</h4><question-preview :question="draft" /></div>
        </div>
        <div class="q-manage__drawer-footer">
          <el-button :disabled="saving" @click="drawerVisible = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveDraft">保存</el-button>
        </div>
      </div>
    </el-drawer>
    <!-- 手机端：点行首「操作」后从底部弹出的大按钮菜单 -->
    <el-drawer v-if="narrowScreen" :visible.sync="actionVisible" direction="btt" size="290px"
               :with-header="false" :wrapper-closable="true" append-to-body destroy-on-close>
      <div class="q-manage__action-sheet">
        <div class="q-manage__action-title">题目操作</div>
        <div v-if="actionRow" class="q-manage__action-q">{{ typeLabel(actionRow.qType) }} · {{ actionRow.title }}</div>
        <el-button class="q-manage__action-btn" type="primary" size="medium" icon="el-icon-edit" :disabled="busy" @click="doActionEdit">编辑题目</el-button>
        <confirm-button class="q-manage__action-btn" type="danger" size="medium" text="删除题目" :disabled="busy"
                        message="将不可恢复地物理删除该题及以它为源/目的规则；已发布问卷会回草稿。历史答案不删除，但可能无法回显原题。" @confirm="doActionDelete" />
        <el-button class="q-manage__action-btn q-manage__action-cancel" size="medium" @click="actionVisible = false">取消</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script>
import PageHeader from '@/components/base/PageHeader.vue'
import SideNav from '@/components/base/SideNav.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import QuestionEditor from '@/components/biz/QuestionEditor.vue'
import QuestionPreview from '@/components/biz/QuestionPreview.vue'
import { Q_TYPE_LABEL, Q_TYPE_OPTIONS } from '@shared/question'
import { listQuestionnaireOptions, listQuestions, createQuestion, updateQuestion, deleteQuestion } from '@/api/question'
import { emptyQuestion, questionRequest } from '@/utils/questionContract.mjs'
import { displayErrorMessage } from '@shared/errorMessages.mjs'

export default {
  name: 'QuestionManageView',
  components: { PageHeader, SideNav, SectionCard, ProTable, ConfirmButton, QuestionEditor, QuestionPreview },
  data () {
    return {
      questionnaires: [], currentId: null, questions: [], typeFilter: '',
      loading: false, loadError: '', saving: false, loadVersion: 0,
      drawerVisible: false, isEdit: false, draft: emptyQuestion(null, 1),
      actionVisible: false, actionRow: null
    }
  },
  computed: {
    busy () { return this.loading || this.saving },
    questionnaireNav () {
      return this.questionnaires.map(item => ({ key: String(item.id), label: item.name, badge: item.qnCount, disabled: this.busy }))
    },
    currentQuestionnaire () { return this.questionnaires.find(item => item.id === this.currentId) || {} },
    statusLabel () { return ['草稿', '已发布', '已归档'][this.currentQuestionnaire.status] || '—' },
    typeOptions () { return Q_TYPE_OPTIONS },
    filteredQuestions () { return this.typeFilter ? this.questions.filter(item => String(item.qType) === this.typeFilter) : this.questions }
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
    typeLabel (type) { return Q_TYPE_LABEL[type] || '未知' },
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
        await this.loadQuestions()
      } catch (error) {
        if (version === this.loadVersion) this.loadError = '问卷加载失败，请刷新：' + displayErrorMessage(error)
      } finally { if (version === this.loadVersion) this.loading = false }
    },
    async loadQuestions () {
      const version = ++this.loadVersion
      const id = this.currentId
      this.questions = []
      this.loadError = ''
      this.loading = true
      try {
        const rows = id ? await listQuestions(id) : []
        if (version === this.loadVersion && id === this.currentId) this.questions = rows
      } catch (error) {
        if (version === this.loadVersion) this.loadError = '题目加载失败，请刷新：' + displayErrorMessage(error)
      } finally { if (version === this.loadVersion) this.loading = false }
    },
    selectQuestionnaire (key) {
      if (this.saving) return
      this.currentId = Number(key)
      this.typeFilter = ''
      this.loadQuestions()
    },
    openCreate () {
      this.isEdit = false
      this.draft = emptyQuestion(this.currentId, Math.max(0, ...this.questions.map(item => item.orderNo)) + 1)
      this.drawerVisible = true
    },
    openEdit (row) {
      this.isEdit = true
      this.draft = { ...JSON.parse(JSON.stringify(row)), _originalType: row.qType }
      this.drawerVisible = true
    },
    openActions (row) { this.actionRow = row; this.actionVisible = true },
    doActionEdit () { const row = this.actionRow; this.actionVisible = false; if (row) this.openEdit(row) },
    doActionDelete () { const row = this.actionRow; this.actionVisible = false; if (row) this.removeQuestion(row) },
    closeDrawer (done) { if (!this.saving) done() },
    async saveDraft () {
      if (this.saving) return
      let payload
      try {
        payload = questionRequest(this.draft)
        if (this.questions.some(item => item.id !== this.draft.id && item.orderNo === payload.orderNo)) throw new Error('同卷题目顺序不能重复')
      } catch (error) {
        this.$message.warning(displayErrorMessage(error, '请检查题目信息'))
        return
      }
      this.saving = true
      try {
        if (this.isEdit) await updateQuestion(this.draft.id, payload)
        else await createQuestion(payload)
        this.drawerVisible = false
        this.$message.success('题目已保存；如原卷已发布，现已回草稿，请重新发布')
        await this.reload()
      } catch (error) {
        // 后端引用/并发校验失败时保留抽屉和输入；request.js 已显示原因。
      } finally { this.saving = false }
    },
    async removeQuestion (row) {
      if (this.busy) return
      this.saving = true
      try {
        await deleteQuestion(row.id)
        this.$message.success('题目及关联规则已物理删除，请核对后重新发布')
        await this.reload()
      } catch (error) {
        // 不做本地假删除，始终以数据库响应为准。
      } finally { this.saving = false }
    }
  }
}
</script>

<style scoped>
.q-manage__notice { margin-bottom: 16px; }
/* 题型筛选项多达 10 个，窄屏下 radio-button 会断成三行参差；
   改成单行横向滚动，保留全部选项又不再挤乱。 */
.q-manage__type-tabs { display: flex; flex-wrap: nowrap; max-width: 100%; overflow-x: auto; }
.q-manage__type-tabs::-webkit-scrollbar { height: 0; }
/* 手机端题型筛选收成一个下拉框，避免 10 个按钮挤成多行 */
.q-manage__type-select { width: 100%; max-width: 200px; }
/* 操作列两个按钮默认会在窄列里上下换行，把行撑得很高；
   用 nowrap 强制横排，间距用 margin（项目兼容红线不用 gap）。 */
.q-manage__ops { display: flex; align-items: center; justify-content: center; flex-wrap: nowrap; white-space: nowrap; }
.q-manage__ops .el-button + .el-button { margin-left: 4px; }
/* 手机端底部操作菜单：整行大按钮 + 44px 触摸热区，间距用 margin 不用 gap */
.q-manage__action-sheet { padding: 18px 20px calc(16px + env(safe-area-inset-bottom)); }
.q-manage__action-title { font-size: 15px; font-weight: 600; color: #303133; text-align: center; }
.q-manage__action-q { margin: 6px 0 16px; font-size: 12px; color: #909399; text-align: center; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.q-manage__action-btn.el-button { display: block; width: 100%; height: 44px; margin: 0 0 12px; font-size: 15px; }
.q-manage__action-btn.el-button:last-child { margin-bottom: 0; }
.q-manage__body, .q-manage__drawer { display: flex; gap: 20px; align-items: flex-start; }
.q-manage__aside { width: 208px; flex: none; }
.q-manage__main { flex: 1; min-width: 0; }
/* 抽屉里左右对半：预览原来写死 360px，题干稍长就折成好几行，
   量表、矩阵题在这么窄的框里也看不出答卷端的真实排版。 */
.q-manage__drawer-main { flex: 1 1 52%; min-width: 0; }
.q-manage__drawer-side { flex: 1 1 48%; min-width: 320px; }
.q-manage__editor-wrap { padding: 0 24px 24px; height: calc(100vh - 100px); overflow: auto; }
.q-manage__drawer-footer { display: flex; justify-content: flex-end; gap: 8px; padding: 16px 0; }
@media (max-width: 1100px) {
  .q-manage__body, .q-manage__drawer { flex-direction: column; }
  .q-manage__aside { width: 100%; }
  .q-manage__main, .q-manage__drawer-main, .q-manage__drawer-side { width: 100%; flex: 1 1 auto; min-width: 0; }
}
</style>
