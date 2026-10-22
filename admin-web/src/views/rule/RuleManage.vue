<template>
  <div class="rule-manage">
    <page-header
      title="跳转规则管理"
      desc="question_rule 表：源题选了某个选项后，对目标题做 显示 / 隐藏 / 必答 / 免答。按左侧问卷筛选源题。"
    >
      <template #actions>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增规则</el-button>
      </template>
    </page-header>

    <div class="rule-manage__body">
      <!-- 左：问卷筛选（复用 SideNav，与题目管理同款用法） -->
      <aside class="rule-manage__aside">
        <side-nav
          :items="questionnaireNav"
          :active="String(currentId)"
          title="问卷"
          @select="selectQuestionnaire"
        />
      </aside>

      <!-- 右：当前问卷的规则 -->
      <div class="rule-manage__main">
        <section-card :title="currentQuestionnaire.name || '—'" desc="只列「源题属于这套卷」的规则；目标题可以跨卷。">
          <pro-table
            :data="rules"
            :total="rules.length"
            :show-pager="false"
            :page-size="rules.length || 1"
            row-key="id"
          >
            <el-table-column label="源题（触发）" min-width="220">
              <template #default="{ row }">
                <div class="rule-manage__q">
                  <span class="rule-manage__qno">{{ qNoOf(row.sourceQuestionId) }}</span>
                  {{ shortTitle(titleOf(row.sourceQuestionId)) }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="触发值" width="130" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.triggerValue" size="mini">{{ row.triggerValue }}</el-tag>
                <span v-else class="rule-manage__any">任何选择</span>
              </template>
            </el-table-column>
            <el-table-column label="目标题" min-width="220">
              <template #default="{ row }">
                <div class="rule-manage__q">
                  <span class="rule-manage__qno">{{ qNoOf(row.targetQuestionId) }}</span>
                  {{ shortTitle(titleOf(row.targetQuestionId)) }}
                </div>
              </template>
            </el-table-column>
            <el-table-column label="动作" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="mini" :type="actionTag(row.action)">{{ actionLabel(row.action) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center">
              <template #default="{ row }">
                <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
                <confirm-button
                  text="删除"
                  message="删除后该跳转立即失效，答到源题时目标题恢复默认显示。"
                  @confirm="remove(row)"
                />
              </template>
            </el-table-column>
          </pro-table>
        </section-card>
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑规则' : '新增规则'"
      :model="form"
      :rules="rulesForm"
      :loading="saving"
      width="560px"
      @submit="save"
    >
      <el-form label-width="96px" size="small" @submit.native.prevent>
        <el-form-item label="源题" prop="sourceQuestionId">
          <el-select v-model="form.sourceQuestionId" placeholder="选了这题才评估规则" style="width: 100%">
            <el-option
              v-for="item in currentQuestions"
              :key="item.id"
              :label="item.qNo + ' ' + shortTitle(item.title)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="触发值">
          <el-input v-model="form.triggerValue" placeholder="如 A 或 A,B；留空 = 无论选什么都触发" />
        </el-form-item>
        <el-form-item label="目标题" prop="targetQuestionId">
          <el-select v-model="form.targetQuestionId" placeholder="被控制显示/必填的那道题" style="width: 100%">
            <el-option
              v-for="item in currentQuestions"
              :key="item.id"
              :label="item.qNo + ' ' + shortTitle(item.title)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="动作" prop="action">
          <el-radio-group v-model="form.action">
            <el-radio :label="1">显示</el-radio>
            <el-radio :label="2">隐藏</el-radio>
            <el-radio :label="3">必答</el-radio>
            <el-radio :label="4">免答</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </form-dialog>
  </div>
</template>

<script>
/**
 * 跳转规则管理（question_rule 表）
 *
 * 表结构里没有 questionnaire_id，规则是「题 ↔ 题」的，
 * 所以页面按「源题属于哪套卷」来归组筛选，新增规则时的题号选择也限定在当前卷。
 *
 * ⚠️ 数据是示例值（question 服务未实现）。真实接口规划：
 *    GET    /api/question/list?questionnaireId=   （渲染源题/目标题需要题目定义）
 *    GET    /api/rule/list?questionnaireId=
 *    POST   /api/rule
 *    PUT    /api/rule/{id}
 *    DELETE /api/rule/{id}
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SideNav from '@/components/base/SideNav.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'

export default {
  name: 'RuleManageView',

  components: { PageHeader, SideNav, SectionCard, ProTable, FormDialog, ConfirmButton },

  data () {
    return {
      currentId: 1,
      saving: false,
      formOpen: false,
      isEdit: false,

      // TODO 接 GET /api/questionnaire/list
      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '初中学生问卷' },
        { id: 3, name: '小学教师问卷' }
      ],

      // TODO 接 GET /api/question/list?questionnaireId=
      // 题号在这里只用于把 rule 里的 question_id 翻译成可读题干
      allQuestions: [
        { id: 11, questionnaireId: 1, qNo: 'A1', title: '你的性别是？' },
        { id: 12, questionnaireId: 1, qNo: 'A2', title: '你平时主要通过哪些方式了解课外知识？' },
        { id: 13, questionnaireId: 1, qNo: 'B1', title: '你对学校课后服务的满意程度' },
        { id: 14, questionnaireId: 1, qNo: 'B2', title: '请对下列说法作出评价' },
        { id: 21, questionnaireId: 2, qNo: 'A1', title: '你所在年级是？' },
        { id: 22, questionnaireId: 2, qNo: 'B1', title: '你每天完成书面作业大约需要多少时间？' }
      ],

      // TODO 接 GET /api/rule/list?questionnaireId=
      allRules: [
        // 选了 A2 的 D（其他）才追问 B1 的意见
        { id: 1, sourceQuestionId: 12, triggerValue: 'D', targetQuestionId: 13, action: 1 },
        // 无论 A1 选什么，B2 矩阵题都免答（示例）
        { id: 2, sourceQuestionId: 11, triggerValue: '', targetQuestionId: 14, action: 4 }
      ],

      form: this.emptyForm(),
      rulesForm: {
        sourceQuestionId: [{ required: true, message: '请选择源题', trigger: 'change' }],
        targetQuestionId: [{ required: true, message: '请选择目标题', trigger: 'change' }]
      }
    }
  },

  computed: {
    questionnaireNav () {
      return this.questionnaires.map(item => ({
        key: String(item.id),
        label: item.name,
        icon: 'el-icon-document'
      }))
    },

    currentQuestionnaire () {
      return this.questionnaires.find(item => item.id === this.currentId) || {}
    },

    currentQuestions () {
      return this.allQuestions.filter(item => item.questionnaireId === this.currentId)
    },

    /** 源题属于当前问卷的规则 */
    rules () {
      const qids = this.currentQuestions.map(item => item.id)
      return this.allRules.filter(item => qids.indexOf(item.sourceQuestionId) > -1)
    }
  },

  methods: {
    emptyForm () {
      return {
        id: null,
        sourceQuestionId: null,
        triggerValue: '',
        targetQuestionId: null,
        action: 1
      }
    },

    actionLabel (action) {
      const map = { 1: '显示', 2: '隐藏', 3: '必答', 4: '免答' }
      return map[action] || '未知'
    },

    actionTag (action) {
      const map = { 1: 'success', 2: 'danger', 3: 'warning', 4: 'info' }
      return map[action] || 'info'
    },

    qNoOf (id) {
      const q = this.allQuestions.find(item => item.id === id)
      return q ? q.qNo : '#' + id
    },

    titleOf (id) {
      const q = this.allQuestions.find(item => item.id === id)
      return q ? q.title : '题已删除（id=' + id + '）'
    },

    shortTitle (title) {
      return title.length > 18 ? title.slice(0, 18) + '…' : title
    },

    selectQuestionnaire (key) {
      this.currentId = Number(key)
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
      if (this.form.sourceQuestionId === this.form.targetQuestionId) {
        this.$message.warning('源题和目标题不能是同一道题')
        return
      }
      this.saving = true
      setTimeout(() => {
        this.saving = false
        if (this.isEdit) {
          const index = this.allRules.findIndex(item => item.id === this.form.id)
          if (index > -1) this.allRules.splice(index, 1, Object.assign({}, this.form))
        } else {
          const nextId = Math.max.apply(null, this.allRules.map(item => item.id)) + 1
          this.allRules.push(Object.assign({}, this.form, { id: nextId }))
        }
        this.formOpen = false
        this.$message.success('已保存（本地示例数据，未落库）')
      }, 400)
    },

    remove (row) {
      const index = this.allRules.findIndex(item => item.id === row.id)
      if (index > -1) this.allRules.splice(index, 1)
      this.$message.success('已删除（本地示例数据）')
    }
  }
}
</script>

<style scoped>
.rule-manage__body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.rule-manage__aside {
  width: 208px;
  flex: none;
  position: sticky;
  top: 16px;
}

.rule-manage__main {
  flex: 1;
  min-width: 0;
}

.rule-manage__q {
  display: flex;
  align-items: center;
  gap: 6px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.rule-manage__qno {
  flex: none;
  font-weight: 600;
  color: #606266;
}

.rule-manage__any {
  font-size: 12px;
  color: #c0c4cc;
}

@media (max-width: 1100px) {
  .rule-manage__body {
    flex-direction: column;
  }

  .rule-manage__aside {
    width: 100%;
    position: static;
  }
}
</style>
