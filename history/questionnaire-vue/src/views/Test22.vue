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
      <h1 class="title">2025年省级义务教育体育/心理学科质量监测（初中学生问卷）</h1>
      <div class="introduction" style="text-align:left">
        <p>亲爱的同学：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;你好！</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;为全面了解我省义务教育阶段学生的体育锻炼与健康状况，诚挚邀请你参加以下问卷调查，问卷的所有回答都将严格保密，仅用于整体统计分析，不会对个人产生任何影响，请根据你的实际情况和真实感受填写，你提供的信息将成为我们改进学校体育工作、促进同学们健康成长的重要参考。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;感谢你的参与和支持，期待你的宝贵反馈！</p>
      </div>
    </div>

    <!-- 基本信息 -->
    <div class="section">
      <div class="question" v-for="item in basicInfoQuestions" :key="item.id" :id="'question' + item.id">
        <p class="question-text">{{ item.id }}. {{ item.text }}</p>
        <div class="options">
          <label v-for="(opt, index) in item.options" :key="opt">
            <input type="radio" v-model="formData['question' + item.id]" :value="getOptionLetter(index)">
            <span class="option-label">{{ opt }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 问卷主体 -->
    <div class="section" v-for="(section, sIndex) in sections" :key="sIndex">
      <h2 class="section-title">{{ section.title }}</h2>
      
      <div v-for="(sub, subIndex) in section.subsections" :key="subIndex">
        <h3 style="font-size: 16px; color: #666; margin: 15px 0; font-weight: bold;">{{ sub.title }}</h3>
        <div class="question" v-for="q in sub.questions" :key="q.id" :id="'question' + q.id">
          <p class="question-text">{{ q.text }}</p>
          <div class="options">
            <label v-for="(opt, index) in q.options" :key="opt">
              <input type="radio" v-model="formData['question' + q.id]" :value="getOptionLetter(index)">
              <span class="option-label">{{ opt }}</span>
            </label>
          </div>
        </div>
      </div>
    </div>

    <!-- 五、学生心理健康状况 -->
    <div class="section">
      <h2 class="section-title">五、学生心理健康状况</h2>
      
      <!-- 基础信息 (Continued) -->
      <h3 class="subsection-title">（一）基本信息（续）</h3>
      <div class="question" id="question41">
        <p class="question-text">41.你是独生子女吗？</p>
        <div class="options">
          <label>
            <input type="radio" v-model="formData.question41" value="A">
            <span class="option-label">是</span>
          </label>
          <label>
            <input type="radio" v-model="formData.question41" value="B">
            <span class="option-label">否</span>
          </label>
        </div>
      </div>
      <div class="question" id="question42">
        <p class="question-text">42.你爸爸的学历：</p>
        <div class="options">
          <label v-for="opt in eduOptions" :key="opt.value">
            <input type="radio" v-model="formData.question42" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question43">
        <p class="question-text">43.你妈妈的学历：</p>
        <div class="options">
          <label v-for="opt in eduOptions" :key="opt.value">
            <input type="radio" v-model="formData.question43" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第一部分 -->
      <h3 class="subsection-title">（二）生活感受</h3>
      <div class="section-desc">
        说明：请花一些时间想一想，你的生活中有哪些重要的人和事。然后认真阅读题目，并从选项中选出一个最符合你实际情况的答案。
      </div>
      <div class="matrix-container">
        <table class="matrix-table">
          <thead>
            <tr>
              <th class="matrix-question-col">题目</th>
              <th v-for="opt in part1Options" :key="opt.value" class="matrix-option-col">{{ opt.label }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(q, index) in part1Questions" :key="'p1-'+index">
              <td class="question-text-cell">{{ index + 44 }}.{{ q }}</td>
              <td v-for="opt in part1Options" :key="opt.value" class="option-cell">
                <input type="radio" :name="'question' + (index + 44)" :value="opt.value" v-model="formData['question' + (index + 44)]">
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 第二部分 -->
      <h3 class="subsection-title">（三）社会支持</h3>
      <div class="section-desc">
        说明：接下来，你将看到一些关于家人、亲友、同学的题目，请根据题目和你自身的符合程度回答。
      </div>
      <div class="matrix-container">
        <table class="matrix-table">
          <thead>
            <tr>
              <th class="matrix-question-col">题目</th>
              <th v-for="opt in part2Options" :key="opt.value" class="matrix-option-col">{{ opt.label }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(q, index) in part2Questions" :key="'p2-'+index">
              <td class="question-text-cell">{{ index + 49 }}.{{ q }}</td>
              <td v-for="opt in part2Options" :key="opt.value" class="option-cell">
                <input type="radio" :name="'question' + (index + 49)" :value="opt.value" v-model="formData['question' + (index + 49)]">
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 第三部分 -->
      <h3 class="subsection-title">（四）作息与网络</h3>
      <div class="question" id="question69">
        <p class="question-text">69.开学以来，你早上一般几点起床？</p>
        <div class="options">
          <label v-for="opt in part3Q1Options" :key="opt.value">
            <input type="radio" v-model="formData.question69" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question70">
        <p class="question-text">70.开学以来，你晚上一般几点上床休息？</p>
        <div class="options">
          <label v-for="opt in part3Q2Options" :key="opt.value">
            <input type="radio" v-model="formData.question70" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question71">
        <p class="question-text">71.你们学校有没有午休？</p>
        <div class="options">
          <label>
            <input type="radio" v-model="formData.question71" value="A">
            <span class="option-label">有</span>
          </label>
          <label>
            <input type="radio" v-model="formData.question71" value="B">
            <span class="option-label">没有</span>
          </label>
        </div>
      </div>

      <!-- 第四部分 -->
      <h3 class="subsection-title">（五）网络使用情况</h3>
      <div class="question" id="question72">
        <p class="question-text">72.请问你平时主要用哪种方式上网？【请选择你使用最多的1~3个选项】</p>
        <div class="options">
          <label v-for="opt in part4Q1Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question72" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
          <div v-if="formData.question72.includes('G')" class="other-input-container">
             <input type="text" class="inline-input" v-model="formData.question72_text" placeholder="">
          </div>
        </div>
      </div>
      <div class="question" id="question73">
        <p class="question-text">73.你上网主要使用哪些软件？【请选择你使用最多的1~3个选项】</p>
        <div class="options">
          <label v-for="opt in part4Q2Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question73" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
          <div v-if="formData.question73.includes('I')" class="other-input-container">
             <input type="text" class="inline-input" v-model="formData.question73_text" placeholder="">
          </div>
        </div>
      </div>
      <div class="question" id="question74">
        <p class="question-text">74.你通常会使用哪个软件辅助学习？</p>
        <div class="options">
          <label v-for="opt in part4Q3Options" :key="opt.value">
            <input type="radio" v-model="formData.question74" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
          <div v-if="formData.question74 === 'F'" class="other-input-container">
             <input type="text" class="inline-input" v-model="formData.question74_text" placeholder="">
          </div>
        </div>
      </div>
      <div class="question" id="question75">
        <p class="question-text">75.你通常会使用哪个人工智能软件？</p>
        <div class="options">
          <label v-for="opt in part4Q4Options" :key="opt.value">
            <input type="radio" v-model="formData.question75" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
          <div v-if="formData.question75 === 'E'" class="other-input-container">
             <input type="text" class="inline-input" v-model="formData.question75_text" placeholder="">
          </div>
        </div>
      </div>
      <div class="question" id="question76">
        <p class="question-text">76.你们学校是否允许带手机或电话手表进入学校？</p>
        <div class="options">
          <label v-for="opt in part4Q5Options" :key="opt.value">
            <input type="radio" v-model="formData.question76" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question77">
        <p class="question-text">77.我知道贵州省的省会是：</p>
        <div class="options">
          <label v-for="opt in part4Q6Options" :key="opt.value">
            <input type="radio" v-model="formData.question77" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <div class="section-desc">
        说明：请根据你上网的情况来回答以下问题，这里提到的“上网”可以是使用电脑、手机、电话手表、平板等各种方式。
      </div>
      <div class="question" v-for="(q, index) in part4BQuestions" :key="'p4b-'+index" :id="'question' + (index + 78)">
        <p class="question-text">{{ index + 78 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part4BOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 78)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第五部分 -->
      <h3 class="subsection-title">（六）情绪与压力</h3>
      <div class="section-desc">
        说明：在最近2周里，你受到过以下哪些问题的困扰，请仔细回忆每个问题出现了多少天。
      </div>
      <div class="question" v-for="(q, index) in part5AQuestions" :key="'p5a-'+index" :id="'question' + (index + 97)">
        <p class="question-text">{{ index + 97 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part5AOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 97)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <div class="section-desc">
        说明：以下题目描述的是考试期间的感受，请你根据自己的情况回答。
      </div>
      <div class="question" v-for="(q, index) in part5BQuestions" :key="'p5b-'+index" :id="'question' + (index + 99)">
        <p class="question-text">{{ index + 99 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part5BOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 99)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第六部分 -->
      <h3 class="subsection-title">（七）心理健康教育</h3>
      <div class="question" id="question104">
        <p class="question-text">104.给你上心理健康课的老师：</p>
        <div class="options">
          <label v-for="opt in part6Q1Options" :key="opt.value">
            <input type="radio" v-model="formData.question104" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question105">
        <p class="question-text">105.开学以来你参加过以下哪些心理活动：【可多选】</p>
        <div class="options">
          <label v-for="opt in part6Q2Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question105" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
           <div v-if="formData.question105.includes('G')" class="other-input-container">
             <input type="text" class="inline-input" v-model="formData.question105_text" placeholder="">
          </div>
        </div>
      </div>
      <div class="question" id="question106">
        <p class="question-text">106.开学以来，你有没有上过心理健康课：</p>
        <div class="options">
          <label v-for="opt in part6Q3Options" :key="opt.value">
            <input type="radio" v-model="formData.question106" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question107">
        <p class="question-text">107.当你需要寻求心理上的帮助，你们学校提供的主要途径有：【可多选】</p>
        <div class="options">
          <label v-for="opt in part6Q4Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question107" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question108">
        <p class="question-text">108.你是否知道你们学校的心理辅导室在哪里？</p>
        <div class="options">
          <label v-for="opt in part6Q5Options" :key="opt.value">
            <input type="radio" v-model="formData.question108" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第七部分 -->
      <h3 class="subsection-title">（八）近期感受</h3>
      <div class="section-desc">
        说明：下面是一些你可能有过或感觉到的情况和想法，请按照过去1周出现的天数作答。
      </div>
      <div class="question" v-for="(q, index) in part7Questions" :key="'p7-'+index">
        <p class="question-text">{{ index + 109 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part7Options" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 109)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第八部分 -->
      <h3 class="subsection-title">（九）心理韧性</h3>
      <div class="section-desc">
        说明：接下来，你将看到一些句子，请你判断句子里提到的事情在你身上发生过多少次。请你根据过去一个月的情况回答。
      </div>
      <div class="question" v-for="(q, index) in part8Questions" :key="'p8-'+index">
        <p class="question-text">{{ index + 119 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part8Options" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 119)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>

      <!-- 第九部分 -->
      <h3 class="subsection-title">（十）校园欺凌</h3>
      <div class="section-desc">
        说明：接下来，你会看到一些关于欺凌的问题。请根据开学以来的实际情况回答。开学以来，有人：
      </div>
      <div class="question" v-for="(q, index) in part9AQuestions" :key="'p9a-'+index">
        <p class="question-text">{{ index + 129 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part9AOptions" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 129)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question152">
        <p class="question-text">152.你通常会将被欺负的事情告诉哪些人？【本题可多选】</p>
        <div class="options">
          <label v-for="opt in part9Q1Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question152" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question153">
        <p class="question-text">153.当你的同学被欺负时，学校老师、工作人员等成年人会及时制止吗？</p>
        <div class="options">
          <label>
            <input type="radio" v-model="formData.question153" value="A">
            <span class="option-label">不会制止</span>
          </label>
          <label>
            <input type="radio" v-model="formData.question153" value="B">
            <span class="option-label">会制止</span>
          </label>
        </div>
      </div>

      <!-- 第十部分 -->
      <h3 class="subsection-title">（十一）家庭情况</h3>
      <div class="question" id="question154">
        <p class="question-text">154.你是跟随父母从外地来这里上学的吗？</p>
        <div class="options">
          <label>
            <input type="radio" v-model="formData.question154" value="A">
            <span class="option-label">是</span>
          </label>
          <label>
            <input type="radio" v-model="formData.question154" value="B">
            <span class="option-label">否</span>
          </label>
        </div>
      </div>
      <div class="question" id="question155">
        <p class="question-text">155.你的父母：</p>
        <div class="options">
          <label v-for="opt in part10Q2Options" :key="opt.value">
            <input type="radio" v-model="formData.question155" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question156">
        <p class="question-text">156.如果你的父母全部都在外地工作，开学以来，你多久和他们联系一次？</p>
        <div class="options">
          <label v-for="opt in part10Q3Options" :key="opt.value">
            <input type="radio" v-model="formData.question156" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question157">
        <p class="question-text">157.父母与你谈论学习相关问题的次数？</p>
        <div class="options">
          <label v-for="opt in part10Q4Options" :key="opt.value">
            <input type="radio" v-model="formData.question157" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question158">
        <p class="question-text">158.你本学期的家长会是谁参加的？</p>
        <div class="options">
          <label v-for="opt in part10Q5Options" :key="opt.value">
            <input type="radio" v-model="formData.question158" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
      <div class="question" id="question159">
        <p class="question-text">159.你是住校生吗？</p>
        <div class="options">
          <label>
            <input type="radio" v-model="formData.question159" value="A">
            <span class="option-label">是</span>
          </label>
          <label>
            <input type="radio" v-model="formData.question159" value="B">
            <span class="option-label">否</span>
          </label>
        </div>
      </div>

      <!-- 第十一部分 -->
      <h3 class="subsection-title">（十二）学习态度</h3>
      <div class="section-desc">
        说明：接下来，你将看到一些关于学习的题目，请根据题目和你自身的符合程度回答。
      </div>
      <div class="question" v-for="(q, index) in part11Questions" :key="'p11-'+index">
        <p class="question-text">{{ index + 160 }}.{{ q }}</p>
        <div class="options horizontal-options">
          <label v-for="opt in part11Options" :key="opt.value">
            <input type="radio" v-model="formData['question' + (index + 160)]" :value="opt.value">
            <span class="option-label">{{ opt.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" @click="submitForm" :disabled="isSubmitting" :loading="isSubmitting">提交问卷</el-button>
    </div>

    <!-- 结束语 -->
    <div class="ending">
      <p>感谢您的参与！您的回答将有助于我们更好地了解和改进学校体育工作。</p>
    </div>
  </div>
</template>

<script>
import request from "@/utils/requests";

export default {
  name: 'Test22',
  data() {
    return {
      username: '',
      formData: {
        // Initialize 1-40 (Original)
        ...Array.from({ length: 40 }, (_, i) => i + 1).reduce((acc, curr) => {
          acc[`question${curr}`] = '';
          return acc;
        }, {}),
        // Initialize 41-163 (Psych part)
        ...Array.from({ length: 163 - 40 }, (_, i) => i + 41).reduce((acc, curr) => {
          acc[`question${curr}`] = '';
          return acc;
        }, {}),
        // Array fields for checkboxes
        question72: [],
        question73: [],
        question105: [],
        question107: [],
        question152: [],
        // Text fields
        question72_text: '',
        question73_text: '',
        question74_text: '',
        question75_text: '',
        question105_text: ''
      },
      isSubmitting: false,
      basicInfoQuestions: [
        { id: 1, text: '你的性别：', options: ['男', '女'] },
        { id: 2, text: '民族：', options: ['汉族', '少数民族'] }
      ],
      sections: [
        {
          title: "一、学生健康生活方式",
          subsections: [
            {
              title: "（一）用眼习惯",
              questions: [
                { id: 3, text: "3. 你平均每天在校内看电子屏幕（如电子白板、电视、电脑等）的时间大约是？", options: ["不看", "1小时以内（含1小时）", "1～2小时（含2小时）", "2～3小时（含3小时）", "3～4小时（含4小时）", "4小时以上"] },
                { id: 4, text: "4. 你平均每天在校外看电子屏幕（如家里、课外辅导机构等）的时间大约是？", options: ["不看", "1小时以内（含1小时）", "1～2小时（含2小时）", "2～3小时（含3小时）", "3～4小时（含4小时）", "4小时以上"] }
              ]
            },
            {
              title: "（二）睡眠状况",
              questions: [
                { id: 5, text: "5. 你平均每天的睡眠时间大约是？", options: ["7小时以下", "7～8小时（含7小时）", "8～9小时（含8小时）", "9小时及以上"] },
                { id: 6, text: "6. 你觉得自己的睡眠质量怎么样？", options: ["很好", "较好", "较差", "很差"] }
              ]
            },
            {
              title: "（三）自主锻炼",
              questions: [
                { id: 7, text: "7. 除了体育课和大课间，你平均每周自主进行体育锻炼（如跑步、跳绳、打球等）多少次？", options: ["0次", "1次", "2次", "3次及以上"] },
                { id: 8, text: "8. 你平均每次自主进行体育锻炼的时间大约是？", options: ["30分钟以内（含30分钟）", "30分钟～1小时", "1小时及以上"] }
              ]
            },
            {
              title: "（四）吸烟问题",
              questions: [
                { id: 9, text: "9. 你是否吸过烟（包括电子烟）？", options: ["是", "否"] }
              ]
            }
          ]
        },
        {
          title: "二、学生体育品德状况",
          subsections: [
            {
              title: "（一）体育精神",
              questions: [
                { id: 10, text: "10. 在体育活动中遇到困难时（如体能达到极限、技能难以掌握），你通常会？", options: ["主动尝试克服，坚持到底", "在鼓励下愿意尝试", "有点害怕，想放弃", "直接放弃"] },
                { id: 11, text: "11. 在体育活动中，你能够坚持到底、不轻易放弃的情况是？", options: ["总是能", "经常能", "有时能", "很少能", "从不能"] }
              ]
            },
            {
              title: "（二）体育道德",
              questions: [
                { id: 12, text: "12. 体育与健康课程的学习中，你遵守规则的情况是？", options: ["总是能自觉遵守", "大多数时候能遵守", "有时会违反规则", "很少遵守规则"] },
                { id: 13, text: "13. 在体育比赛中，对于“公平竞争”（如不投机取巧、尊重对手），你的做法是？", options: ["总是能做到", "大多数时候能做到", "有时做不到", "很少能做到"] }
              ]
            },
            {
              title: "（三）体育品格",
              questions: [
                { id: 14, text: "14. 在体育活动中，你具有集体荣誉感（如为团队胜利努力、维护班级荣誉）的表现是？", options: ["总是有", "经常有", "有时有", "很少有", "从没有"] }
              ]
            }
          ]
        },
        {
          title: "三、体育教学与体育教师工作状况",
          subsections: [
            {
              title: "（一）体育课程开设",
              questions: [
                { id: 15, text: "15. 你们每周上几节体育课？", options: ["0节", "1节", "2节", "3节", "4节及以上"] },
                { id: 16, text: "16. 你喜欢上体育课吗？", options: ["很喜欢", "比较喜欢", "一般", "不太喜欢", "很不喜欢"] },
                { id: 17, text: "17. 你喜欢你的体育老师吗？", options: ["很喜欢", "比较喜欢", "一般", "不太喜欢", "很不喜欢"] }
              ]
            },
            {
              title: "（二）健康教育课程",
              questions: [
                { id: 18, text: "18. 你们学校是怎样上健康教育课的？", options: ["没上过", "上过，包含在体育课里", "上过，包含在其他课里", "上过，专门的健康教育课"] }
              ]
            },
            {
              title: "（三）体育教学方式",
              questions: [
                { id: 19, text: "19. 体育老师上课时，对运动项目进行讲解、示范和个别指导的情况是？", options: ["总是会", "经常会", "有时会", "很少会", "从不会"] }
              ]
            }
          ]
        },
        {
          title: "四、学校体育卫生工作状况",
          subsections: [
            {
              title: "（一）校内体育活动",
              questions: [
                { id: 20, text: "20. 你们学校安排大课间体育活动的频率是？", options: ["每天都有", "经常有（每周3～4天）", "有时有（每周1～2天）", "很少有（每月1-3次）", "从来没有"] },
                { id: 21, text: "21. 你们学校开设了体育兴趣小组、社团或俱乐部吗？", options: ["有", "没有"] },
                { id: 22, text: "22. 你喜欢学校开展的课外体育活动吗？", options: ["很喜欢", "比较喜欢", "一般", "不太喜欢", "很不喜欢"] }
              ]
            },
            {
              title: "（二）体育设施保障",
              questions: [
                { id: 23, text: "23. 你对学校体育场地（如操场、篮球场等）的开放和使用情况满意吗？", options: ["很满意", "比较满意", "一般", "不太满意", "很不满意"] }
              ]
            },
            {
              title: "（三）安全教育",
              questions: [
                { id: 24, text: "24. 班主任对你们进行“如何避免或预防交通事故”教育的情况是？", options: ["经常教", "有时教", "很少教", "从来没有"] },
                { id: 25, text: "25. 班主任对你们进行“如何在火灾、地震中保护自己”教育的情况是？", options: ["经常教", "有时教", "很少教", "从来没有"] },
                { id: 26, text: "26. 学校组织开展安全教育课的情况是？", options: ["从来没有", "每两年1次", "每学期1次", "每年1次", "每学期2次及以上"] },
                { id: 27, text: "27. 学校组织开展安全知识讲座的情况是？", options: ["从来没有", "每两年1次", "每学期1次", "每年1次", "每学期2次及以上"] },
                { id: 28, text: "28. 学校组织开展火灾疏散演习的情况是？", options: ["从来没有", "每两年1次", "每学期1次", "每年1次", "每学期2次及以上"] },
                { id: 29, text: "29. 学校组织开展地震逃生演习的情况是？", options: ["从来没有", "每两年1次", "每学期1次", "每年1次", "每学期2次及以上"] },
                { id: 30, text: "30. 学校组织开展自救和互救演习的情况是？", options: ["从来没有", "每两年1次", "每学期1次", "每年1次", "每学期2次及以上"] }
              ]
            },
            {
              title: "（四）医疗卫生",
              questions: [
                { id: 31, text: "31. 你们学校每天安排做几次眼保健操？", options: ["从来不做", "几天一次", "每天1次", "每天2次"] },
                { id: 32, text: "32. 你们学校每年组织几次视力检查？", options: ["从来不做", "几年1次", "每年1次", "每年2次", "每年3次及以上"] },
                { id: 33, text: "33. 你们学校组织学生体检的频率是？", options: ["未组织", "三年以上1次", "两年1次", "一年1次", "一年2次"] },
                { id: 34, text: "34. 你们学校有医务室（或卫生室）吗？", options: ["有", "没有"] }
              ]
            },
            {
              title: "（五）习惯督促",
              questions: [
                { id: 35, text: "35. 班主任提醒你们要加强体育锻炼的情况是？", options: ["总是提醒", "经常提醒", "有时提醒", "很少提醒", "从不提醒"] },
                { id: 36, text: "36. 班主任给全体学生讲过体育锻炼的好处吗？", options: ["未讲过", "讲过"] },
                { id: 37, text: "37. 班主任本学期在学生进行大课间（含课间操）体育活动时在场的情况？", options: ["不在场", "不经常在场", "经常在场"] },
                { id: 38, text: "38. 班主任提醒你们要吃早餐的情况是？", options: ["总是提醒", "经常提醒", "有时提醒", "很少提醒", "从不提醒"] },
                { id: 39, text: "39. 班主任提醒你们要早睡早起、保证充足睡眠的情况是？", options: ["总是提醒", "经常提醒", "有时提醒", "很少提醒", "从不提醒"] },
                { id: 40, text: "40. 班主任提醒你们要注意保护视力的情况是？", options: ["总是提醒", "经常提醒", "有时提醒", "很少提醒", "从不提醒"] }
              ]
            }
          ]
        }
      ],
      // Psych Options (Copied from Test23)
      eduOptions: [
        { label: '小学', value: 'A' },
        { label: '初中', value: 'B' },
        { label: '高中（中专）', value: 'C' },
        { label: '大学（大专或本科）', value: 'D' },
        { label: '研究生', value: 'E' },
        { label: '不清楚', value: 'F' }
      ],
      part1Questions: [
        '我现在的生活与我想象中理想的样子非常接近。',
        '我的生活条件很好。',
        '我对自己的生活感到满意。',
        '到目前为止，我已经得到了我认为生活中最重要的东西。',
        '如果可以回到过去，我不想改变生活中的任何事情。'
      ],
      part1Options: [
        { label: '非常不同意', value: 'A' },
        { label: '不同意', value: 'B' },
        { label: '比较不同意', value: 'C' },
        { label: '中立', value: 'D' },
        { label: '比较同意', value: 'E' },
        { label: '同意', value: 'F' },
        { label: '非常同意', value: 'G' }
      ],
      part2Questions: [
        '大多数同学都很关心我。',
        '面对两难的选择时，我会主动向他人寻求帮助。',
        '当有烦恼时，我会主动向家人、亲友倾诉。',
        '我经常能得到同学、朋友的照顾和支持。',
        '当遇到困难时，我经常会向家人、亲人寻求帮助。',
        '我周围有许多关系密切、可以给予我支持和帮助的人。',
        '在我遇到问题时，同学、朋友会出现在我身旁。',
        '在困难的时候，我可以依靠家人或亲友。',
        '我经常从同学、朋友那里获得情感上的帮助和支持。',
        '我经常能得到家人、亲友的照顾和支持。',
        '需要时，同学、亲友会借钱给我。',
        '当遇到麻烦时，我通常会主动寻求别人的帮助。',
        '当我生病时，总能得到家人、亲友的照顾。',
        '当有烦恼时，我会主动向同学、朋友倾诉。',
        '在我遇到问题时，家人、亲友会出现在我身旁。',
        '我经常从家人、亲友那里获得情感上的帮助和支持。',
        '当遇到困难时，我经常会向同学、朋友寻求帮助。',
        '我们班同学之间相互尊重，互相关心。',
        '我们班师生关系和谐，老师公平对待每位学生。',
        '我们班学习氛围积极向上，能激励我努力学习。'
      ],
      part2Options: [
        { label: '完全不符合', value: 'A' },
        { label: '比较不符合', value: 'B' },
        { label: '不确定', value: 'C' },
        { label: '比较符合', value: 'D' },
        { label: '完全符合', value: 'E' }
      ],
      part3Q1Options: [
        { label: '早上5点半及之前', value: 'A' },
        { label: '早上5点半~6点', value: 'B' },
        { label: '早上6点~6点半', value: 'C' },
        { label: '早上6点半~7点', value: 'D' },
        { label: '早上7点~7点半', value: 'E' },
        { label: '早上7点半之后', value: 'F' }
      ],
      part3Q2Options: [
        { label: '晚上9点及之前', value: 'A' },
        { label: '晚上9点~9点半', value: 'B' },
        { label: '晚上9点半~10点', value: 'C' },
        { label: '晚上10点~10点半', value: 'D' },
        { label: '晚上10点半~11点', value: 'E' },
        { label: '晚上11点~11点半', value: 'F' },
        { label: '晚上11点半之后', value: 'G' }
      ],
      part4Q1Options: [
        { label: '电话手表', value: 'A' },
        { label: '家里的电脑', value: 'B' },
        { label: '学校的电脑', value: 'C' },
        { label: '自己的手机或平板电脑', value: 'D' },
        { label: '家人的手机或平板电脑', value: 'E' },
        { label: '网吧', value: 'F' },
        { label: '其他设备', value: 'G' }
      ],
      part4Q2Options: [
        { label: 'QQ', value: 'A' },
        { label: '微信', value: 'B' },
        { label: '抖音', value: 'C' },
        { label: '快手', value: 'D' },
        { label: '小红书', value: 'E' },
        { label: '贴吧', value: 'F' },
        { label: '电话手表的软件', value: 'G' },
        { label: 'B站', value: 'H' },
        { label: '其他社交软件', value: 'I' }
      ],
      part4Q3Options: [
        { label: '未使用过', value: 'A' },
        { label: '作业帮', value: 'B' },
        { label: '小猿搜题/猿辅导', value: 'C' },
        { label: '学而思', value: 'D' },
        { label: '豆包/豆包爱学', value: 'E' },
        { label: '其他学习软件', value: 'F' }
      ],
      part4Q4Options: [
        { label: '未使用过', value: 'A' },
        { label: '豆包', value: 'B' },
        { label: '元宝', value: 'C' },
        { label: 'DeepSeek', value: 'D' },
        { label: '其他人工智能软件', value: 'E' }
      ],
      part4Q5Options: [
        { label: '不允许', value: 'A' },
        { label: '允许，并且没人管', value: 'B' },
        { label: '允许，但要向老师申请', value: 'C' }
      ],
      part4Q6Options: [
        { label: '贵阳', value: 'A' },
        { label: '金阳', value: 'B' },
        { label: '莱阳', value: 'C' },
        { label: '襄阳', value: 'D' },
        { label: '阜阳', value: 'E' }
      ],
      part4BQuestions: [
        '我每天早上醒来，第一件想到的事就是上网。',
        '没有网络，我的生活就毫无乐趣可言。',
        '我只要有一段时间没有上网就会情绪低落。',
        '我只要有一段时间没有上网，就会觉得自已好像错过什么。',
        '不管再累，上网时总觉得很有精神。',
        '当我上完网后要去做别的事，却又忍不住再次上网看看。',
        '我发现自己上网的时间越来越长。',
        '我每周上网的时间比上个学期增加许多。',
        '比起以前，我必须花更多时间上网才能感到满足。',
        '其实我每次都只想上网待一小会儿，但常常超出计划的时长。',
        '上网对我的身体健康造成负面的影响。',
        '因为上网的原因，我平常休闲活动的时间减少了。',
        '上网对我的学业已造成一些负面的影响。',
        '我发现自已因为上网而减少了和身边朋友的联系。',
        '我曾因上网而腰酸背痛，或有其他身体不适。',
        '我曾不止一次因为上网而睡眠不足。',
        '我常因为上网而睡得更晚，尤其是在假期、周末。',
        '我曾因为熬夜上网而导致白天没有精神。',
        '曾不只一次有人告诉我，我花了太多时间在网络上。'
      ],
      part4BOptions: [
        { label: '完全不符合', value: 'A' },
        { label: '比较不符合', value: 'B' },
        { label: '比较符合', value: 'C' },
        { label: '完全符合', value: 'D' }
      ],
      part5AQuestions: [
        '感觉紧张、焦虑或烦躁。',
        '不能停止或控制担忧，总是对某件事情感到担忧。'
      ],
      part5AOptions: [
        { label: '从来没有过', value: 'A' },
        { label: '1~6天', value: 'B' },
        { label: '7天及以上', value: 'C' },
        { label: '几乎每天都出现', value: 'D' }
      ],
      part5BQuestions: [
        '在考试中，我感到非常紧张。',
        '我希望不要被考试弄得如此烦恼。',
        '每到重要的考试，我都有很强的失败感。',
        '每到重要的考试，我都感到非常恐慌。',
        '在考试中，我非常紧张，甚至把知道的内容也忘记了。'
      ],
      part5BOptions: [
        { label: '从未发生', value: 'A' },
        { label: '有时发生', value: 'B' },
        { label: '经常发生', value: 'C' },
        { label: '总是发生', value: 'D' }
      ],
      part6Q1Options: [
        { label: '同时也上语文、数学或其他科目的课', value: 'A' },
        { label: '只给我们上心理健康课', value: 'B' },
        { label: '上课的老师不固定', value: 'C' },
        { label: '不清楚', value: 'D' },
        { label: '我们没有上过心理健康课', value: 'E' }
      ],
      part6Q2Options: [
        { label: '主题班会', value: 'A' },
        { label: '专题讲座', value: 'B' },
        { label: '主题活动（如525活动月）', value: 'C' },
        { label: '团体心理辅导', value: 'D' },
        { label: '个体心理辅导', value: 'E' },
        { label: '心理社团/第二课堂', value: 'F' },
        { label: '其他形式', value: 'G' },
        { label: '心理测试', value: 'H' },
        { label: '以上都没有', value: 'I' }
      ],
      part6Q3Options: [
        { label: '没有上过', value: 'A' },
        { label: '开学以来上过', value: 'B' },
        { label: '最近一个月上过', value: 'C' },
        { label: '最近一周上过', value: 'D' }
      ],
      part6Q4Options: [
        { label: '向班主任或任课老师求助', value: 'A' },
        { label: '向同学及好友求助', value: 'B' },
        { label: '青少年心理援助热线（12355等）', value: 'C' },
        { label: '心理辅导室预约', value: 'D' },
        { label: '心理信箱求助', value: 'E' },
        { label: '线上平台求助（网络咨询/AI咨询等）', value: 'F' },
        { label: '向父母或其他监护人求助', value: 'G' }
      ],
      part6Q5Options: [
        { label: '学校有心理辅导室，并且我知道在哪里', value: 'A' },
        { label: '学校有心理辅导室，但我不知道在哪里', value: 'B' },
        { label: '学校没有心理辅导室', value: 'C' }
      ],
      part7Questions: [
        '我感到消沉。',
        '我觉得沮丧，就算有家人和朋友帮助也不管用。',
        '我感到不快乐。',
        '我提不起劲儿来。',
        '我生活不愉快。',
        '我感到悲伤难过。',
        '本题请选择几乎每天都出现。',
        '我觉得做每件事都费力。',
        '我觉得孤独。',
        '我不能集中精力做事。'
      ],
      part7Options: [
        { label: '从来没有过', value: 'A' },
        { label: '1~2天（很少出现）', value: 'B' },
        { label: '3~4天（经常出现）', value: 'C' },
        { label: '5~7天（几乎每天都出现）', value: 'D' }
      ],
      part8Questions: [
        '在遇到困难时，我能够调整并适应变化。',
        '不管生活或学习中发生什么，我都能应对。',
        '遇到难题时，我试着乐观面对。',
        '经历疾病、伤害或其他困难后，我能够很快恢复。',
        '遇到失败和挫折，我会更加坚强。',
        '在压力下，我能够集中精力并清晰思考。',
        '我不会因为失败而感到沮丧。',
        '在处理生活中的挑战和困难时，我认为自己是一个坚强的人。',
        '压力之下，我仍然能集中精力思考问题。',
        '我能够处理不愉快或痛苦的感觉，例如悲伤、害怕和生气。'
      ],
      part8Options: [
        { label: '从未有过', value: 'A' },
        { label: '很少', value: 'B' },
        { label: '有时', value: 'C' },
        { label: '经常', value: 'D' },
        { label: '总是', value: 'E' }
      ],
      part9AQuestions: [
        '给我起外号、嘲笑我。',
        '故意孤立我，把我排除在朋友圈子之外，或者完全忽视我。',
        '打、踢、推，或者恶意对待我。',
        '散播有关于我的谣言。',
        '拿走我的钱、抢走我的东西或弄坏我的东西。',
        '强迫我做一些我不愿做的事情。',
        '在网上给我发伤害或威胁我的信息。',
        '在网上散播有关我的谣言。',
        '冒充我的身份在网上发布我的隐私或虚假信息。',
        '在网上发表与我有关的恶意评论。',
        '通过网络向他人发送有关我的谣言。',
        '冒充我的身份在网上发布他人隐私或攻击他人。',
        '忽视我在微信群、QQ群等群聊发送的信息。',
        '在微信、QQ、电话手表等将我拉黑，或不允许我访问他的微信朋友圈、QQ空间等。',
        '未经我允许，公开我发给他/她的信息、留言、聊天记录、照片等。',
        '将我踢出微信群、QQ群或其他聊天群。',
        '盗取或破解我的微信、QQ等账号，拿来做坏事。',
        '通过网络方式向他人发送我的不雅谣言。',
        '在网上散播与我有关的不雅谣言。',
        '在网上发布与我有关的不雅照片或视频。',
        '公开我的私人照片、视频或其它材料。',
        '向我发送不雅信息，让我感到反感。',
        '本题请你选择有时发生。'
      ],
      part9AOptions: [
        { label: '从未发生', value: 'A' },
        { label: '很少发生', value: 'B' },
        { label: '有时发生', value: 'C' },
        { label: '经常发生', value: 'D' },
        { label: '频繁发生', value: 'E' }
      ],
      part9Q1Options: [
        { label: '没有告诉过他人', value: 'A' },
        { label: '班主任或任课老师', value: 'B' },
        { label: '学校里的其他成年人（如其他老师、校长、校医、保安、心理老师、宿管）', value: 'C' },
        { label: '父母或监护人（爷爷奶奶、外公外婆或其他亲戚）', value: 'D' },
        { label: '兄弟姐妹', value: 'E' },
        { label: '班里同学', value: 'F' },
        { label: '朋友', value: 'G' }
      ],
      part10Q2Options: [
        { label: '父亲在外地工作，母亲在家照顾我生活', value: 'A' },
        { label: '母亲在外地工作，父亲在家照顾我生活', value: 'B' },
        { label: '父母亲都在外地工作，哥哥姐姐照顾我生活', value: 'C' },
        { label: '父母亲都在外地工作，爷爷奶奶、外公外婆或其他亲戚照顾我生活', value: 'D' },
        { label: '父母亲都在外地工作，没有人照顾我生活', value: 'E' }
      ],
      part10Q3Options: [
        { label: '父母中至少一人在家', value: 'A' },
        { label: '父母都在外地，每天都联系', value: 'B' },
        { label: '父母都在外地，每个星期都联系', value: 'C' },
        { label: '父母都在外地，每个月都联系', value: 'D' },
        { label: '父母都在外地，和他们的联系没有固定时间', value: 'E' },
        { label: '父母都在外地，开学以来还没有联系过', value: 'F' }
      ],
      part10Q4Options: [
        { label: '每天都谈论', value: 'A' },
        { label: '每周都谈论', value: 'B' },
        { label: '每个月都谈论', value: 'C' },
        { label: '很少谈论', value: 'D' },
        { label: '从不过问', value: 'E' }
      ],
      part10Q5Options: [
        { label: '父亲或母亲', value: 'A' },
        { label: '爷爷奶奶或外公外婆', value: 'B' },
        { label: '其他亲戚', value: 'C' },
        { label: '没有人参加', value: 'D' },
        { label: '这学期没有开家长会', value: 'E' }
      ],
      part11Questions: [
        '我没有学习的动力，经常想要放弃。',
        '我经常感到自己的学习能力不足。',
        '我对学习失去了兴趣。',
        '我经常感到学习没有意义。'
      ],
      part11Options: [
        { label: '完全不符合', value: 'A' },
        { label: '比较不符合', value: 'B' },
        { label: '不确定', value: 'C' },
        { label: '比较符合', value: 'D' },
        { label: '完全符合', value: 'E' }
      ]
    };
  },
  computed: {
    isFormValid() {
      for (let i = 1; i <= 163; i++) {
        const val = this.formData[`question${i}`];
        if (Array.isArray(val)) {
          if (val.length === 0) return false;
        } else {
          if (!val) return false;
        }
      }
      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test22_form_data', JSON.stringify(val));
        
        // Clear text fields if option deselected
        if (!val.question72.includes('G')) this.formData.question72_text = '';
        if (!val.question73.includes('I')) this.formData.question73_text = '';
        if (val.question74 !== 'F') this.formData.question74_text = '';
        if (val.question75 !== 'E') this.formData.question75_text = '';
        if (!val.question105.includes('G')) this.formData.question105_text = '';
      },
      deep: true
    }
  },
  mounted() {
    this.checkAuth();
    const cachedData = localStorage.getItem('test22_form_data');
    if (cachedData) {
      try {
        const parsed = JSON.parse(cachedData);
        this.formData = { ...this.formData, ...parsed };
      } catch (e) {
        console.error('Failed to load cached data', e);
      }
    }
  },
  methods: {
    getOptionLetter(index) {
      return String.fromCharCode(65 + index);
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
    
    // 查找第一个未填写的题目ID
    findFirstErrorField() {
      for (let i = 1; i <= 163; i++) {
        const key = `question${i}`;
        const val = this.formData[key];
        if (Array.isArray(val)) {
          if (val.length === 0) return key;
        } else {
          if (!val) return key;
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
      
      const dataToSubmit = {
        username: this.username,
        ...this.formData
      };
      
      // Process arrays
      const arrayFields = ['question72', 'question73', 'question105', 'question107', 'question152'];
      arrayFields.forEach(k => {
        if (Array.isArray(dataToSubmit[k])) {
          dataToSubmit[k] = dataToSubmit[k].join(',');
        }
      });
      
      this.isSubmitting = true
      request.post("/test22/submit", dataToSubmit)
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
  color: white;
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
  font-size: 24px;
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

.subsection-title {
  font-size: 16px;
  color: #666;
  margin: 15px 0;
  font-weight: bold;
}

.section-desc {
  color: #666;
  margin-bottom: 20px;
  font-size: 14px;
  background-color: #f9f9f9;
  padding: 10px;
  border-radius: 4px;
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

.horizontal-options {
    flex-direction: row;
    flex-wrap: wrap;
    gap: 15px;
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

.other-input-container {
    margin-left: 20px;
    display: inline-block;
}

.inline-input {
    border: none;
    border-bottom: 1px solid #333;
    outline: none;
    background: transparent;
    width: 150px;
    text-align: center;
    font-size: 14px;
    padding-bottom: 2px;
}

.inline-input:focus {
    border-bottom: 2px solid #009FCC;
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

/* Matrix Table Styles */
.matrix-container {
  margin-bottom: 25px;
  overflow-x: auto;
  background: #fff;
  border-radius: 6px;
  padding: 5px;
}

.matrix-table {
  width: 100%;
  border-collapse: collapse;
  background-color: #fff;
}

.matrix-table th,
.matrix-table td {
  border: 1px solid #e0e0e0;
  padding: 12px 10px;
  text-align: center;
  font-size: 14px;
}

.matrix-table th {
  background-color: #f0f7ff;
  color: #009FCC;
  font-weight: bold;
}

.matrix-question-col {
  text-align: left;
  min-width: 200px;
}

.question-text-cell {
  text-align: left !important;
  font-weight: 500;
}

.matrix-table tr:nth-child(even) {
  background-color: #fafafa;
}

.matrix-table tr:hover {
  background-color: #f5f5f5;
}
</style>
