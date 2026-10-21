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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-科学教师</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！感谢您能抽出时间对我们的问卷进行作答。本问卷旨在了解我省科学教师教育教学状况及其专业发展情况。您的回答没有对错之分，不会对您产生任何不良影响，请按照您的真实想法和实际情况作答。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;真诚地感谢您的合作！</p>
      </div>
    </div>

    <!-- 第一部分 基本信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 基本信息</h2>
      

      <div class="question" id="question1">
        <div class="input-group-inline">
          1. 姓名：<input type="text" class="underline-input" v-model="formData.question1_1">
          学校：<input type="text" class="underline-input" v-model="formData.question1_2">
          任教年级：<input type="text" class="underline-input" v-model="formData.question1_3">
          班级：<input type="text" class="underline-input" v-model="formData.question1_4">
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 性别：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question2" value="A"> 男</label>
          <label><input type="radio" v-model="formData.question2" value="B"> 女</label>
        </div>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 教龄：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question3" value="A"> 5年以下</label>
          <label><input type="radio" v-model="formData.question3" value="B"> 6-10年</label>
          <label><input type="radio" v-model="formData.question3" value="C"> 11-15年</label>
          <label><input type="radio" v-model="formData.question3" value="D"> 16-20年</label>
          <label><input type="radio" v-model="formData.question3" value="E"> 20年以上</label>
        </div>
      </div>

      <div class="question" id="question4">
        <p class="question-text">4. 职称：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question4" value="A"> 无</label>
          <label><input type="radio" v-model="formData.question4" value="B"> 初级职称</label>
          <label><input type="radio" v-model="formData.question4" value="C"> 中级职称</label>
          <label><input type="radio" v-model="formData.question4" value="D"> 高级职称</label>
          <label><input type="radio" v-model="formData.question4" value="E"> 正高级职称</label>
        </div>
      </div>

      <div class="question" id="question5">
        <p class="question-text">5. 在学校的身份：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question5" value="A"> 在编教师</label>
          <label><input type="radio" v-model="formData.question5" value="B"> 临聘教师</label>
        </div>
      </div>

      <div class="question" id="question6">
        <div class="input-group-inline">
          6. 所学专业：<input type="text" class="underline-input" v-model="formData.question6_1">
          目前任教学科：<input type="text" class="underline-input" v-model="formData.question6_2">
        </div>
      </div>
    </div>

    <!-- 第二部分 教育教学状况 -->
    <div class="section">
      <h2 class="section-title">第二部分 科学教育教学的基本情况</h2>
      <p class="section-desc">以下是关于科学教育教学的基本情况调查，请根据您的实际情况做出选择。</p>

      <div class="question" id="question7">
        <p class="question-text">7. 您所在班级的六年级科学周课时数属于以下哪个范围？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 0-3节</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 4-5节</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 6-9节</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 10节及以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 您在日常教学中经常使用科学实验仪器设备吗?</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 您在日常教学中经常使用科学实验室吗?</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question9" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question9" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question9" value="D"> 经常使用</label>
        </div>
      </div>

      <!-- 循环生成 Q10-Q23 (Text Part 2 Q4-Q17) -->
      <div v-for="(q, index) in likertQuestions" :key="'likert-' + index" class="question">
        <p class="question-text">{{ index + 10 }}. {{ q }}</p>
        <div class="options">
          <label v-for="opt in likertOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 10)]" :value="opt.value"> {{ opt.label }}
          </label>
        </div>
      </div>

      <div class="question" id="question24">
        <p class="question-text">24. 您在科学课堂上使用信息技术的频率是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question24" value="A"> 从不使用</label>
          <label><input type="radio" v-model="formData.question24" value="B"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question24" value="C"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 您目前可获取的科学教学信息资源的满意度如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question25" value="A"> 非常满意</label>
          <label><input type="radio" v-model="formData.question25" value="B"> 比较满意</label>
          <label><input type="radio" v-model="formData.question25" value="C"> 不太满意</label>
          <label><input type="radio" v-model="formData.question25" value="D"> 很不满意</label>
        </div>
      </div>
    </div>

    <!-- 第三部分 教师培训 -->
    <div class="section">
      <h2 class="section-title">第三部分 科学教师培训情况</h2>
      <p class="section-desc">以下是关于科学教师培训的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question26">
        <p class="question-text">26. 您初次承担科学学科教学工作时是否接受过科学教育教学相关培训？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question26" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question26" value="B"> 否</label>
        </div>
      </div>

      <div class="question" id="question27">
        <p class="question-text">27. 您认为入职培训对之后的教育教学工作帮助程度如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question27" value="A"> 没有帮助</label>
          <label><input type="radio" v-model="formData.question27" value="B"> 帮助很小</label>
          <label><input type="radio" v-model="formData.question27" value="C"> 帮助较大</label>
          <label><input type="radio" v-model="formData.question27" value="D"> 帮助很大</label>
        </div>
      </div>

      <div class="question">
        <div class="input-group-inline">
          28. 您本学年参加各级各类培训的总学时为：<input type="text" class="underline-input" v-model="formData.question28">
        </div>
      </div>

      <div class="question">
        <div class="input-group-inline">
          29. 您本学年参加的科学教育教学方面培训的总学时为：<input type="text" class="underline-input" v-model="formData.question29">
        </div>
      </div>

      <div class="question" id="question30">
        <p class="question-text">30. 【多选】您近两年是否参加过以下级别的培训？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>培训级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in trainingLevels" :key="'q30-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question30_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question30_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question31">
        <p class="question-text">31. 【多选】您最希望得到的培训内容是什么？</p>
        <div class="options">
          <label v-for="(item, index) in trainingContents" :key="'q31-' + index">
            <input type="checkbox" v-model="formData.question31" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question31', String.fromCharCode(65 + index), 'question31_text')">
            {{ item }}
            <input v-if="index === trainingContents.length - 1 && formData.question31.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question31_text">
          </label>
        </div>
      </div>

      <div class="question" id="question32">
        <p class="question-text">32. 【多选】您认为对教育教学最有帮助的培训形式是什么？</p>
        <div class="options">
          <label v-for="(item, index) in trainingForms" :key="'q32-' + index">
            <input type="checkbox" v-model="formData.question32" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question32', String.fromCharCode(65 + index), 'question32_text')">
            {{ item }}
            <input v-if="index === trainingForms.length - 1 && formData.question32.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question32_text">
          </label>
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33. 【多选】您认为当前您参加过的培训存在什么问题？</p>
        <div class="options">
          <label v-for="(item, index) in trainingProblems" :key="'q33-' + index">
            <input type="checkbox" v-model="formData.question33" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question33', String.fromCharCode(65 + index), 'question33_text')">
            {{ item }}
            <input v-if="index === trainingProblems.length - 1 && formData.question33.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question33_text">
          </label>
        </div>
      </div>
    </div>

    <!-- 第四部分 教研情况 -->
    <div class="section">
      <h2 class="section-title">第四部分 科学教师教研情况</h2>
      <p class="section-desc">以下是关于科学教师教研的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question34">
        <p class="question-text">34. 【多选】您本学期是否参加过以下级别的教研活动？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>教研活动级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in researchLevels" :key="'q34-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question34_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question34_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question35">
        <p class="question-text">35. 您本学期参加的校级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question35" value="A"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question35" value="B"> 效果一般</label>
          <label><input type="radio" v-model="formData.question35" value="C"> 效果较好</label>
          <label><input type="radio" v-model="formData.question35" value="D"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 【多选】您近两年是否参加过以下教研活动形式？</p>
        <div class="options">
          <label v-for="(item, index) in researchForms" :key="'q36-' + index">
            <input type="checkbox" v-model="formData.question36" :value="String.fromCharCode(65 + index)"> {{ item }}
          </label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 【多选】您认为实际效果较好的教研活动形式是什么？</p>
        <div class="options">
          <label v-for="(item, index) in researchForms" :key="'q37-' + index">
            <input type="checkbox" v-model="formData.question37" :value="String.fromCharCode(65 + index)"> {{ item }}
          </label>
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">38. 【多选】您本学期是否参加以下教研活动内容？</p>
        <div class="options">
          <label v-for="(item, index) in researchContents" :key="'q38-' + index">
            <input type="checkbox" v-model="formData.question38" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question38', String.fromCharCode(65 + index), 'question38_text')">
            {{ item }}
            <input v-if="index === researchContents.length - 1 && formData.question38.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question38_text">
          </label>
        </div>
      </div>

      <div class="question" id="question39">
        <p class="question-text">39. 【多选】您认为对科学教育教学最有帮助的教研活动内容是什么？</p>
        <div class="options">
          <label v-for="(item, index) in researchContents" :key="'q39-' + index">
            <input type="checkbox" v-model="formData.question39" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question39', String.fromCharCode(65 + index), 'question39_text')">
            {{ item }}
            <input v-if="index === researchContents.length - 1 && formData.question39.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question39_text">
          </label>
        </div>
      </div>

      <div class="question" id="question40">
        <p class="question-text">40. 【多选】您认为当前开展的科学教研活动存在什么问题？</p>
        <div class="options">
          <label v-for="(item, index) in researchProblems" :key="'q40-' + index">
            <input type="checkbox" v-model="formData.question40" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question40', String.fromCharCode(65 + index), 'question40_text')">
            {{ item }}
            <input v-if="index === researchProblems.length - 1 && formData.question40.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question40_text">
          </label>
        </div>
      </div>

      <div class="question" id="question41">
        <p class="question-text">41. 您学校所在区县是否配备了科学教研员？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question41" value="A"> 未配备</label>
          <label><input type="radio" v-model="formData.question41" value="B"> 配备，是兼职科学教研员</label>
          <label><input type="radio" v-model="formData.question41" value="C"> 配备，是专职科学教研员</label>
          <label><input type="radio" v-model="formData.question41" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question42">
        <p class="question-text">42. 您学校所在区县的科学教研员（含专职与兼职）是否曾到校指导过科学教学工作？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question42" value="A"> 没有指导过</label>
          <label><input type="radio" v-model="formData.question42" value="B"> 指导过</label>
          <label><input type="radio" v-model="formData.question42" value="C"> 不清楚</label>
        </div>
      </div>
    </div>

    <!-- 第五部分 队伍建设 -->
    <div class="section">
      <h2 class="section-title">第五部分 科学教师队伍建设的基本情况</h2>
      <p class="section-desc">以下是关于科学教师队伍建设的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question43">
        <p class="question-text">43. 您的最高学历是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question43" value="A"> 中专以下</label>
          <label><input type="radio" v-model="formData.question43" value="B"> 中专</label>
          <label><input type="radio" v-model="formData.question43" value="C"> 大专</label>
          <label><input type="radio" v-model="formData.question43" value="D"> 本科</label>
          <label><input type="radio" v-model="formData.question43" value="E"> 硕士</label>
          <label><input type="radio" v-model="formData.question43" value="F"> 硕士以上</label>
        </div>
      </div>

      <div class="question" id="question44">
        <p class="question-text">44. 您所学的专业是否与科学学科教学对口？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question44" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question44" value="B"> 否</label>
        </div>
      </div>

      <div class="question" id="question45">
        <p class="question-text">45. 您的教师资格证的任教学科是科学吗？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question45" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question45" value="B"> 否</label>
        </div>
      </div>
    </div>

    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" @click="submitForm" :disabled="isSubmitting" :loading="isSubmitting">提交问卷</el-button>
    </div>

    <!-- 结束语 -->
    <div class="ending">
      <p>感谢您的参与！您的回答将有助于我们更好地了解和改进教育教学工作。</p>
    </div>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Test32',
  data() {
    return {
      username: '',
      isSubmitting: false,
      formData: {
        question1_1: '', question1_2: '', question1_3: '', question1_4: '',
        question2: '', question3: '', question4: '', question5: '',
        question6_1: '', question6_2: '',
        question7: '', question8: '', question9: '',
        // Q10-Q23 will be initialized dynamically
        question24: '', question25: '',
        question26: '', question27: '', question28: '', question29: '',
        // Matrix Q30 (6 levels)
        question30_1: '', question30_2: '', question30_3: '', question30_4: '', question30_5: '', question30_6: '',
        question31: [], question31_text: '',
        question32: [], question32_text: '',
        question33: [], question33_text: '',
        // Matrix Q34 (5 levels)
        question34_1: '', question34_2: '', question34_3: '', question34_4: '', question34_5: '',
        question35: '',
        question36: [],
        question37: [],
        question38: [], question38_text: '',
        question39: [], question39_text: '',
        question40: [], question40_text: '',
        question41: '',
        question42: '',
        question43: '',
        question44: '',
        question45: ''
      },
      likertQuestions: [
        "您认为科学是一个不断发展、可被修正的知识体系。",
        "在科学教学中，您能够引导学生通过探究实验自主构建科学概念。",
        "您认为学习科学的关键是培养学生的科学思维和探究能力，而非单纯记忆知识。",
        "您的科学课堂上学生能快速进入学习状态，纪律良好。",
        "当课堂出现小混乱时，您能迅速且有效地将学生引导回学习任务中。",
        "您经常将学习内容与日常生活中的现象联系起来。",
        "您会设计没有固定答案、需要学生动手动脑探索的学习任务。",
        "您认为课堂导入应包含激发学生兴趣、新旧知识联系以及提高课堂效率等多方面。",
        "您会安排专门时间让学生针对某个科学问题自由地发表看法和进行讨论。",
        "您会准备或指导学生查找多种学习资料（如图书、视频、模型、网络资源等）。",
        "您会引导学生思考并尝试自己设计实验步骤，而不是直接告诉该怎么做。",
        "您会针对学生的体验和独特感受开展探究性学习，由课内向课外拓展。",
        "您经常设计具有开放性、生活性及趣味性的问题鼓励学生积极参与课堂上的小组讨论。",
        "在学生讨论的过程中，您会观察每个小组的讨论进展，且有时也会参与讨论。"
      ],
      likertOptions: [
        { value: 'A', label: '完全符合' },
        { value: 'B', label: '基本符合' },
        { value: 'C', label: '不确定' },
        { value: 'D', label: '不太符合' },
        { value: 'E', label: '完全不符合' }
      ],
      trainingLevels: ["国家级", "省级", "地市级", "区县级", "学区/学片区", "校级"],
      trainingContents: [
        "课程标准", "教材使用", "科学（或自然）相关专业知识与技能", "教学方法",
        "教育教学评价", "校本资源的开发与利用", "教育信息技术运用", "探究教学",
        "实验室活动教学", "其他"
      ],
      trainingForms: [
        "专题式讲座", "参与式研讨", "教学观摩", "实践培训", "课例研究", "网络培训", "校际交流学习", "参观考察", "其他"
      ],
      trainingProblems: [
        "培训次数太少", "培训次数太多", "每次培训的时间太短", "每次培训的时间太长", "培训形式单一",
        "培训偏理论，对实践的指导性较差", "培训实效性较差", "培训时间与工作安排冲突", "培训占用假期时间",
        "培训内容陈旧，缺乏前沿知识与信息", "培训内容过于广泛和综合，针对性不强", "培训内容与地方教学实际不相符",
        "有培训机会，领导不批准", "学校怕影响教育教学工作，派无关人员参加培训", "培训者专业能力有限", "其他问题"
      ],
      researchLevels: ["省级", "地市级", "区县级", "学区/学片区", "校级"],
      researchForms: [
        "集体备课", "观看名师教学录像", "优秀教师观摩课", "说课，评课", "上公开课，示范课", "主题研讨",
        "报告，讲座", "校级交流", "网络远程研修", "同课异构", "名师工作室", "赛课"
      ],
      researchContents: [
        "学生学习研究", "教学内容分析", "课标和教科书解读分析", "教学方法改进", "教学活动设计和组织",
        "教学问题解决", "教学进度分析", "作业设计优化", "课堂评价", "考试命题", "考试分析",
        "研讨课打磨", "教学资源的拓展与应用", "家庭教育指导", "其他"
      ],
      researchProblems: [
        "教研时间太短", "教研次数太少", "教研时间不固定", "缺乏整体教学规划",
        "教研深度不足", "对教学的指导性差", "缺乏专业指导和优秀课例", "流于形式",
        "教师人数太少，难以开展教研活动", "不同级别教研活动内容重复", "参与校级以上教研机会少", "其他问题"
      ]
    };
  },
  computed: {
    isFormValid() {
      // Define mapping for 'Other' option value that triggers text input requirement
      const otherMappings = {
        question31: 'J', // 10th item (A..J) -> 'J'
        question32: 'I', // 9th item -> 'I'
        question33: 'P', // 16th item -> 'P'
        question38: 'O', // 15th item -> 'O'
        question39: 'O', // 15th item -> 'O'
        question40: 'L'  // 12th item -> 'L'
      };

      for (const key in this.formData) {
        // Skip check for text fields (handled via parent key)
        if (key.endsWith('_text')) {
          const parentKey = key.replace('_text', '');
          const otherVal = otherMappings[parentKey];
          if (otherVal) {
            const parentVal = this.formData[parentKey];
            if (Array.isArray(parentVal) && parentVal.includes(otherVal)) {
              if (!this.formData[key] || String(this.formData[key]).trim() === '') return false;
            }
          }
          continue;
        }

        const value = this.formData[key];
        if (Array.isArray(value)) {
          if (value.length === 0) return false;
        } else {
          // Check for empty string
          if (value === null || value === undefined || String(value).trim() === '') return false;
        }
      }
      return true;
    }
  },
  created() {
    // Initialize dynamic Likert fields
    for(let i = 10; i <= 23; i++) {
      this.$set(this.formData, 'question' + i, '');
    }
  },
  mounted() {
    this.checkAuth();
    this.loadFromCache();
  },
  watch: {
    formData: {
      handler(newVal) {
        if (this.username) {
          localStorage.setItem('test32_cache_' + this.username, JSON.stringify(newVal));
        }
      },
      deep: true
    }
  },
  methods: {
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
    loadFromCache() {
      const cached = localStorage.getItem('test32_cache_' + this.username);
      if (cached) {
        try {
          const parsed = JSON.parse(cached);
          this.formData = { ...this.formData, ...parsed };
        } catch (e) {
          console.error("Failed to load cache", e);
        }
      }
    },
    handleCheckboxChange(questionKey, optionValue, textKey) {
      // If the option (Other) is unchecked, clear the text
      if (!this.formData[questionKey].includes(optionValue)) {
        this.formData[textKey] = '';
      }
    },
    findFirstErrorField() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      for (let i = 1; i <= 45; i++) {
        const key = `question${i}`;
        
        // Handle matrix questions or questions with sub-fields if any (Test32 seems flat or array based, except matrix)
        // Matrix Q30 (6 levels)
        if (i === 30) {
          for (let j = 1; j <= 6; j++) {
            if (isEmpty(fd[`question30_${j}`])) return `question30`; // Return the question ID, assuming the table has id="question30"
          }
          continue;
        }
        // Matrix Q34 (5 levels)
        if (i === 34) {
          for (let j = 1; j <= 5; j++) {
            if (isEmpty(fd[`question34_${j}`])) return `question34`;
          }
          continue;
        }

        // Standard fields
        if (fd[key] !== undefined) {
           if (Array.isArray(fd[key])) {
             if (isArrEmpty(fd[key])) return key;
             // Check "Other" text fields
             const otherMappings = {
                question31: 'J', question32: 'I', question33: 'P', 
                question38: 'O', question39: 'O', question40: 'L'
             };
             if (otherMappings[key] && fd[key].includes(otherMappings[key]) && isEmpty(fd[`${key}_text`])) {
               return key;
             }
           } else {
             if (isEmpty(fd[key])) return key;
           }
        }
        
        // Check sub-fields like question1_1 etc.
        if (i === 1) {
           if (isEmpty(fd.question1_1) || isEmpty(fd.question1_2) || isEmpty(fd.question1_3) || isEmpty(fd.question1_4)) return 'question1'; // Assuming container id is question1 or similar
        }
        if (i === 6) {
           if (isEmpty(fd.question6_1) || isEmpty(fd.question6_2)) return 'question6'; // Assuming container id is question6
        }
      }
      return null;
    },
    submitForm() {
      if (!this.isFormValid) {
        this.$message.error("请完成所有必填项");
        this.$nextTick(() => {
          const errorField = this.findFirstErrorField();
          if (errorField) {
            // Special handling for question1 and question6 if they don't have id on the div
            let element = document.getElementById(errorField);
            // If the element is not found, it might be because the ID is on a parent div not exactly matching 'questionX'
            // In Test32.vue template:
            // Q1 is <div class="question"> (no ID) -> Need to fix template or use other selector
            // Q2 is <div class="question" id="question2">
            // Let's check template content for IDs.
            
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

      // Convert arrays to strings
      const arrayFields = ['question31', 'question32', 'question33', 'question36', 'question37', 'question38', 'question39', 'question40'];
      arrayFields.forEach(key => {
        if (Array.isArray(submitData[key])) {
          submitData[key] = submitData[key].join(',');
        }
      });
      
      this.isSubmitting = true
      request.post("/test32/submit", submitData)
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
  margin-bottom: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid #e0e0e0;
  font-weight: bold;
}

.section-desc {
  font-size: 14px;
  color: #666;
  margin-bottom: 20px;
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

.underline-input {
  border: none;
  border-bottom: 1px solid #333;
  outline: none;
  background: transparent;
  width: 120px;
  padding: 0 5px;
  margin: 0 5px;
  text-align: center;
}

.underline-input:focus {
  border-bottom-color: #009FCC;
}

.input-group-inline {
  display: flex;
  flex-wrap: wrap;
  gap: 15px;
}

.input-group-inline label {
  font-size: 14px;
  display: flex;
  align-items: center;
}

.matrix-table {
  width: 100%;
  border-collapse: collapse;
  margin-top: 10px;
  font-size: 14px;
}

.matrix-table th,
.matrix-table td {
  border: 1px solid #e0e0e0;
  padding: 10px;
  text-align: center;
}

.matrix-table th {
  background-color: #f0f7ff;
  color: #009FCC;
  font-weight: bold;
}

.matrix-table td:first-child {
  text-align: left;
  width: 50%;
}
</style>