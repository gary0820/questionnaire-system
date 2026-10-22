<template>
  <div class="qn-manage">
    <page-header
      title="问卷管理"
      desc="questionnaire 表：一行 = 一套卷。只有「已发布」的问卷会出现在考生登录页；题目在「题目管理」维护。"
    >
      <template #actions>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增问卷</el-button>
      </template>
    </page-header>

    <pro-table
      :data="rows"
      :total="rows.length"
      :show-pager="false"
      :page-size="rows.length || 1"
      row-key="id"
    >
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="问卷名称" min-width="240" show-overflow-tooltip />
      <el-table-column prop="qnCount" label="题目数" width="90" align="center">
        <template #default="{ row }">
          <router-link class="qn-manage__link" :to="'/question?questionnaireId=' + row.id">
            {{ row.qnCount }}
          </router-link>
        </template>
      </el-table-column>
      <el-table-column label="提交次数" width="110" align="center">
        <template #default="{ row }">
          <el-tag size="mini" :type="row.allowMultiple ? 'info' : 'warning'">
            {{ row.allowMultiple ? '允许多次' : '仅一次' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="sortNo" label="排序号" width="80" align="center" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="140" align="center">
        <template #default="{ row }">
          <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
          <confirm-button
            text="删除"
            message="删除后历史答卷的 questionnaire_id 会变孤儿，统计里这卷的名字会显示不出来。确定要删？"
            @confirm="remove(row)"
          />
        </template>
      </el-table-column>
    </pro-table>

    <!-- 新增 / 编辑 -->
    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑问卷' : '新增问卷'"
      :model="form"
      :loading="saving"
      width="560px"
      @submit="save"
    >
      <questionnaire-form :value.sync="form" />
    </form-dialog>
  </div>
</template>

<script>
/**
 * 问卷管理（questionnaire 表）
 *
 * 只管「卷子本身」：名称、提交次数策略、排序、状态。
 * 卷子里的题去「题目管理」，能答这套卷的角色去「角色管理」。
 *
 * ⚠️ 数据是示例值（question 服务未实现）。真实接口规划：
 *    GET    /api/questionnaire/list
 *    POST   /api/questionnaire
 *    PUT    /api/questionnaire/{id}
 *    DELETE /api/questionnaire/{id}
 */
import PageHeader from '@/components/base/PageHeader.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import QuestionnaireForm from '@/components/biz/QuestionnaireForm.vue'

export default {
  name: 'QuestionnaireManageView',

  components: { PageHeader, ProTable, FormDialog, StatusTag, ConfirmButton, QuestionnaireForm },

  data () {
    return {
      saving: false,
      formOpen: false,
      isEdit: false,

      // 0 草稿 / 1 已发布 / 2 已归档
      statusMap: {
        0: ['草稿', 'info'],
        1: ['已发布', 'success'],
        2: ['已归档', 'warning']
      },

      // TODO 接 GET /api/questionnaire/list
      rows: [
        { id: 1, name: '小学学生问卷', status: 1, sortNo: 10, allowMultiple: 1, qnCount: 4, createTime: '2026-10-01 09:00' },
        { id: 2, name: '初中学生问卷', status: 1, sortNo: 10, allowMultiple: 1, qnCount: 3, createTime: '2026-10-01 09:00' },
        { id: 3, name: '小学教师问卷', status: 0, sortNo: 30, allowMultiple: 0, qnCount: 2, createTime: '2026-10-05 14:20' },
        { id: 4, name: '小学校长问卷', status: 1, sortNo: 50, allowMultiple: 0, qnCount: 1, createTime: '2026-10-08 10:11' }
      ],

      form: this.emptyForm()
    }
  },

  methods: {
    emptyForm () {
      return { id: null, name: '', allowMultiple: 1, sortNo: 0, status: 0 }
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    openEdit (row) {
      this.isEdit = true
      this.form = JSON.parse(JSON.stringify(row))
      this.formOpen = true
    },

    save () {
      if (!this.form.name || !this.form.name.trim()) {
        this.$message.warning('问卷名称不能为空')
        return
      }
      this.saving = true
      // 模拟一次请求耗时，让 FormDialog 的 loading 有东西可演
      setTimeout(() => {
        this.saving = false
        if (this.isEdit) {
          const index = this.rows.findIndex(item => item.id === this.form.id)
          if (index > -1) this.rows.splice(index, 1, Object.assign({}, this.form))
        } else {
          const nextId = Math.max.apply(null, this.rows.map(item => item.id)) + 1
          this.rows.push(Object.assign({}, this.form, {
            id: nextId,
            qnCount: 0,
            createTime: new Date().toISOString().slice(0, 16).replace('T', ' ')
          }))
        }
        this.formOpen = false
        this.$message.success('已保存（本地示例数据，未落库）')
      }, 400)
    },

    remove (row) {
      const index = this.rows.findIndex(item => item.id === row.id)
      if (index > -1) this.rows.splice(index, 1)
      this.$message.success('已删除（本地示例数据）')
    }
  }
}
</script>

<style scoped>
.qn-manage__link {
  color: #409eff;
  text-decoration: none;
}

.qn-manage__link:hover {
  text-decoration: underline;
}
</style>
