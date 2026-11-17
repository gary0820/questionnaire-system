<template>
  <div class="qn-manage">
    <page-header title="问卷管理">
      <template #actions>
        <el-button v-permission="'survey:questionnaire:sync'" size="small" icon="el-icon-refresh"
                   :loading="syncing" @click="syncToRedis">{{ syncButtonText }}</el-button>
        <el-button v-permission="'survey:questionnaire:add'" size="small" type="primary" icon="el-icon-plus" :disabled="busy" @click="openCreate">新增问卷</el-button>
        <el-button size="small" icon="el-icon-refresh" :disabled="busy" @click="loadData">刷新</el-button>
      </template>
    </page-header>
    <el-alert class="qn-manage__notice" type="warning" :closable="false" show-icon
              title="已发布内容被编辑后会回到草稿，须重新发布。物理删除不可恢复，不会删除历史答案，但可能无法还原原题。" />
    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" />
    <pro-table :data="rows" :loading="loading" :total="rows.length" :show-pager="false"
               :page-size="rows.length || 1" row-key="id">
        <el-table-column prop="name" label="问卷名称" min-width="220" show-overflow-tooltip />
      <el-table-column prop="qnCount" label="题目数" width="90" align="center">
        <template #default="{ row }"><router-link v-permission="'survey:question:view'" :to="'/question?questionnaireId=' + row.id">{{ row.qnCount }}</router-link></template>
      </el-table-column>
      <el-table-column label="提交次数" width="110" align="center">
        <template #default="{ row }">{{ row.allowMultiple === 1 ? '允许多次' : '仅一次' }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" prop="sortNo" label="排序号" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }"><status-tag :value="row.status" :map="statusMap" /></template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="创建时间" width="165">
        <template #default="{ row }">{{ row.createTime ? row.createTime.replace('T', ' ') : '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" align="center">
        <template #default="{ row }">
          <el-button v-permission="'survey:questionnaire:edit'" type="text" size="mini" :disabled="busy" @click="openEdit(row)">编辑</el-button>
          <el-button v-permission="'survey:questionnaire:publish'" type="text" size="mini" :disabled="busy" :loading="busyId === row.id && busyAction === 'publish'" @click="publish(row)">{{ row.status === 1 ? '重新发布' : '发布' }}</el-button>
          <router-link v-permission="'survey:rule:view'" :to="'/rule?questionnaireId=' + row.id" class="qn-manage__link">规则</router-link>
          <confirm-button v-permission="'survey:questionnaire:remove'" text="删除" :disabled="busy" :loading="busyId === row.id && busyAction === 'delete'"
                          message="将不可恢复地物理删除问卷、所有题目和关联规则；历史答案/角色映射不删除，但可能无法回显原题。确定删除？"
                          @confirm="remove(row)" />
        </template>
      </el-table-column>
    </pro-table>
    <form-dialog :visible.sync="formOpen" :title="isEdit ? '编辑问卷' : '新增问卷'" :model="form"
                 :loading="saving" width="600px" @submit="save">
      <questionnaire-form v-model="form" :editing="isEdit" :initial-status="originalStatus" />
    </form-dialog>
  </div>
</template>

<script>
import PageHeader from '@/components/base/PageHeader.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import QuestionnaireForm from '@/components/biz/QuestionnaireForm.vue'
import { listQuestionnaires, createQuestionnaire, updateQuestionnaire, deleteQuestionnaire, publishQuestionnaire, startQuestionnaireCacheSync, getQuestionnaireCacheSyncTask } from '@/api/question'
import { questionnaireRequest } from '@/utils/questionContract.mjs'
import { displayErrorMessage } from '@shared/errorMessages.mjs'

