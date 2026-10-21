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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-六年级数学</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！感谢您能抽出时间对我们的问卷进行作答。本问卷旨在全面了解我省六年级数学教师的教育教学实践状况与专业发展需求。您的回答没有对错之分，不会对您产生任何不良影响，请按照您的真实想法和实际情况作答。</p>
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
      <h2 class="section-title">第二部分 六年级数学教育教学状况</h2>
      <p class="section-desc">以下是关于六年级数学教育教学状况的基本情况调查，请根据您的实际情况做出选择。</p>

      <div class="question" id="question7">
        <p class="question-text">7. 您所在班级的六年级数学周课时数属于以下哪个范围？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 0~3节</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 4~5节</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 6~9节</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 10节及以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 对于“数学是什么”以及“应该如何教和学数学”，您的看法更符合以下哪种描述？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 有清晰且科学的认知，能很好地指导教学</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 有较为明确的认知，基本能支撑教学</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 认知较模糊，对教学有一定影响</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 缺乏清晰认知，难以有效指导教学</label>
        </div>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 您班级学生在数学课堂上的纪律表现及您引导学生进入学习状态的速度，更符合以下哪种情况？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"> 纪律优异，能快速引导学生进入学习状态</label>
          <label><input type="radio" v-model="formData.question9" value="B"> 纪律良好，基本能较快引导学生进入学习状态</label>
          <label><input type="radio" v-model="formData.question9" value="C"> 纪律一般，引导学生进入学习状态耗时较长</label>
          <label><input type="radio" v-model="formData.question9" value="D"> 纪律较差，难以引导学生进入学习状态</label>
        </div>
      </div>

      <div class="question" id="question10">
        <p class="question-text">10. 在数学教学中，您设计学习内容、预留讨论时间、提供学习资料、指导探究计划、引导分组讨论等探究性教学行为的使用频率如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question10" value="A"> 经常使用</label>
          <label><input type="radio" v-model="formData.question10" value="B"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question10" value="C"> 很少使用</label>
        </div>
      </div>

      <!-- 循环生成 Q11-Q35 -->
      <div v-for="(q, index) in likertQuestions" :key="'likert-' + index" class="question" :id="'question' + (index + 11)">
        <p class="question-text">{{ index + 11 }}. {{ q }}</p>
        <div class="options">
          <label v-for="opt in likertOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 11)]" :value="opt.value"> {{ opt.label }}
          </label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 您在数学教学中使用信息技术的频率是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question36" value="A"> 每节课都用</label>
          <label><input type="radio" v-model="formData.question36" value="B"> 大部分课用</label>
          <label><input type="radio" v-model="formData.question36" value="C"> 少数课用</label>
          <label><input type="radio" v-model="formData.question36" value="D"> 几乎不用</label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 您目前可获取的数学教学信息资源的满意度如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question37" value="A"> 非常满意</label>
          <label><input type="radio" v-model="formData.question37" value="B"> 比较满意</label>
          <label><input type="radio" v-model="formData.question37" value="C"> 不太满意</label>
          <label><input type="radio" v-model="formData.question37" value="D"> 很不满意</label>
        </div>
      </div>
    </div>

    <!-- 第三部分 教师培训 -->
    <div class="section">
      <h2 class="section-title">第三部分 六年级数学教师培训情况</h2>
      <p class="section-desc">以下是关于六年级数学教师培训的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question38">
        <p class="question-text">38. 您所在学校六年级数学教师的学历分布情况为（无教师数填0）：</p>
        <div class="options">
          <div>中专及以下：<input type="text" class="underline-input" v-model="formData.question38_1"> 人</div>
          <div>大专：<input type="text" class="underline-input" v-model="formData.question38_2"> 人</div>
          <div>本科：<input type="text" class="underline-input" v-model="formData.question38_3"> 人</div>
          <div>硕士：<input type="text" class="underline-input" v-model="formData.question38_4"> 人</div>
          <div>硕士以上：<input type="text" class="underline-input" v-model="formData.question38_5"> 人</div>
        </div>
      </div>

      <div class="question" id="question39">
        <div class="input-group-inline">
          39. 您本学年参加各级各类培训的总学时为：<input type="text" class="underline-input" v-model="formData.question39">
        </div>
      </div>

      <div class="question" id="question40">
        <div class="input-group-inline">
          40. 其中数学教育教学方面的学时为：<input type="text" class="underline-input" v-model="formData.question40">
        </div>
      </div>

      <div class="question" id="question41">
        <p class="question-text">41. 您近两年是否参加过以下级别的培训？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>培训级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in trainingLevels" :key="'q41-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question41_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question41_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question42">
        <p class="question-text">42. 您近两年参加过的培训是否涉及以下内容？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>培训内容</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in trainingContents" :key="'q42-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question42_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question42_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question43">
        <p class="question-text">43. 您认为以下培训内容对提高您的教育教学能力帮助最大？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>培训内容</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in trainingContents" :key="'q43-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question43_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question43_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question44">
        <p class="question-text">44. 通过培训，对您之后开展教育教学有帮助吗？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question44" value="A"> 没有帮助</label>
          <label><input type="radio" v-model="formData.question44" value="B"> 帮助很小</label>
          <label><input type="radio" v-model="formData.question44" value="C"> 帮助较大</label>
          <label><input type="radio" v-model="formData.question44" value="D"> 帮助很大</label>
        </div>
      </div>

      <div class="question" id="question45">
        <p class="question-text">45. 【多选】您认为以下哪些培训形式对您的帮助较大？</p>
        <div class="options">
          <label v-for="(item, index) in trainingForms" :key="'q45-' + index">
            <input type="checkbox" v-model="formData.question45" :value="String.fromCharCode(65 + index)"> {{ item }}
          </label>
        </div>
      </div>

      <div class="question" id="question46">
        <p class="question-text">46. 【多选】您认为当前您参加过的培训存在什么问题？</p>
        <div class="options">
          <label v-for="(item, index) in trainingProblems" :key="'q46-' + index">
            <input type="checkbox" v-model="formData.question46" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question46', String.fromCharCode(65 + index), 'question46_text')">
            {{ item }}
            <input v-if="index === trainingProblems.length - 1 && formData.question46.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question46_text">
          </label>
        </div>
      </div>
    </div>

    <!-- 第四部分 教研情况 -->
    <div class="section">
      <h2 class="section-title">第四部分 六年级数学教师教研情况</h2>
      <p class="section-desc">以下是关于六年级数学教师教研的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question47">
        <p class="question-text">47. 您本学期是否参加过以下级别的教研活动？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>教研活动级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in researchLevels" :key="'q47-' + index">
              <td>{{ item }}</td>
              <td><input type="radio" v-model="formData['question47_' + (index + 1)]" value="A"></td>
              <td><input type="radio" v-model="formData['question47_' + (index + 1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question48">
        <p class="question-text">48. 您本学期参加的校级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question48" value="A"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question48" value="B"> 效果一般</label>
          <label><input type="radio" v-model="formData.question48" value="C"> 效果较好</label>
          <label><input type="radio" v-model="formData.question48" value="D"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question49">
        <p class="question-text">49. 您本学期参加的区县级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question49" value="A"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question49" value="B"> 效果一般</label>
          <label><input type="radio" v-model="formData.question49" value="C"> 效果较好</label>
          <label><input type="radio" v-model="formData.question49" value="D"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question50">
        <p class="question-text">50. 【多选】您近两年是否参加过以下教研活动形式？</p>
        <div class="options">
          <label v-for="(item, index) in researchForms" :key="'q50-' + index">
            <input type="checkbox" v-model="formData.question50" :value="String.fromCharCode(65 + index)"> {{ item }}
          </label>
        </div>
      </div>

      <div class="question" id="question51">
        <p class="question-text">51. 【多选】您认为实际效果较好的教研活动形式是什么？</p>
        <div class="options">
          <label v-for="(item, index) in researchForms" :key="'q51-' + index">
            <input type="checkbox" v-model="formData.question51" :value="String.fromCharCode(65 + index)"> {{ item }}
          </label>
        </div>
      </div>

      <div class="question" id="question52">
        <p class="question-text">52. 【多选】您本学期是否参加以下教研活动内容？</p>
        <div class="options">
          <label v-for="(item, index) in researchContents" :key="'q52-' + index">
            <input type="checkbox" v-model="formData.question52" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question52', String.fromCharCode(65 + index), 'question52_text')">
            {{ item }}
            <input v-if="index === researchContents.length - 1 && formData.question52.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question52_text">
          </label>
        </div>
      </div>

      <div class="question" id="question53">
        <p class="question-text">53. 【多选】您认为对数学教育教学最有帮助的教研活动内容是什么？</p>
        <div class="options">
          <label v-for="(item, index) in researchContents" :key="'q53-' + index">
            <input type="checkbox" v-model="formData.question53" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question53', String.fromCharCode(65 + index), 'question53_text')">
            {{ item }}
            <input v-if="index === researchContents.length - 1 && formData.question53.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question53_text">
          </label>
        </div>
      </div>

      <div class="question" id="question54">
        <p class="question-text">54. 【多选】您认为当前开展的数学教研活动存在什么问题？</p>
        <div class="options">
          <label v-for="(item, index) in researchProblems" :key="'q54-' + index">
            <input type="checkbox" v-model="formData.question54" :value="String.fromCharCode(65 + index)" @change="handleCheckboxChange('question54', String.fromCharCode(65 + index), 'question54_text')">
            {{ item }}
            <input v-if="index === researchProblems.length - 1 && formData.question54.includes(String.fromCharCode(65 + index))" type="text" class="underline-input" v-model="formData.question54_text">
          </label>
        </div>
      </div>

      <div class="question" id="question55">
        <p class="question-text">55.您学校所在区县是否配备了数学教研员？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question55" value="A"> 未配备</label>
          <label><input type="radio" v-model="formData.question55" value="B"> 配备，是兼职数学教研</label>
          <label><input type="radio" v-model="formData.question55" value="C"> 配备，是专职数学教研员</label>
          <label><input type="radio" v-model="formData.question55" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question56">
        <p class="question-text">56. 您学校所在区县的数学教研员（含专职与兼职）是否曾到校指导过六年级数学教学工作？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question56" value="A"> 没有指导过</label>
          <label><input type="radio" v-model="formData.question56" value="B"> 指导过</label>
          <label><input type="radio" v-model="formData.question56" value="C"> 不清楚</label>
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
  name: 'Test31',
  data() {
    return {
      username: '',
      isSubmitting: false,
      formData: {
        question1_1: '', question1_2: '', question1_3: '', question1_4: '',
        question2: '', question3: '', question4: '', question5: '',
        question6_1: '', question6_2: '',
        question7: '', question8: '', question9: '', question10: '',
        // Q11-Q35 will be initialized dynamically
        question36: '', question37: '',
        question38_1: '', question38_2: '', question38_3: '', question38_4: '', question38_5: '',
        question39: '', question40: '',
        // Matrix questions will be dynamic
        question44: '',
        question45: [],
        question46: [], question46_text: '',
        question48: '', question49: '',
        question50: [], question51: [],
        question52: [], question52_text: '',
        question53: [], question53_text: '',
        question54: [], question54_text: '',
        question55: [],
        question56: ''
      },
      likertQuestions: [
        "您在课上会经常鼓励学生提问。",
        "数学课堂问题一般会以学习单、PPT、实物教具、黑板书写等多种方式呈现。",
        "您在教学中会有目的的提问，但由于课堂时间有限，一般不会追问学生。",
        "您会在数学课中经常开展合作学习活动。",
        "您通常以活动为媒介，促进学生间的交流讨论，如数学游戏、小组竞赛等。",
        "您会鼓励学生对教材中的例题、解题方法提出质疑，并通过启发、小组合作等方式培养学生的逻辑思维与推理能力。",
        "您会经常在课前、课中、课后布置一些开放性、探究性和创新性的作业内容。",
        "您在课堂中会通过规范的解题步骤示范，为学生提供清晰的学习参考。",
        "在数学思维培养中，您主要通过讲解的方式，帮助学生理解数学逻辑与规律。",
        "在讲解数学概念（如分数、百分数）或解决复杂应用题时，您会采用多种教学方法（如自主探究、小组讨论、实物演示）。",
        "您认为课堂导入应包含激发学生兴趣、新旧知识联系以及提高课堂效率等多方面。",
        "您在制定教学目标时，考虑本班学情，参照课标和教参等多方面内容。",
        "您能从单元整体角度思考教学目标和教学重难点，注重学生结构性知识的掌握。",
        "设计整体教学方案时，您会认真思考如何让学生更容易地吸收所教内容。",
        "您的数学课堂大多时间用于逐题讲解、逐知识点串讲，帮助学生掌握内容。",
        "在教学课堂中，您会经常开展小组评比活动，给予学生展示解题思路的机会。",
        "您会让学生利用课堂时间进行自主探究讨论数学问题。",
        "您会在学生遇到难以理解的数学概念时，您会引导其通过教材、教具辅助理解。",
        "您会提前告知学生学习任务，以便让学生有针对性地查找学习资料并进行合作探究。",
        "您会以多样化的方式向学生呈现学习资料，如文字资料、影像资料、图片资料等。",
        "您会给学生提供明确的学习主题, 鼓励学生尝试从不同思路出发制定探究计划。",
        "您会针对学生的体验和独特感受开展探究性学习，由课内向课外拓展。",
        "您经常设计具有开放性、生活性及趣味性的问题鼓励学生积极参与课堂上的小组讨论。",
        "在学生讨论的过程中，您会观察每个小组的讨论进展，且有时也会参与讨论。",
        "在讨论结束后，您会引导学生进行小组互评,并做好评估和总结。"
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
        "数学课程标准", "教材使用", "数学相关专业知识与技能", "教育教学评价",
        "数学校本资源的开发与利用", "教育信息技术", "六年级具体知识点解读",
        "六年级数学教学设计", "教育科学研究方法", "小学生数学学习心理", "考试研讨"
      ],
      trainingForms: [
        "专题式讲座", "参与式研讨", "教学观摩", "实践培训", "课例研究", "网络培训", "校际交流学习", "参观考察"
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
        "报告，讲座", "校级交流", "网络远程研修", "同课异构", "名师工作室", "赛课（如优质课比赛）"
      ],
      researchContents: [
        "学生学习研究", "教学内容分析", "课标和教科书解读分析", "教学方法改进", "教学活动设计和组织",
        "教学问题解决", "教学进度分析", "作业设计优化", "课堂评价", "考试命题", "考试分析",
        "研讨课打磨", "教学资源的拓展与应用", "家庭教育指导", "其他"
      ],
      researchProblems: [
        "教研活动次数太少", "教研活动次数太多", "每次教研活动时间太短", "每次教研活动时间太长",
        "教研活动大多为了落实学校行政管理事务", "教研活动多围绕教研组日常事务开展（如核对试卷、检查教案等）",
        "教研活动缺乏实践的针对性", "教研主题之间缺乏关联性", "教研活动有发言无交流",
        "教师大多时候作为听众，被动参与", "教研活动的总结质量较低", "教研活动与工作安排冲突", "其他问题"
      ]
    };
  },
  computed: {
    isFormValid() {
      const otherMappings = {
        question46: 'P',
        question52: 'O',
        question53: 'O',
        question54: 'M'
      };
      for (const key in this.formData) {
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
          if (!value || String(value).trim() === '') return false;
        }
      }
      return true;
    }
  },
  created() {
    // Initialize dynamic fields
    for(let i = 11; i <= 35; i++) {
      this.$set(this.formData, 'question' + i, '');
    }
    // Initialize Matrix fields
    this.trainingLevels.forEach((_, i) => {
      this.$set(this.formData, 'question41_' + (i + 1), '');
    });
    this.trainingContents.forEach((_, i) => {
      this.$set(this.formData, 'question42_' + (i + 1), '');
      this.$set(this.formData, 'question43_' + (i + 1), '');
    });
    this.researchLevels.forEach((_, i) => {
      this.$set(this.formData, 'question47_' + (i + 1), '');
    });
  },
  mounted() {
    this.checkAuth();
    this.loadFromCache();
  },
  watch: {
    formData: {
      handler(newVal) {
        if (this.username) {
          localStorage.setItem('test31_cache_' + this.username, JSON.stringify(newVal));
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
      const cached = localStorage.getItem('test31_cache_' + this.username);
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
    // 查找第一个未填写的题目ID
    findFirstErrorField() {
      const isEmpty = (val) => {
        if (Array.isArray(val)) return val.length === 0;
        return !val || String(val).trim() === '';
      };
      
      for (let i = 1; i <= 56; i++) {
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
        
        // 3. Check text fields
        const textKey = `${key}_text`;
        if (Object.prototype.hasOwnProperty.call(this.formData, textKey)) {
           const otherMappings = {
              question46: 'P',
              question52: 'O',
              question53: 'O',
              question54: 'M'
           };
           const otherVal = otherMappings[key];
           if (otherVal) {
              const parentVal = this.formData[key];
              if (Array.isArray(parentVal) && parentVal.includes(otherVal)) {
                 if (isEmpty(this.formData[textKey])) return key;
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

      // 处理多选题数组转字符串
      const arrayFields = ['question45', 'question46', 'question50', 'question51', 'question52', 'question53', 'question54'];
      arrayFields.forEach(key => {
        if (Array.isArray(submitData[key])) {
          submitData[key] = submitData[key].join(',');
        }
      });
      
      this.isSubmitting = true
      request.post("/test31/submit", submitData)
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

.subtitle {
  font-size: 20px; /* Adjusted size */
  color: #FF4D4D;
  margin: 0;
  margin-bottom: 15px;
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
  margin-top: 10px;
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

/* New Styles */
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
