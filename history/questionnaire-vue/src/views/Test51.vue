<template>
  <div class="questionnaire-container">
    <!-- 用户信息栏 -->
    <div class="user-info-bar">
      <div class="user-info">
        <span class="username">欢迎您，{{ username }}</span>
      </div>
      <button class="logout-btn" @click="handleLogout">退出登录</button>
    </div>

    <!-- 标题区 -->
    <div class="questionnaire-header">
      <h1 class="title">贵州省2025年义务教育质量监测校长问卷-小学学段</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的校长：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！欢迎您参加本次问卷调查。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;本次调查的目的是了解贵校当前义务教育质量优质均衡创建过程中与学生学业发展相关的学校管理现状。您的回答没有对错之分，请按照您的真实想法和实际情况作答。问卷包含选择题和填空题两类题型。</p>
      </div>
    </div>

    <!-- 第一部分 学校背景信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 学校背景信息</h2>
      <div v-for="q in part1Questions" :key="q.id" class="question" :id="'question' + q.id">
        <p class="question-text" v-if="q.type !== 'inline'">{{ q.label }}</p>
        
        <!-- Inline Text / Fill-in Questions -->
        <div v-if="q.type === 'inline'" class="inline-question-container">
           <div class="inline-content">
              <template v-for="(seg, sIdx) in q.segments">
                <br :key="'br'+sIdx" v-if="seg.newline" />
                <span :key="'t'+sIdx" v-else-if="!seg.isInput" class="text-segment">{{ seg.text }}</span>
                <input :key="'i'+sIdx" v-else
                       type="text" 
                       class="inline-input" 
                       v-model="formData[seg.key]"
                       :style="{ width: seg.width || '60px' }"
                >
              </template>
           </div>
        </div>

        <!-- 单选题 -->
        <div v-if="q.type === 'radio'" class="options">
          <label v-for="option in q.options" :key="option.value">
            <input type="radio" :name="'q'+q.id" v-model="formData['question' + q.id]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第二部分 学校师资队伍 -->
    <div class="section">
      <h2 class="section-title">第二部分 学校师资队伍</h2>
      <div v-for="q in part2Questions" :key="q.id" class="question" :id="'question' + q.id">
        <p class="question-text" v-if="q.type !== 'inline'">{{ q.label }}</p>
        
        <div v-if="q.type === 'inline'" class="inline-question-container">
           <div class="inline-content">
              <template v-for="(seg, sIdx) in q.segments">
                <br :key="'br'+sIdx" v-if="seg.newline" />
                <span :key="'t'+sIdx" v-else-if="!seg.isInput" class="text-segment">{{ seg.text }}</span>
                <input :key="'i'+sIdx" v-else
                       type="text" 
                       class="inline-input" 
                       v-model="formData[seg.key]"
                       :style="{ width: seg.width || '60px' }"
                >
              </template>
           </div>
        </div>

        <div v-if="q.type === 'radio'" class="options">
          <label v-for="option in q.options" :key="option.value">
            <input type="radio" :name="'q'+q.id" v-model="formData['question' + q.id]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第三部分 教学资源配备 -->
    <div class="section">
      <h2 class="section-title">第三部分 教学资源配备</h2>
      <div v-for="q in part3Questions" :key="q.id" class="question" :id="'question' + q.id">
        <p class="question-text" v-if="q.type !== 'inline'">{{ q.label }}</p>
        
        <div v-if="q.type === 'inline'" class="inline-question-container">
           <div class="inline-content">
              <template v-for="(seg, sIdx) in q.segments">
                <br :key="'br'+sIdx" v-if="seg.newline" />
                <span :key="'t'+sIdx" v-else-if="!seg.isInput" class="text-segment">{{ seg.text }}</span>
                <input :key="'i'+sIdx" v-else
                       type="text" 
                       class="inline-input" 
                       v-model="formData[seg.key]"
                       :style="{ width: seg.width || '60px' }"
                >
              </template>
           </div>
        </div>

        <div v-if="q.type === 'radio'" class="options">
          <label v-for="option in q.options" :key="option.value">
            <input type="radio" :name="'q'+q.id" v-model="formData['question' + q.id]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第四部分 教育教学管理状况 -->
    <div class="section">
      <h2 class="section-title">第四部分 教育教学管理状况</h2>
      <div v-for="q in part4Questions" :key="q.id" class="question" :id="'question' + q.id">
        <p class="question-text" v-if="q.type !== 'inline'">{{ q.label }}</p>
        
        <div v-if="q.type === 'inline'" class="inline-question-container">
           <div class="inline-content">
              <template v-for="(seg, sIdx) in q.segments">
                <br :key="'br'+sIdx" v-if="seg.newline" />
                <span :key="'t'+sIdx" v-else-if="!seg.isInput" class="text-segment">{{ seg.text }}</span>
                <input :key="'i'+sIdx" v-else
                       type="text" 
                       class="inline-input" 
                       v-model="formData[seg.key]"
                       :style="{ width: seg.width || '60px' }"
                >
              </template>
           </div>
        </div>

        <div v-if="q.type === 'radio'" class="options">
          <label v-for="option in q.options" :key="option.value">
            <input type="radio" :name="'q'+q.id" v-model="formData['question' + q.id]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>

        <!-- 多选题 -->
        <div v-if="q.type === 'checkbox'" class="options">
          <div v-for="option in q.options" :key="option.value" class="checkbox-option-wrapper">
            <label>
              <input type="checkbox" v-model="formData['question' + q.id]" :value="option.value" @change="handleCheckboxChange(q.id, option, $event)">
              <span class="option-label">{{ option.value }}. {{ option.label }}</span>
            </label>
            <input v-if="option.label.includes('其他') && formData['question' + q.id].includes(option.value)"
                   type="text"
                   v-model="formData['question' + q.id + '_text']"
                   class="inline-input other-input"
                   style="width: 200px; margin-left: 10px; text-align: left;"
            >
          </div>
        </div>

        <!-- 矩阵题 -->
        <div v-if="q.type === 'matrix'" class="matrix-container" style="overflow-x: auto;">
           <table style="width: 100%; border-collapse: collapse;">
             <thead>
               <tr>
                 <th style="text-align: left; padding: 8px; border-bottom: 1px solid #ddd;">教育发展规划类型</th>
                 <th v-for="(opt, idx) in q.headers" :key="idx" style="padding: 8px; border-bottom: 1px solid #ddd; font-weight: normal;">{{ opt }}</th>
               </tr>
             </thead>
             <tbody>
               <tr v-for="(rowLabel, rIdx) in q.rows" :key="rIdx" style="border-bottom: 1px solid #eee;">
                 <td style="padding: 8px;">{{ rowLabel }}</td>
                 <td v-for="(opt, cIdx) in q.headers" :key="cIdx" style="text-align: center; padding: 8px;">
                   <input type="radio" :name="'q'+q.id+'_row'+rIdx" 
                          :value="String.fromCharCode(65 + cIdx)"
                          v-model="formData['question' + q.id + '_' + (rIdx + 1)]">
                 </td>
               </tr>
             </tbody>
           </table>
        </div>

      </div>
    </div>

    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" @click="submitForm" :disabled="isSubmitting" :loading="isSubmitting">提交问卷</el-button>
    </div>

    <!-- 结束语 -->
    <div class="ending">
      <p>如若无法提交，请检查题目是否回答完整</p>
      <p>再次感谢您的宝贵时间与反馈！</p>
      <p>（问卷结束）</p>
    </div>
  </div>