export default {
  name: 'QuestionnaireManageView',
  components: { PageHeader, ProTable, FormDialog, StatusTag, ConfirmButton, QuestionnaireForm },
  data () {
    return {
      rows: [], loading: false, loadError: '', saving: false, busyId: null, busyAction: '',
      syncing: false, syncPolling: false, syncTask: null,
      formOpen: false, isEdit: false, originalStatus: 0,
      form: { id: null, name: '', allowMultiple: 1, sortNo: 0, status: 0 },
      statusMap: { 0: ['草稿', 'info'], 1: ['已发布', 'success'], 2: ['已归档', 'warning'] }
    }
  },
  computed: {
    busy () { return this.loading || this.saving || this.busyId !== null },
    syncButtonText () {
      if (!this.syncing) return '同步到 Redis'
      return this.syncTask ? `后台同步中 ${this.syncTask.progress || 0}%` : '正在提交同步任务…'
    }
  },
  created () { this.loadData() },
  beforeDestroy () { this.syncPolling = false },
  methods: {
    async syncToRedis () {
      if (this.syncing) return
      this.syncing = true
      this.syncPolling = true
      this.syncTask = null
      try {
        let task = await startQuestionnaireCacheSync()
        this.syncTask = task
        this.$message.info(task.status === 'RUNNING' ? '已有同步任务在后台运行，正在接入进度' : '同步任务已转到后台执行')
        while (this.syncPolling && task.status !== 'SUCCESS' && task.status !== 'FAILED') {
          await new Promise(resolve => setTimeout(resolve, 1000))
          if (!this.syncPolling) return
          task = await getQuestionnaireCacheSyncTask(task.taskId)
          this.syncTask = task
        }
        if (!this.syncPolling) return
        if (task.status === 'SUCCESS') {
          this.$message.success(`同步完成：整卷 ${task.paperCached || 0} 份，可选问卷列表 ${task.roleCached || 0} 份`)
        } else {
          this.$message.warning(`同步未完成：整卷已处理 ${task.paperProcessed || 0} 份，角色列表已处理 ${task.roleProcessed || 0} 份；请检查服务后重新执行`)
        }
      } catch (error) {
        if (this.syncPolling) this.$message.warning('同步任务未完成，可稍后重新点击「同步到 Redis」')
      } finally {
        this.syncPolling = false
        this.syncing = false
      }
    },
    async loadData () {
      this.loading = true
      this.loadError = ''
      try {
        this.rows = await listQuestionnaires()
      } catch (error) {
        this.loadError = '问卷加载失败，请检查服务后点击刷新：' + displayErrorMessage(error)
      } finally {
        this.loading = false
      }
    },
    openCreate () {
      this.isEdit = false
      this.originalStatus = 0
      this.form = { id: null, name: '', allowMultiple: 1, sortNo: 0, status: 0 }
      this.formOpen = true
    },
    openEdit (row) {
      this.isEdit = true
      this.originalStatus = row.status
      this.form = { id: row.id, name: row.name, allowMultiple: row.allowMultiple, sortNo: row.sortNo, status: row.status }
      this.formOpen = true
    },
    async save () {
      if (this.saving) return
      let payload
      try { payload = questionnaireRequest(this.form, this.isEdit) } catch (error) {
        this.$message.warning(displayErrorMessage(error, '请检查问卷信息'))
        return
      }
      this.saving = true
      try {
        if (this.isEdit) await updateQuestionnaire(this.form.id, payload)
        else await createQuestionnaire(payload)
        this.formOpen = false
        this.$message.success('问卷已保存到数据库')
        await this.loadData()
      } catch (error) {
        // API 错误由 request.js 提示；保留表单，不能伪装成功或丢掉用户输入。
      } finally { this.saving = false }
    },
    async publish (row) {
      if (this.busy) return
      this.busyId = row.id
      this.busyAction = 'publish'
      try {
        await this.$confirm('将校验整卷并发布「' + row.name + '」。答题批次内请勿再修改题库。继续？', '发布问卷', { type: 'warning' })
        await publishQuestionnaire(row.id)
        this.$message.success('问卷已发布，题库快照已刷新')
        await this.loadData()
      } catch (error) {
        // 取消不处理；接口校验失败仍保持原状态，由统一拦截器显示原因。
      } finally { this.busyId = null; this.busyAction = '' }
    },
    async remove (row) {
      if (this.busy) return
      this.busyId = row.id
      this.busyAction = 'delete'
      try {
        await deleteQuestionnaire(row.id)
        this.$message.success('问卷及其题目、规则已物理删除')
        await this.loadData()
      } catch (error) {
        // 失败时不从本地列表移除，数据库成功后再重新查询。
      } finally { this.busyId = null; this.busyAction = '' }
    }
  }
}
</script>

<style scoped>
.qn-manage__notice { margin-bottom: 16px; }
.qn-manage__link { margin: 0 12px; color: #409eff; text-decoration: none; }
</style>
