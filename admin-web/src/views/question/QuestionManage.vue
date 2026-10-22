<template>
  <div class="q-manage">
    <page-header
      title="题目管理"
      desc="question 表：左侧选问卷，右侧维护这套卷的题目与选项。选项以 JSON 存在题目行里，不单独建表。跳转规则在「跳转规则管理」。"
    >
      <template #actions>
        <el-button size="small" icon="el-icon-plus" @click="openCreate">新增题目</el-button>
        <el-button size="small" icon="el-icon-refresh" @click="reload">刷新</el-button>
      </template>
    </page-header>

    <div class="q-manage__body">
      <!-- 左：问卷列表（复用 SideNav，题库页是它最典型的用法） -->
      <aside class="q-manage__aside">
        <side-nav
          :items="questionnaireNav"
          :active="String(currentId)"
          title="问卷"
          @select="selectQuestionnaire"
        />
      </aside>

      <!-- 右：当前问卷的题目 -->
      <div class="q-manage__main">
        <section-card :title="currentQuestionnaire.name" :desc="questionnaireDesc">
          <template #extra>
            <el-tag v-if="currentQuestionnaire.status === 0" size="small" type="info">草稿</el-tag>
            <el-tag v-else-if="currentQuestionnaire.status === 1" size="small" type="success">已发布</el-tag>
            <el-tag v-else size="small" type="warning">已归档</el-tag>
          </template>

          <pro-table
            :data="questions"
            :total="questions.length"
            :show-pager="false"
            :page-size="questions.length || 1"
            @selection-change="onSelectionChange"
          >
            <template #toolbar>
              <div class="q-manage__bar">
                <el-radio-group v-model="typeFilter" size="mini">
                  <el-radio-button label="">全部</el-radio-button>
                  <el-radio-button label="1">单选</el-radio-button>
                  <el-radio-button label="2">多选</el-radio-button>
                  <el-radio-button label="3">量表</el-radio-button>
                  <el-radio-button label="4">填空</el-radio-button>
                  <el-radio-button label="5">矩阵</el-radio-button>
                  <el-radio-button label="6">注意力</el-radio-button>
                </el-radio-group>
                <span class="q-manage__count">
                  共 {{ filteredQuestions.length }} 题
                  <span v-if="selectedRows.length">· 已选 {{ selectedRows.length }}</span>
                </span>
              </div>
            </template>

            <el-table-column prop="qNo" label="题号" width="90" />
            <el-table-column label="题型" width="96">
              <template #default="{ row }">
                <el-tag size="mini" :type="typeTag(row.qType)">{{ typeLabel(row.qType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="title" label="题干" min-width="320" show-overflow-tooltip />
            <el-table-column prop="section" label="所属部分" width="180" show-overflow-tooltip />
            <el-table-column label="必答" width="72" align="center">
              <template #default="{ row }">
                <i
                  :class="row.isRequired ? 'el-icon-check q-manage__yes' : 'el-icon-minus q-manage__no'"
                ></i>
              </template>
            </el-table-column>
            <el-table-column label="选项数" width="84" align="center">
              <template #default="{ row }">{{ optionCount(row) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center">
              <template #default="{ row }">
                <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
                <confirm-button
                  text="删除"
                  message="删除后该题的作答记录仍会保留在 answers JSON 里，但不再参与统计。"
                  @confirm="removeQuestion(row)"
                />
              </template>
            </el-table-column>
          </pro-table>
        </section-card>
      </div>
    </div>

    <!-- 编辑抽屉：左边改、右边立刻看考生视角 -->
    <el-drawer
      :visible.sync="drawerVisible"
      :title="drawerTitle"
      size="960px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div class="q-manage__drawer">
        <div class="q-manage__drawer-main">
          <question-editor :value.sync="draft" />
        </div>
        <div class="q-manage__drawer-side">
          <div class="q-manage__side-title">考生看到的样子</div>
          <question-preview :question="draft" />
          <p class="q-manage__side-tip">
            预览可直接点选，底部显示的就是最终写进 answer.answers 的值形态。
          </p>
        </div>
      </div>

      <div class="q-manage__drawer-footer">
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" @click="saveDraft">保存</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script>
/**
 * 题目管理（question 表）
 *
 * 布局用 SideNav 做问卷切换 + 右侧题目表格，这是 SideNav 最典型的业务用法：
 * 左侧是"我在哪套卷里"，右侧是"这套卷里有什么"。
 *
 * 编辑用抽屉而不是弹窗：改题要同时看表单和考生视角，弹窗宽度不够，
 * 抽屉能并排放下「编辑区 + 实时预览」。
 *
 * ⚠️ 数据是示例值（question 服务未实现）。真实接口规划：
 *    GET    /api/question/list?questionnaireId=
 *    POST   /api/question
 *    PUT    /api/question/{id}
 *    DELETE /api/question/{id}
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SideNav from '@/components/base/SideNav.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import QuestionEditor from '@/components/biz/QuestionEditor.vue'
import QuestionPreview from '@/components/biz/QuestionPreview.vue'

import { Q_TYPE, Q_TYPE_LABEL } from '@shared/question'

export default {
  name: 'QuestionManageView',

  components: {
    PageHeader, SideNav, SectionCard, ProTable, ConfirmButton,
    QuestionEditor, QuestionPreview
  },

  data () {
    return {
      currentId: 1,
      typeFilter: '',
      selectedRows: [],
      drawerVisible: false,
      drawerTitle: '新增题目',
      isEdit: false,
      // 初始值写成字面量而不是 this.emptyQuestion()：
      // data() 阶段 data 自身还没建好，读 this.currentId 会是 undefined
      draft: {
        id: null,
        questionnaireId: 1,
        qNo: '',
        section: '',
        title: '',
        qType: Q_TYPE.SINGLE,
        isRequired: 1,
        scoreType: '',
        options: [
          { key: 'A', label: '', score: null, isOther: false },
          { key: 'B', label: '', score: null, isOther: false }
        ],
        matrixCfg: { rows: [], cols: [] }
      },

      // TODO 接 GET /api/questionnaire/list
      questionnaires: [
        { id: 1, name: '小学学生问卷', status: 1, qnCount: 4, allowMultiple: 1 },
        { id: 2, name: '初中学生问卷', status: 1, qnCount: 3, allowMultiple: 1 },
        { id: 3, name: '小学教师问卷', status: 0, qnCount: 2, allowMultiple: 0 },
        { id: 4, name: '小学校长问卷', status: 1, qnCount: 1, allowMultiple: 0 }
      ],

      // TODO 接 GET /api/question/list?questionnaireId=
      // 用 questionnaireId 区分属于哪套卷，切问卷时过滤
      allQuestions: [
        {
          id: 11, questionnaireId: 1, qNo: 'A1', section: '第一部分 基本信息',
          title: '你的性别是？', qType: Q_TYPE.SINGLE, isRequired: 1,
          options: [{ key: 'A', label: '男' }, { key: 'B', label: '女' }]
        },
        {
          id: 12, questionnaireId: 1, qNo: 'A2', section: '第一部分 基本信息',
          title: '你平时主要通过哪些方式了解课外知识？（可多选）', qType: Q_TYPE.MULTIPLE, isRequired: 1,
          options: [
            { key: 'A', label: '课外书' },
            { key: 'B', label: '电视 / 网络视频' },
            { key: 'C', label: '家人讲述' },
            { key: 'D', label: '其他', isOther: true }
          ]
        },
        {
          id: 13, questionnaireId: 1, qNo: 'B1', section: '第二部分 学习感受',
          title: '你对学校课后服务的满意程度', qType: Q_TYPE.SCALE, isRequired: 1,
          options: [
            { key: '1', label: '很不满意' }, { key: '2', label: '不太满意' },
            { key: '3', label: '一般' }, { key: '4', label: '比较满意' }, { key: '5', label: '很满意' }
          ]
        },
        {
          id: 14, questionnaireId: 1, qNo: 'B2', section: '第二部分 学习感受',
          title: '请对下列说法作出评价', qType: Q_TYPE.MATRIX, isRequired: 1,
          matrixCfg: {
            rows: [{ key: 'r1', label: '我喜欢上学' }, { key: 'r2', label: '我能按时完成作业' }],
            cols: [{ key: 'A', label: '不同意' }, { key: 'B', label: '一般' }, { key: 'C', label: '同意' }]
          }
        },
        {
          id: 21, questionnaireId: 2, qNo: 'A1', section: '第一部分 基本信息',
          title: '你所在年级是？', qType: Q_TYPE.SINGLE, isRequired: 1,
          options: [{ key: 'A', label: '七年级' }, { key: 'B', label: '八年级' }, { key: 'C', label: '九年级' }]
        },
        {
          id: 22, questionnaireId: 2, qNo: 'B1', section: '第二部分 学习情况',
          title: '你每天完成书面作业大约需要多少时间？', qType: Q_TYPE.TEXT, isRequired: 0, options: []
        },
        {
          id: 23, questionnaireId: 2, qNo: 'B2', section: '第二部分 学习情况',
          title: '本题请选择「同意」', qType: Q_TYPE.ATTENTION, isRequired: 1, scoreType: 'attention',
          options: [{ key: 'A', label: '不同意' }, { key: 'B', label: '一般' }, { key: 'C', label: '同意' }]
        },
        {
          id: 31, questionnaireId: 3, qNo: 'A1', section: '第一部分 基本信息',
          title: '你的教龄是？', qType: Q_TYPE.SINGLE, isRequired: 1,
          options: [{ key: 'A', label: '5 年以下' }, { key: 'B', label: '5-10 年' }, { key: 'C', label: '10 年以上' }]
        },
        {
          id: 32, questionnaireId: 3, qNo: 'B1', section: '第二部分 教学情况',
          title: '你对学校教研活动的建议', qType: Q_TYPE.TEXT, isRequired: 0, options: []
        },
        {
          id: 41, questionnaireId: 4, qNo: 'A1', section: '第一部分 学校情况',
          title: '学校现有专任教师人数', qType: Q_TYPE.TEXT, isRequired: 1, options: []
        }
      ]
    }
  },

  computed: {
    questionnaireNav () {
      return this.questionnaires.map(item => ({
        key: String(item.id),
        label: item.name,
        icon: 'el-icon-document',
        badge: item.qnCount
      }))
    },

    currentQuestionnaire () {
      return this.questionnaires.find(item => item.id === this.currentId) || {}
    },

    questionnaireDesc () {
      const q = this.currentQuestionnaire
      const mode = q.allowMultiple ? '允许多次提交' : '仅可提交一次'
      return '题目顺序按 order_no 排列 · ' + mode
    },

    questions () {
      return this.allQuestions.filter(item => item.questionnaireId === this.currentId)
    },

    filteredQuestions () {
      if (!this.typeFilter) return this.questions
      return this.questions.filter(item => String(item.qType) === this.typeFilter)
    }
  },

  created () {
    // 「问卷管理」的题目数列直接链到本页并带上 questionnaireId，这里接住
    const qid = Number(this.$route.query.questionnaireId)
    if (qid && this.questionnaires.some(item => item.id === qid)) {
      this.currentId = qid
    }
  },

  methods: {
    emptyQuestion () {
      return {
        id: null,
        questionnaireId: this.currentId,
        qNo: '',
        section: '',
        title: '',
        qType: Q_TYPE.SINGLE,
        isRequired: 1,
        scoreType: '',
        options: [
          { key: 'A', label: '', score: null, isOther: false },
          { key: 'B', label: '', score: null, isOther: false }
        ],
        matrixCfg: { rows: [], cols: [] }
      }
    },

    typeLabel (qType) {
      return Q_TYPE_LABEL[qType] || '未知'
    },

    typeTag (qType) {
      const map = { 1: '', 2: 'success', 3: 'warning', 4: 'info', 5: 'danger', 6: 'warning' }
      return map[qType] || 'info'
    },

    optionCount (row) {
      if (row.qType === Q_TYPE.MATRIX) {
        const cfg = row.matrixCfg || {}
        return ((cfg.rows || []).length * (cfg.cols || []).length) || 0
      }
      return (row.options || []).length
    },

    selectQuestionnaire (key) {
      this.currentId = Number(key)
      this.typeFilter = ''
      this.selectedRows = []
    },

    onSelectionChange (rows) {
      this.selectedRows = rows
    },

    openCreate () {
      this.isEdit = false
      this.drawerTitle = '新增题目'
      this.draft = this.emptyQuestion()
      this.drawerVisible = true
    },

    openEdit (row) {
      this.isEdit = true
      this.drawerTitle = '编辑题目 · ' + (row.qNo || row.id)
      // 深拷贝：直接引用表格行会让"取消"失效（改了就是改了）
      this.draft = JSON.parse(JSON.stringify(row))
      this.drawerVisible = true
    },

    saveDraft () {
      if (!this.draft.title || !this.draft.title.trim()) {
        this.$message.warning('题干不能为空')
        return
      }

      if (this.isEdit) {
        const index = this.allQuestions.findIndex(item => item.id === this.draft.id)
        if (index > -1) this.allQuestions.splice(index, 1, JSON.parse(JSON.stringify(this.draft)))
      } else {
        // 前端临时发号，真实实现由后端生成（UUID 或自增）
        const nextId = Math.max.apply(null, this.allQuestions.map(item => item.id)) + 1
        this.allQuestions.push(Object.assign({}, JSON.parse(JSON.stringify(this.draft)), {
          id: nextId,
          questionnaireId: this.currentId
        }))
        const qn = this.currentQuestionnaire
        if (qn) qn.qnCount = (qn.qnCount || 0) + 1
      }

      this.drawerVisible = false
      this.$message.success('已保存（本地示例数据，未落库）')
    },

    removeQuestion (row) {
      const index = this.allQuestions.findIndex(item => item.id === row.id)
      if (index > -1) this.allQuestions.splice(index, 1)
      const qn = this.currentQuestionnaire
      if (qn) qn.qnCount = Math.max((qn.qnCount || 1) - 1, 0)
      this.$message.success('已删除（本地示例数据）')
    },

    reload () {
      this.$message.success('已刷新（示例数据）')
    }
  }
}
</script>

<style scoped>
.q-manage__body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.q-manage__aside {
  width: 208px;
  flex: none;
  position: sticky;
  top: 16px;
}

.q-manage__main {
  flex: 1;
  min-width: 0;
}

.q-manage__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.q-manage__count {
  font-size: 12px;
  color: #909399;
}

.q-manage__yes {
  color: #67c23a;
}

.q-manage__no {
  color: #dcdfe6;
}

.q-manage__drawer {
  display: flex;
  gap: 20px;
  align-items: flex-start;
}

.q-manage__drawer-main {
  flex: 1;
  min-width: 0;
}

.q-manage__drawer-side {
  width: 380px;
  flex: none;
}

.q-manage__side-title {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}

.q-manage__side-tip {
  margin: 10px 0 0;
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.7;
}

.q-manage__drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  padding: 16px 0 4px;
  border-top: 1px solid #f0f2f5;
  margin-top: 16px;
}

@media (max-width: 1100px) {
  .q-manage__body {
    flex-direction: column;
  }

  .q-manage__aside {
    width: 100%;
    position: static;
  }

  .q-manage__drawer {
    flex-direction: column;
  }

  .q-manage__drawer-side {
    width: 100%;
  }
}
</style>