</template>

<script>
import request from "@/utils/requests";

export default {
  name: "Test51",
  data() {
    return {
      username: localStorage.getItem("username") || "",
      isSubmitting: false,
      formData: this.initFormData(),
      
      // 题目定义
      part1Questions: [
        { 
          id: 1, 
          type: 'inline', 
          segments: [
            { text: '1. 您的学校是' },
            { isInput: true, key: 'question1', width: '200px' }
          ]
        },
        { id: 2, type: 'radio', label: '2. 您的身份是', options: [
          { value: 'A', label: '校长' }, { value: 'B', label: '副校长' }
        ]},
        { id: 3, type: 'radio', label: '3. 您的性别是', options: [
          { value: 'A', label: '男' }, { value: 'B', label: '女' }
        ]},
        { 
          id: 4, 
          type: 'inline', 
          segments: [
            { text: '4. 您在本校任职的时长有' },
            { isInput: true, key: 'question4', width: '50px' },
            { text: '年。' }
          ]
        },
        { id: 5, type: 'radio', label: '5. 您的最高学历是', options: [
          { value: 'A', label: '中专以下' }, { value: 'B', label: '中专' }, { value: 'C', label: '大专' }, { value: 'D', label: '本科' }, { value: 'E', label: '硕士及以上' }
        ]},
        { 
          id: 6, 
          type: 'inline', 
          segments: [
            { text: '6. 您学校这一学年在校人数有' },
            { isInput: true, key: 'question6_1', width: '80px' },
            { text: '人，其中男生' },
            { isInput: true, key: 'question6_2', width: '80px' },
            { text: '人，女生' },
            { isInput: true, key: 'question6_3', width: '80px' },
            { text: '人。' }
          ]
        },
        { id: 7, type: 'radio', label: '7. 您学校是否存在超过班级学生数（小学45人，初中50人）的班级', options: [
          { value: 'A', label: '完全没有' }, { value: 'B', label: '非常少' }, { value: 'C', label: '一小部分' }, { value: 'D', label: '很多' }
        ]}
      ],
      part2Questions: [
        { 
          id: 8, 
          type: 'inline', 
          segments: [
            { text: '8. 您学校的专任教师总数有' },
            { isInput: true, key: 'question8_1', width: '80px' },
            { text: '人，其中数学专任教师有' },
            { isInput: true, key: 'question8_2', width: '80px' },
            { text: '人，科学专任教师有' },
            { isInput: true, key: 'question8_3', width: '80px' },
            { text: '人。' }
          ]
        },
        { id: 9, type: 'radio', label: '9. 您学校的数学学科教师数量是否能够满足教学需求？', options: [
          { value: 'A', label: '严重不足' }, { value: 'B', label: '不太满足' }, { value: 'C', label: '基本满足' }, { value: 'D', label: '完全满足' }
        ]},
        { id: 10, type: 'radio', label: '10. 您学校的科学学科教师数量是否能够满足教学需求？', options: [
          { value: 'A', label: '严重不足' }, { value: 'B', label: '不太满足' }, { value: 'C', label: '基本满足' }, { value: 'D', label: '完全满足' }
        ]},
        { 
          id: 11, 
          type: 'inline', 
          segments: [
            { text: '11. 您学校的教师学历结构是：中专以下' },
            { isInput: true, key: 'question11_1', width: '60px' },
            { text: '人，中专' },
            { isInput: true, key: 'question11_2', width: '60px' },
            { text: '人，大专' },
            { isInput: true, key: 'question11_3', width: '60px' },
            { text: '人，本科' },
            { isInput: true, key: 'question11_4', width: '60px' },
            { text: '人，硕士及以上' },
            { isInput: true, key: 'question11_5', width: '60px' },
            { text: '人。' }
          ]
        },
        { 
          id: 12, 
          type: 'inline', 
          segments: [
            { text: '12. 您学校的骨干教师有' },
            { isInput: true, key: 'question12_1', width: '60px' },
            { text: '人，正高级教师有' },
            { isInput: true, key: 'question12_2', width: '60px' },
            { text: '人，高级职称教师有' },
            { isInput: true, key: 'question12_3', width: '60px' },
            { text: '人，中级职称教师有' },
            { isInput: true, key: 'question12_4', width: '60px' },
            { text: '人，初级职称教师有' },
            { isInput: true, key: 'question12_5', width: '60px' },
            { text: '人，未评定职称等级教师有' },
            { isInput: true, key: 'question12_6', width: '60px' },
            { text: '人。' }
          ]
        },
        { 
          id: 13, 
          type: 'inline', 
          segments: [
            { text: '13. 您学校教师近三年所承担的课题类型及项数' }, { newline: true },
            { text: '国家级课题' }, { isInput: true, key: 'question13_1', width: '50px' }, { text: '项' }, { newline: true },
            { text: '省级课题' }, { isInput: true, key: 'question13_2', width: '50px' }, { text: '项' }, { newline: true },
            { text: '市(州)级课题' }, { isInput: true, key: 'question13_3', width: '50px' }, { text: '项' }, { newline: true },
            { text: '区(县)级课题' }, { isInput: true, key: 'question13_4', width: '50px' }, { text: '项' }, { newline: true },
            { text: '校级课题' }, { isInput: true, key: 'question13_5', width: '50px' }, { text: '项' }
          ]
        },
        { id: 14, type: 'radio', label: '14. 您学校是否要求教师定期撰写教育教学论文或教学反思?', options: [
          { value: 'A', label: '是' }, { value: 'B', label: '否' }
        ]},
        { 
          id: 15, 
          type: 'inline', 
          segments: [
            { text: '15. 您学校教师近三年撰写的教育教学论文有' },
            { isInput: true, key: 'question15_1', width: '60px' },
            { text: '篇，其中已经在学术期刊上发表的论文有' },
            { isInput: true, key: 'question15_2', width: '60px' },
            { text: '篇。' }
          ]
        }
      ],
      part3Questions: [
        { id: 16, type: 'radio', label: '16. 您学校是否配备了科学实验室？', options: [{ value: 'A', label: '是' }, { value: 'B', label: '否' }] },
        { id: 17, type: 'radio', label: '17. 您学校是否配备了科学实验仪器设备？', options: [{ value: 'A', label: '是' }, { value: 'B', label: '否' }] },
        { id: 18, type: 'radio', label: '18. 您学校的科学实验仪器能够满足教学需求吗？', options: [
          { value: 'A', label: '严重不足' }, { value: 'B', label: '不太满足' }, { value: 'C', label: '基本满足' }, { value: 'D', label: '完全满足' }
        ]},
        { 
          id: 19, 
          type: 'inline', 
          segments: [
            { text: '19. 您学校的网络多媒体教室数量为' },
            { isInput: true, key: 'question19', width: '60px' },
            { text: '间。' }
          ]
        },
        { id: 20, type: 'radio', label: '20. 您学校的网络多媒体教室能够满足教学需求吗？', options: [
          { value: 'A', label: '严重不足' }, { value: 'B', label: '不太满足' }, { value: 'C', label: '基本满足' }, { value: 'D', label: '完全满足' }
        ]},
        { 
          id: 21, 
          type: 'inline', 
          segments: [
            { text: '21. 您学校是否有图书室或图书阅览室，藏书量册数为' },
            { isInput: true, key: 'question21', width: '80px' },
            { text: '本。（无藏书数填0）' },
            { newline: true },
            // { text: '是     否（藏书数填0）' }
          ]
        },
        { id: 22, type: 'radio', label: '22. 您学校是否购买了数字图书馆资源？', options: [
          { value: 'A', label: '没有配备' }, { value: 'B', label: '配备不能满足教学需求' }, { value: 'C', label: '配备能够满足教学需求' }
        ]},
        { id: 23, type: 'radio', label: '23. 您学校是否为教师开展教学提供了电子化教材？', options: [
          { value: 'A', label: '没有配备' }, { value: 'B', label: '配备不能满足教学需求' }, { value: 'C', label: '配备能够满足教学需求' }
        ]},
        { id: 24, type: 'radio', label: '24. 您学校是否为教师开展教学提供了教育专网的学习资源？', options: [
          { value: 'A', label: '没有配备' }, { value: 'B', label: '配备不能满足教学需求' }, { value: 'C', label: '配备能够满足教学需求' }
        ]},
        { id: 25, type: 'radio', label: '25. 您学校是否配备了智慧教室？', options: [
          { value: 'A', label: '没有配备' }, { value: 'B', label: '配备不能满足教学需求' }, { value: 'C', label: '配备能够满足教学需求' }
        ]}
      ],
      part4Questions: [
        { 
          id: 26, type: 'matrix', label: '26. 您学校制定了以下与数学学科相关的、完备的教育发展规划。',
          headers: ['完全符合', '基本符合', '不确定', '不太符合', '完全不符合'],
          rows: ['数学学习评价', '数学教学评价', '数学活动支持', '数学教师培养与发展', '数学课堂质量与提升']
        },
        { 
          id: 27, type: 'matrix', label: '27. 您学校是否制定了以下与科学学科相关的、完备的教育发展规划？',
          headers: ['完全符合', '基本符合', '不确定', '不太符合', '完全不符合'],
          rows: ['科学学习评价', '科学教学评价', '科学学科相关活动支持', '科学教师培养与发展', '科学课堂质量与提升']
        },
        {
          id: 28, type: 'checkbox', label: '28.【多选】您学校本学年是否为数学教师集体备课提供以下支持？',
          options: [
            { value: 'A', label: '邀请教研员参加集体备课' },
            { value: 'B', label: '对集体备课贡献较大的教师给予奖励' },
            { value: 'C', label: '利用集体备课成果评估教研组工作绩效' },
            { value: 'D', label: '利用网络平台建设学校优质教学资源库' },
            { value: 'E', label: '其他' }
          ]
        },
        {
          id: 29, type: 'checkbox', label: '29.【多选】您学校本学年是否为科学教师集体备课提供以下支持？',
          options: [
            { value: 'A', label: '邀请教研员参加集体备课' },
            { value: 'B', label: '对集体备课贡献较大的教师给予奖励' },
            { value: 'C', label: '利用集体备课成果评估教研组工作绩效' },
            { value: 'D', label: '利用网络平台建设学校优质教学资源库' },
            { value: 'E', label: '其他' }
          ]
        },
        {
          id: 30, type: 'checkbox', label: '30.【多选】您学校是否建立了以下数学教研制度？',
          options: [
            { value: 'A', label: '教研组和备课组工作管理制度' },
            { value: 'B', label: '教师自我评价语自我专业反思制度' },
            { value: 'C', label: '教研成果与过程交流制度' },
            { value: 'D', label: '教师间的同伴互助帮扶制度' },
            { value: 'E', label: '骨干教师和学科带头人和校外专业人员引领制度' },
            { value: 'F', label: '学校教研课题规划及管理制度' },
            { value: 'G', label: '集体备课制度' },
            { value: 'H', label: '监督反馈制度' },
            { value: 'I', label: '其他' }
          ]
        },
        {
          id: 31, type: 'checkbox', label: '31.【多选】您学校是否建立了以下科学教研制度？',
          options: [
            { value: 'A', label: '教研组和备课组工作管理制度' },
            { value: 'B', label: '教师自我评价语自我专业反思制度' },
            { value: 'C', label: '教研成果与过程交流制度' },
            { value: 'D', label: '教师间的同伴互助帮扶制度' },
            { value: 'E', label: '骨干教师和学科带头人和校外专业人员引领制度' },
            { value: 'F', label: '学校教研课题规划及管理制度' },
            { value: 'G', label: '集体备课制度' },
            { value: 'H', label: '监督反馈制度' },
            { value: 'I', label: '其他' }
          ]
        },
        {
          id: 32, type: 'checkbox', label: '32.【多选】您学校是否为数学教师开展教研活动提供了以下支持？',
          options: [
            { value: 'A', label: '拨付教研专用经费' },
            { value: 'B', label: '提供教研有关的专业培训' },
            { value: 'C', label: '利用教研成果评估教研组工作绩效' },
            { value: 'D', label: '学校层面组织大型的教研汇报活动' },
            { value: 'E', label: '其他' }
          ]
        },
        {
          id: 33, type: 'checkbox', label: '33.【多选】您学校是否为科学教师开展教研活动提供了以下支持？',
          options: [
            { value: 'A', label: '拨付教研专用经费' },
            { value: 'B', label: '提供教研有关的专业培训' },
            { value: 'C', label: '利用教研成果评估教研组工作绩效' },
            { value: 'D', label: '学校层面组织大型的教研汇报活动' },
            { value: 'E', label: '其他' }
          ]
        },
        {
          id: 34, type: 'radio', label: '34. 您学校在统筹校内外科学教育资源，与高校、科研院所、科技场馆或企业建立常态联动机制方面，目前的状况更接近于以下哪一种？',
          options: [
            { value: 'A', label: '尚未建立常态化机制，仅有零散、临时的合作项目。' },
            { value: 'B', label: '已与1-2家机构建立稳定合作关系，有初步的合作框架或协议。' },
            { value: 'C', label: '已与多家机构形成深度合作关系，形成了系统化的联动机制（如定期活动、课程共建、师资共享等）。' },
            { value: 'D', label: '已构建了区域性的“科学教育共同体”或联盟，实现了资源的常态化、课程化流通与共享。' }
          ]
        },
        {
          id: 35, type: 'checkbox', label: '35.【多选】在过去一学年中，您学校利用校外资源开展科学教育活动的主要形式有哪些？',
          options: [
            { value: 'A', label: '组织学生到科技场馆、企业等进行观摩体验。' },
            { value: 'B', label: '邀请校外专家（科学家、工程师等）进校园开展讲座或工作坊。' },
            { value: 'C', label: '合作开展长周期的科学探究、专题研究或工程实践项目。' },
            { value: 'D', label: '利用校外资源进行教师培训或教研活动。' },
            { value: 'E', label: '其他' }
          ]
        },
        {
          id: 36, type: 'radio', label: '36. 您学校通过物理环境（如标牌、标本、科普宣传栏等）营造校园科学文化氛围的现状是？',
          options: [
            { value: 'A', label: '相关设施较少，科学文化元素在校园环境中不突出。' },
            { value: 'B', label: '设有固定的科普宣传栏、标本展示角等，但内容更新不及时，互动性不强。' },
            { value: 'C', label: '校园科学环境经过精心设计，标牌、标本、海报等元素丰富，并能定期更新，形成了一定的科学教育场域。' },
            { value: 'D', label: '科学环境建设已成为学校文化特色，设有主题科学长廊、互动体验区等，并能鼓励学生参与内容创作与维护。' }
          ]
        },
        {
          id: 37, type: 'radio', label: '37. 我校为学生提供“谈科学”（如演讲、辩论、小老师等）的平台和机会情况如何？',
          options: [
            { value: 'A', label: '机会较少，仅限于少数优秀学生在特定场合展示。' },
            { value: 'B', label: '每年举办校级科学演讲或答辩活动。' },
            { value: 'C', label: '在班级、年级和学校层面均设有常态化的科学交流平台（如班级科学播报、年级科学讲坛等），鼓励多数学生参与。' },
            { value: 'D', label: '科学表达与交流已渗透到科学课堂与社团活动中，成为学生科学学习过程的常规组成部分。' }
          ]
        },
        {
          id: 38, type: 'checkbox', label: '38.【多选】您认为当前制约学校数学教育教学质量提升的因素有哪些？',
          options: [
            { value: 'A', label: '数学教师数量不足' },
            { value: 'B', label: '数学教师队伍结构不合理' },
            { value: 'C', label: '数学教师自身学科专业素养有待提升' },
            { value: 'D', label: '数学教师教学方法有待提升' },
            { value: 'E', label: '学校数学中层管理者缺乏有效管理方法' },
            { value: 'F', label: '学校数学教研机制不够完善' },
            { value: 'G', label: '学生家长对数学学习的重视程度不足' },
            { value: 'H', label: '数学学科建设经费紧张' },
            { value: 'I', label: '其他' }
          ]
        },
        {
          id: 39, type: 'checkbox', label: '39.【多选】您认为当前制约学校科学教育教学质量提升的因素有哪些？',
          options: [
            { value: 'A', label: '科学教师数量不足' },
            { value: 'B', label: '科学教师队伍结构不合理' },
            { value: 'C', label: '科学教师自身学科专业素养有待提升' },
            { value: 'D', label: '科学教师教学方法有待提升' },
            { value: 'E', label: '学校科学中层管理者缺乏有效管理方法' },
            { value: 'F', label: '学校科学教研机制不够完善' },
            { value: 'G', label: '学生家长对科学学习的重视程度不足' },
            { value: 'H', label: '科学学科建设经费紧张' },
            { value: 'I', label: '其他' }
          ]
        },
        { id: 40, type: 'radio', label: '40. 您学校是否会每月抽查数学教师教案或作业批改情况？', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 41, type: 'radio', label: '41. 您学校是否会每月抽查科学教师教案或作业批改情况？', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 42, type: 'radio', label: '42. 您学校是否每学期开展学生数学能力测试并分析数据？', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 43, type: 'radio', label: '43. 您学校是否每学期开展学生科学能力测试并分析数据？', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 44, type: 'radio', label: '44. 您学校是否推动跨学科融合？', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 45, type: 'radio', label: '45. 您学校存在学生逃课的现象。', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 46, type: 'radio', label: '46. 您学校存在学生酗酒的现象。', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 47, type: 'radio', label: '47. 您学校存在校园霸凌的现象。', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 48, type: 'radio', label: '48. 您学校存在学生上课不专心的现象。', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { id: 49, type: 'radio', label: '49. 您学校存在教师无故缺勤的现象。', options: [
          { value: 'A', label: '很多' }, { value: 'B', label: '一小部分' }, { value: 'C', label: '非常少' }, { value: 'D', label: '完全没有' }
        ]},
        { 
          id: 50, 
          type: 'inline', 
          segments: [
            { text: '50. 您学校召开家长会的次数是' },
            { isInput: true, key: 'question50', width: '60px' },
            { text: '次/学年。' }
          ]
        }
      ]
    };
  },
  computed: {
    isFormValid() {
      const splitConfig = {
        6: 3, 8: 3, 11: 5, 12: 6, 13: 5, 15: 2,
        26: 5, 27: 5
      };
      for (let i = 1; i <= 50; i++) {
        if (splitConfig[i]) {
          for (let j = 1; j <= splitConfig[i]; j++) {
             const val = this.formData['question' + i + '_' + j];
             if (!val || (typeof val === 'string' && val.trim() === '')) return false;
          }
        } else {
          const val = this.formData['question' + i];
          if (Array.isArray(val)) {
            if (val.length === 0) return false;
          } else {
            if (!val || (typeof val === 'string' && val.trim() === '')) return false;
          }
        }
      }
      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test51_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  created() {
    const saved = localStorage.getItem('test51_data');
    if (saved) {
      try {
        const parsed = JSON.parse(saved);
        // Merge saved data with initial structure to ensure all keys exist
        this.formData = { ...this.initFormData(), ...parsed };
      } catch (e) {
        console.error('Failed to load cached data', e);
      }
    }
  },
  mounted() {
    this.checkAuth();
  },
  methods: {
    initFormData() {
      const data = {};
      const splitConfig = {
        6: 3, 8: 3, 11: 5, 12: 6, 13: 5, 15: 2,
        26: 5, 27: 5
      };
      for (let i = 1; i <= 50; i++) {
        if (splitConfig[i]) {
          for (let j = 1; j <= splitConfig[i]; j++) {
             data['question' + i + '_' + j] = '';
          }
        } else if ([28, 29, 30, 31, 32, 33, 35, 38, 39].includes(i)) {
          data['question' + i] = [];
          data['question' + i + '_text'] = '';
        } else {
          data['question' + i] = '';
        }
      }
      return data;
    },
    checkAuth() {
      const username = localStorage.getItem('username')
      if (!username) {
        this.$router.push('/')
        return
      }
      
      this.username = username
    },
    
    handleLogout() {
      localStorage.clear()
      this.$router.push('/')
    },
    handleCheckboxChange(qId, option, event) {
      if (!event.target.checked && option.label.includes('其他')) {
        this.formData['question' + qId + '_text'] = '';
      }
    },
    
    // 查找第一个未填写的题目ID
    findFirstErrorField() {
      const isEmpty = (val) => {
        if (Array.isArray(val)) return val.length === 0;
        return !val || String(val).trim() === '';
      };
      
      for (let i = 1; i <= 50; i++) {
        const key = `question${i}`;
        
        // 1. Direct key exists
        if (Object.prototype.hasOwnProperty.call(this.formData, key)) {
          if (isEmpty(this.formData[key])) return key;
        }
        
        // 2. Check for composite keys (questionX_Y)
        const subKeys = Object.keys(this.formData).filter(k => k.startsWith(`${key}_`) && !k.endsWith('_text'));
        if (subKeys.length > 0) {
          for (const subKey of subKeys) {
            if (isEmpty(this.formData[subKey])) {
              return key; 
            }
          }
        }
      }
      return null;
    },

    submitForm() {
      if (!this.isFormValid) {
        this.$message.error("请完成所有必填项");
        
        // 自动跳转到第一个未答题目
        this.$nextTick(() => {
          const errorField = this.findFirstErrorField();
          if (errorField) {
            const element = document.getElementById(errorField);
            if (element) {
              element.scrollIntoView({ behavior: 'smooth', block: 'center' });
            }
          }
        });
        
        return;
      }
      
      const submitData = {
        username: this.username,
        ...this.formData
      };

      // Convert arrays to strings for checkboxes
      const arrayFields = [28, 29, 30, 31, 32, 33, 35, 38, 39];
      arrayFields.forEach(id => {
        const key = 'question' + id;
        if (Array.isArray(submitData[key])) {
          submitData[key] = submitData[key].join(',');
        }
      });
      
      this.isSubmitting = true
      request.post("/test51/submit", submitData)
      .then(data => {
        const msg = (data && data.message) || "";
        if (data.code === 200 || msg.includes("已提交过问卷")) {
          this.$message.success("提交成功");
          localStorage.clear();
          this.$router.push("/");
        } else {
          this.$message.error("提交失败: " + msg + "，请再次尝试");
        }
      })
      .catch(error => {
        console.error("Error:", error);
        this.$message.error("提交失败，请稍后再试或再次尝试");
      })
      .finally(() => {
        this.isSubmitting = false
      })
    }
  }
};
</script>

<style scoped>
.questionnaire-container {
  max-width: 800px;
  margin: 0 auto;
  padding: 20px;
  font-family: 'Microsoft YaHei', Arial, sans-serif;
  line-height: 1.6;
  color: #333;
  background-color: #ffffff;
  box-shadow: 0 0 10px rgba(0, 0, 0, 0.1);
  border-radius: 8px;
}

.user-info-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  padding: 15px 20px;
  border-radius: 8px;
  margin-bottom: 20px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.username {
  font-weight: 600;
  font-size: 16px;
}

.user-type {
  font-size: 14px;
  opacity: 0.9;
}

.logout-btn {
  background: rgba(255, 255, 255, 0.2);
  color: white;
  border: 1px solid rgba(255, 255, 255, 0.3);
  padding: 8px 16px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
  transition: all 0.3s ease;
}

.logout-btn:hover {
  background: rgba(255, 255, 255, 0.3);
  transform: translateY(-1px);
}



.questionnaire-header {
  text-align: center;
  margin-bottom: 30px;
  padding-bottom: 20px;
  border-bottom: 2px solid #009FCC;
}

.title {
  font-size: 24px;
  color: #009FCC;
  margin-bottom: 10px;
  font-weight: bold;
}

.subtitle {
  font-size: 40px;
  color: #FF4D4D;
  margin: 0;
}

.introduction {
  background-color: #f8f9fa;
  padding: 20px;
  border-radius: 8px;
  margin-bottom: 30px;
  border-left: 4px solid #009FCC;
}

.introduction p {
  margin: 0;
  font-size: 14px;
  line-height: 1.8;
}

.section {
  margin-bottom: 40px;
  padding: 20px;
  border: 1px solid #e0e0e0;
  border-radius: 8px;
  background-color: #fff;
}

.section-title {
  font-size: 18px;
  color: #009FCC;
  margin-bottom: 20px;
  padding-bottom: 10px;
  border-bottom: 1px solid #e0e0e0;
  font-weight: bold;
}

.question {
  margin-bottom: 25px;
  padding: 15px;
  background-color: #fafafa;
  border-radius: 6px;
}

.question-text {
  font-weight: bold;
  margin-bottom: 15px;
  color: #333;
  font-size: 15px;
}

.options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.checkbox-option-wrapper {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.options label {
  display: flex;
  align-items: center;
  cursor: pointer;
  padding: 8px 12px;
  border-radius: 4px;
  transition: background-color 0.2s;
}

.options label:hover {
  background-color: #e3f2fd;
}

.options input[type="radio"],
.options input[type="checkbox"] {
  margin-right: 10px;
  transform: scale(1.2);
}

.option-label {
  font-size: 14px;
  font-weight: 500;
}

.text-input {
  width: 200px;
  padding: 8px 12px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
}

.text-input:focus {
  outline: none;
  border-color: #009FCC;
  box-shadow: 0 0 5px rgba(0, 159, 204, 0.3);
}

.submit-section {
  text-align: center;
  margin: 40px 0;
}

.submit-btn {
  background-color: #009FCC;
  color: white;
  border: none;
  padding: 15px 40px;
  font-size: 18px;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.3s;
  font-weight: bold;
}

.submit-btn:hover:not(:disabled) {
  background-color: #007ea7;
}

.submit-btn:disabled {
  background: linear-gradient(135deg, #bdc3c7 0%, #95a5a6 100%);
  cursor: not-allowed;
  transform: none;
  box-shadow: none;
}
.ending {
  text-align: center;
  margin-top: 30px;
  padding: 20px;
  background-color: #f8f9fa;
  border-radius: 8px;
  border-left: 4px solid #009FCC;
}

.ending p {
  margin: 0;
  font-size: 14px;
  color: #666;
}
.textarea-input {
  width: 100%;
  padding: 12px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  font-family: inherit;
  resize: vertical;
}

/* New styles for inline inputs */
.inline-question-container {
  width: 100%;
}

.inline-content {
  font-size: 15px;
  line-height: 2.2;
  color: #333;
  font-weight: bold;
}

.inline-input {
  border: none;
  border-bottom: 1px solid #333;
  text-align: center;
  outline: none;
  background: transparent;
  padding: 0 5px;
  font-size: 15px;
  color: #009FCC;
  margin: 0 5px;
  border-radius: 0;
}

.inline-input:focus {
  border-bottom: 2px solid #009FCC;
}

.text-segment {
  white-space: pre-wrap;
}
</style>