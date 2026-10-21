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
      <h1 class="title">2025年省级义务教育体育/心理学科质量监测（小学学生问卷）</h1>
      <div class="introduction" style="text-align:left">
        <p>亲爱的同学：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;你好！</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;为全面了解我省义务教育阶段学生的体育锻炼与健康状况，诚挚邀请你参加以下问卷调查，问卷的所有回答都将严格保密，仅用于整体统计分析，不会对个人产生任何影响，请根据你的实际情况和真实感受填写，你提供的信息将成为我们改进学校体育工作、促进同学们健康成长的重要参考。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;感谢你的参与和支持，期待你的宝贵反馈！</p>
      </div>
    </div>

    <div class="section">
      <div class="question" id="question1">
        <p class="question-text">1. 你的性别：</p>
        <div class="options">
          <label v-for="option in question1Options" :key="option.value">
            <input type="radio" v-model="formData.question1" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 民族：</p>
        <div class="options">
          <label v-for="option in question2Options" :key="option.value">
            <input type="radio" v-model="formData.question2" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 一、学生健康生活方式 -->
    <div class="section">
      <h2 class="section-title">一、学生健康生活方式</h2>
      
      <h3>（一）用眼习惯</h3>
      <div class="question" id="question3">
        <p class="question-text">3. 你平均每天在校内看电子屏幕（如电子白板、电视、电脑等）的时间大约是？</p>
        <div class="options">
          <label v-for="option in question3Options" :key="option.value">
            <input type="radio" v-model="formData.question3" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question4">
        <p class="question-text">4. 你平均每天在校外看电子屏幕（如家里、课外辅导机构等）的时间大约是？</p>
        <div class="options">
          <label v-for="option in question4Options" :key="option.value">
            <input type="radio" v-model="formData.question4" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（二）睡眠状况</h3>
      <div class="question" id="question5">
        <p class="question-text">5. 你平均每天的睡眠时间大约是？</p>
        <div class="options">
          <label v-for="option in question5Options" :key="option.value">
            <input type="radio" v-model="formData.question5" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question6">
        <p class="question-text">6. 你觉得自己的睡眠质量怎么样？</p>
        <div class="options">
          <label v-for="option in question6Options" :key="option.value">
            <input type="radio" v-model="formData.question6" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（三）自主锻炼</h3>
      <div class="question" id="question7">
        <p class="question-text">7. 除了体育课和大课间，你平均每周自主进行体育锻炼（如跑步、跳绳、打球等）多少次？</p>
        <div class="options">
          <label v-for="option in question7Options" :key="option.value">
            <input type="radio" v-model="formData.question7" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 你平均每次自主进行体育锻炼的时间大约是？</p>
        <div class="options">
          <label v-for="option in question8Options" :key="option.value">
            <input type="radio" v-model="formData.question8" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 二、学生体育品德状况 -->
    <div class="section">
      <h2 class="section-title">二、学生体育品德状况</h2>

      <h3>（一）体育精神</h3>
      <div class="question" id="question9">
        <p class="question-text">9. 在体育与健康课程的学习中，遇到困难时，你面对困难的态度是？</p>
        <div class="options">
          <label v-for="option in question9Options" :key="option.value">
            <input type="radio" v-model="formData.question9" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（二）体育道德</h3>
      <div class="question" id="question10">
        <p class="question-text">10. 在体育游戏或比赛中，你遵守规则的情况是？</p>
        <div class="options">
          <label v-for="option in question10Options" :key="option.value">
            <input type="radio" v-model="formData.question10" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 在体育比赛中，对于“公平竞争”（如不投机取巧、尊重对手），你的做法是？</p>
        <div class="options">
          <label v-for="option in question11Options" :key="option.value">
            <input type="radio" v-model="formData.question11" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（三）体育品格</h3>
      <div class="question" id="question12">
        <p class="question-text">12. 当同学在体育活动中需要帮助时（如摔倒、不会使用器材），你通常会？</p>
        <div class="options">
          <label v-for="option in question12Options" :key="option.value">
            <input type="radio" v-model="formData.question12" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">13. 在体育活动中，你使用文明用语、礼貌对待同学和老师的情况是？</p>
        <div class="options">
          <label v-for="option in question13Options" :key="option.value">
            <input type="radio" v-model="formData.question13" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 三、体育教学与体育教师工作状况 -->
    <div class="section">
      <h2 class="section-title">三、体育教学与体育教师工作状况</h2>

      <h3>（一）体育课程开设</h3>
      <div class="question" id="question14">
        <p class="question-text">14. 你们每周上几节体育课？</p>
        <div class="options">
          <label v-for="option in question14Options" :key="option.value">
            <input type="radio" v-model="formData.question14" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">15. 你喜欢上体育课吗？</p>
        <div class="options">
          <label v-for="option in question15Options" :key="option.value">
            <input type="radio" v-model="formData.question15" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question16">
        <p class="question-text">16. 你喜欢你的体育老师吗？</p>
        <div class="options">
          <label v-for="option in question16Options" :key="option.value">
            <input type="radio" v-model="formData.question16" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（二）健康教育课程</h3>
      <div class="question" id="question17">
        <p class="question-text">17. 你们学校是怎样上健康教育课的？</p>
        <div class="options">
          <label v-for="option in question17Options" :key="option.value">
            <input type="radio" v-model="formData.question17" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（三）体育教学方式</h3>
      <div class="question" id="question18">
        <p class="question-text">18. 体育老师上课时，对运动项目进行讲解、示范和个别指导的情况是？</p>
        <div class="options">
          <label v-for="option in question18Options" :key="option.value">
            <input type="radio" v-model="formData.question18" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 四、学校体育卫生工作状况 -->
    <div class="section">
      <h2 class="section-title">四、学校体育卫生工作状况</h2>

      <h3>（一）校内体育活动</h3>
      <div class="question" id="question19">
        <p class="question-text">19. 你们学校安排大课间体育活动的频率是？</p>
        <div class="options">
          <label v-for="option in question19Options" :key="option.value">
            <input type="radio" v-model="formData.question19" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question20">
        <p class="question-text">20. 你们学校开设了体育兴趣小组、社团或俱乐部吗？</p>
        <div class="options">
          <label v-for="option in question20Options" :key="option.value">
            <input type="radio" v-model="formData.question20" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question21">
        <p class="question-text">21. 你喜欢学校开展的课外体育活动吗？</p>
        <div class="options">
          <label v-for="option in question21Options" :key="option.value">
            <input type="radio" v-model="formData.question21" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（二）体育设施保障</h3>
      <div class="question" id="question22">
        <p class="question-text">22. 你对学校体育场地（如操场、篮球场等）的开放和使用情况满意吗？</p>
        <div class="options">
          <label v-for="option in question22Options" :key="option.value">
            <input type="radio" v-model="formData.question22" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（三）安全教育</h3>
      <div class="question" id="question23">
        <p class="question-text">23. 班主任对你们进行“如何避免或预防交通事故”教育的情况是？</p>
        <div class="options">
          <label v-for="option in question23Options" :key="option.value">
            <input type="radio" v-model="formData.question23" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question24">
        <p class="question-text">24. 班主任对你们进行“如何在火灾、地震中保护自己”教育的情况是？</p>
        <div class="options">
          <label v-for="option in question24Options" :key="option.value">
            <input type="radio" v-model="formData.question24" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 学校组织开展安全教育课的情况是？</p>
        <div class="options">
          <label v-for="option in question25Options" :key="option.value">
            <input type="radio" v-model="formData.question25" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question26">
        <p class="question-text">26. 学校组织开展安全知识讲座的情况是？</p>
        <div class="options">
          <label v-for="option in question26Options" :key="option.value">
            <input type="radio" v-model="formData.question26" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question27">
        <p class="question-text">27. 学校组织开展火灾疏散演习的情况是？</p>
        <div class="options">
          <label v-for="option in question27Options" :key="option.value">
            <input type="radio" v-model="formData.question27" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question28">
        <p class="question-text">28. 学校组织开展地震逃生演习的情况是？</p>
        <div class="options">
          <label v-for="option in question28Options" :key="option.value">
            <input type="radio" v-model="formData.question28" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question29">
        <p class="question-text">29. 学校组织开展自救和互救演习的情况是？</p>
        <div class="options">
          <label v-for="option in question29Options" :key="option.value">
            <input type="radio" v-model="formData.question29" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（四）医疗卫生</h3>
      <div class="question" id="question30">
        <p class="question-text">30. 你们学校每天安排做几次眼保健操？</p>
        <div class="options">
          <label v-for="option in question30Options" :key="option.value">
            <input type="radio" v-model="formData.question30" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question31">
        <p class="question-text">31. 你们学校每年组织几次视力检查？</p>
        <div class="options">
          <label v-for="option in question31Options" :key="option.value">
            <input type="radio" v-model="formData.question31" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question32">
        <p class="question-text">32. 你们学校组织学生体检的频率是？</p>
        <div class="options">
          <label v-for="option in question32Options" :key="option.value">
            <input type="radio" v-model="formData.question32" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33. 你们学校有医务室（或卫生室）吗？</p>
        <div class="options">
          <label v-for="option in question33Options" :key="option.value">
            <input type="radio" v-model="formData.question33" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <h3>（五）习惯督促</h3>
      <div class="question" id="question34">
        <p class="question-text">34. 班主任提醒你们要加强体育锻炼的情况是？</p>
        <div class="options">
          <label v-for="option in question34Options" :key="option.value">
            <input type="radio" v-model="formData.question34" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question35">
        <p class="question-text">35. 班主任给全体学生讲过体育锻炼的好处吗？</p>
        <div class="options">
          <label v-for="option in question35Options" :key="option.value">
            <input type="radio" v-model="formData.question35" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 班主任本学期在学生进行大课间（含课间操）体育活动时在场的情况？</p>
        <div class="options">
          <label v-for="option in question36Options" :key="option.value">
            <input type="radio" v-model="formData.question36" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 班主任提醒你们要吃早餐的情况是？</p>
        <div class="options">
          <label v-for="option in question37Options" :key="option.value">
            <input type="radio" v-model="formData.question37" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">38. 班主任提醒你们要早睡早起、保证充足睡眠的情况是？</p>
        <div class="options">
          <label v-for="option in question38Options" :key="option.value">
            <input type="radio" v-model="formData.question38" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question39">
        <p class="question-text">39. 班主任提醒你们要注意保护视力的情况是？</p>
        <div class="options">
          <label v-for="option in question39Options" :key="option.value">
            <input type="radio" v-model="formData.question39" :value="option.value">
            <span class="option-label">{{ option.label }}</span>
          </label>
        </div>
      </div>

    </div>

    <!-- 五、学生心理健康状况 -->
    <div class="section">
      <h2 class="section-title">五、学生心理健康状况</h2>
      <div v-for="(section, sIndex) in sections" :key="sIndex" class="section-block">
        <h3 v-if="section.title" class="subsection-title">{{ section.title }}</h3>
        <p v-if="section.desc" class="section-desc">{{ section.desc }}</p>

        <div v-for="(item, iIndex) in section.items" :key="iIndex">
          
          <!-- 矩阵题 (表格形式) -->
          <div v-if="item.type === 'matrix'" class="matrix-container">
            <table class="matrix-table">
              <thead>
                <tr>
                  <th class="matrix-question-col">题目</th>
                  <th v-for="opt in item.options" :key="opt.val" class="matrix-option-col">{{ opt.txt }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="q in item.questions" :key="q.key">
                  <td class="question-text-cell">{{ q.label }}</td>
                  <td v-for="opt in item.options" :key="opt.val" class="option-cell">
                    <input type="radio" :name="q.key" :value="opt.val" v-model="formData[q.key]" @change="handleInput(q.key)">
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- 普通题目 -->
          <div v-else class="question">
            <p class="question-text">{{ item.label }}</p>
            <div class="options">
              <!-- 单选 -->
              <template v-if="item.inputType === 'radio'">
                <label v-for="opt in item.options" :key="opt.val">
                  <input type="radio" :name="item.key" :value="opt.val" v-model="formData[item.key]" @change="handleInput(item.key)">
                  <span class="option-label">{{ opt.txt }}</span>
                  <!-- 其他选项输入框 -->
                  <input 
                    v-if="opt.hasInput && formData[item.key] === opt.val" 
                    type="text" 
                    class="input-underline" 
                    v-model="formData[item.key + '_text']"
                    @input="saveCache"
                  >
                </label>
              </template>
              
              <!-- 多选 -->
              <template v-if="item.inputType === 'checkbox'">
                <label v-for="opt in item.options" :key="opt.val">
                  <input type="checkbox" :value="opt.val" v-model="formData[item.key]" @change="handleCheckboxChange(item.key, opt)">
                  <span class="option-label">{{ opt.txt }}</span>
                   <!-- 其他选项输入框 (多选) -->
                   <input 
                    v-if="opt.hasInput && formData[item.key].includes(opt.val)" 
                    type="text" 
                    class="input-underline" 
                    v-model="formData[item.key + '_text']"
                    @input="saveCache"
                  >
                </label>
              </template>
            </div>
          </div>
        </div>
      </div>
    </div>
    
    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" @click="submitForm" :disabled="isSubmitting" :loading="isSubmitting">提交问卷</el-button>
    </div>

    <!-- 结束语 -->
    <div class="ending">
      <p>本次调查到此结束。感谢您为全省中小学生健康成长做出的贡献！祝您生活愉快，学习进步！</p>
    </div>
  </div>
</template>

<script>
import request from "@/utils/requests";

// 选项常量
const OPT_SEX = [{val:'A', txt:'男'}, {val:'B', txt:'女'}];
const OPT_YESNO = [{val:'A', txt:'是'}, {val:'B', txt:'否'}];
const OPT_EDU = [
  {val:'A', txt:'小学'}, {val:'B', txt:'初中'}, {val:'C', txt:'高中（中专）'},
  {val:'D', txt:'大学（大专或本科）'}, {val:'E', txt:'研究生'}, {val:'F', txt:'不清楚'}
];
const OPT_AGREE_7 = [
  {val:'A', txt:'非常不同意'}, {val:'B', txt:'不同意'}, {val:'C', txt:'比较不同意'},
  {val:'D', txt:'中立'}, {val:'E', txt:'比较同意'}, {val:'F', txt:'同意'}, {val:'G', txt:'非常同意'}
];
const OPT_CONFORM_5 = [
  {val:'A', txt:'完全不符合'}, {val:'B', txt:'比较不符合'}, {val:'C', txt:'不确定'},
  {val:'D', txt:'比较符合'}, {val:'E', txt:'完全符合'}
];
const OPT_SLEEP_WAKE = [
  {val:'A', txt:'早上5点半及之前'}, {val:'B', txt:'早上5点半~6点'}, {val:'C', txt:'早上6点~6点半'},
  {val:'D', txt:'早上6点半~7点'}, {val:'E', txt:'早上7点~7点半'}, {val:'F', txt:'早上7点半之后'}
];
const OPT_SLEEP_BED = [
  {val:'A', txt:'晚上9点及之前'}, {val:'B', txt:'晚上9点~9点半'}, {val:'C', txt:'晚上9点半~10点'},
  {val:'D', txt:'晚上10点~10点半'}, {val:'E', txt:'晚上10点半~11点'}, {val:'F', txt:'晚上11点~11点半'},
  {val:'G', txt:'晚上11点半之后'}
];
const OPT_HAS_NOT = [{val:'A', txt:'有'}, {val:'B', txt:'没有'}];
const OPT_NET_WAY = [
  {val:'A', txt:'电话手表'}, {val:'B', txt:'家里的电脑'}, {val:'C', txt:'学校的电脑'},
  {val:'D', txt:'自己的手机或平板电脑'}, {val:'E', txt:'家人的手机或平板电脑'}, {val:'F', txt:'网吧'},
  {val:'G', txt:'其他设备', hasInput: true}
];
const OPT_NET_APP = [
  {val:'A', txt:'QQ'}, {val:'B', txt:'微信'}, {val:'C', txt:'抖音'},
  {val:'D', txt:'快手'}, {val:'E', txt:'小红书'}, {val:'F', txt:'贴吧'},
  {val:'G', txt:'电话手表的软件'}, {val:'H', txt:'B站'}, {val:'I', txt:'其他社交软件', hasInput: true}
];
const OPT_STUDY_APP = [
  {val:'A', txt:'未使用过'}, {val:'B', txt:'作业帮'}, {val:'C', txt:'小猿搜题/猿辅导'},
  {val:'D', txt:'学而思'}, {val:'E', txt:'豆包/豆包爱学'}, {val:'F', txt:'其他学习软件', hasInput: true}
];
const OPT_AI_APP = [
  {val:'A', txt:'未使用过'}, {val:'B', txt:'豆包'}, {val:'C', txt:'元宝'},
  {val:'D', txt:'DeepSeek'}, {val:'E', txt:'其他人工智能软件', hasInput: true}
];
const OPT_PHONE_RULE = [
  {val:'A', txt:'不允许'}, {val:'B', txt:'允许，并且没人管'}, {val:'C', txt:'允许，但要向老师申请'}
];
const OPT_CAPITAL = [
  {val:'A', txt:'贵阳'}, {val:'B', txt:'金阳'}, {val:'C', txt:'莱阳'}, {val:'D', txt:'襄阳'}, {val:'E', txt:'阜阳'}
];
const OPT_CONFORM_4 = [
  {val:'A', txt:'完全不符合'}, {val:'B', txt:'比较不符合'}, {val:'C', txt:'比较符合'}, {val:'D', txt:'完全符合'}
];
const OPT_FREQ_4 = [
  {val:'A', txt:'从来没有过'}, {val:'B', txt:'1~6天'}, {val:'C', txt:'7天及以上'}, {val:'D', txt:'几乎每天都出现'}
];
const OPT_HAPPEN_4 = [
  {val:'A', txt:'从未发生'}, {val:'B', txt:'有时发生'}, {val:'C', txt:'经常发生'}, {val:'D', txt:'总是发生'}
];
const OPT_TEACHER_TYPE = [
  {val:'A', txt:'同时也上语文、数学或其他科目的课'}, {val:'B', txt:'只给我们上心理健康课'},
  {val:'C', txt:'上课的老师不固定'}, {val:'D', txt:'不清楚'}, {val:'E', txt:'我们没有上过心理健康课'}
];
const OPT_PSY_ACT = [
  {val:'A', txt:'主题班会'}, {val:'B', txt:'专题讲座'}, {val:'C', txt:'主题活动（如525活动月）'},
  {val:'D', txt:'团体心理辅导'}, {val:'E', txt:'个体心理辅导'}, {val:'F', txt:'心理社团/第二课堂'},
  {val:'G', txt:'其他形式', hasInput: true}, {val:'H', txt:'心理测试'}, {val:'I', txt:'以上都没有'}
];
const OPT_PSY_CLASS = [
  {val:'A', txt:'没有上过'}, {val:'B', txt:'开学以来上过'}, {val:'C', txt:'最近一个月上过'}, {val:'D', txt:'最近一周上过'}
];
const OPT_HELP_WAY = [
  {val:'A', txt:'向班主任或任课老师求助'}, {val:'B', txt:'向同学及好友求助'}, {val:'C', txt:'青少年心理援助热线（12355等）'},
  {val:'D', txt:'心理辅导室预约'}, {val:'E', txt:'心理信箱求助'}, {val:'F', txt:'线上平台求助（网络咨询/AI咨询等）'},
  {val:'G', txt:'向父母或其他监护人求助'}
];
const OPT_KNOW_ROOM = [
  {val:'A', txt:'学校有心理辅导室，并且我知道在哪里'}, {val:'B', txt:'学校有心理辅导室，但我不知道在哪里'}, {val:'C', txt:'学校没有心理辅导室'}
];
const OPT_FREQ_4_DEP = [
  {val:'A', txt:'从来没有过'}, {val:'B', txt:'1~2天（很少出现）'}, {val:'C', txt:'3~4天（经常出现）'}, {val:'D', txt:'5~7天（几乎每天都出现）'}
];
const OPT_FREQ_5_RES = [
  {val:'A', txt:'从未有过'}, {val:'B', txt:'很少'}, {val:'C', txt:'有时'}, {val:'D', txt:'经常'}, {val:'E', txt:'总是'}
];
const OPT_FREQ_5_BUL = [
  {val:'A', txt:'从未发生'}, {val:'B', txt:'很少发生'}, {val:'C', txt:'有时发生'}, {val:'D', txt:'经常发生'}, {val:'E', txt:'频繁发生'}
];
const OPT_TELL_WHO = [
  {val:'A', txt:'没有告诉过他人'}, {val:'B', txt:'班主任或任课老师'}, {val:'C', txt:'学校里的其他成年人（如其他老师、校长、校医、保安、心理老师、宿管）'},
  {val:'D', txt:'父母或监护人（爷爷奶奶、外公外婆或其他亲戚）'}, {val:'E', txt:'兄弟姐妹'}, {val:'F', txt:'班里同学'}, {val:'G', txt:'朋友'}
];
const OPT_STOP_BULLY = [{val:'A', txt:'不会制止'}, {val:'B', txt:'会制止'}];
const OPT_PARENTS_WORK = [
  {val:'A', txt:'父亲在外地工作，母亲在家照顾我生活'}, {val:'B', txt:'母亲在外地工作，父亲在家照顾我生活'},
  {val:'C', txt:'父母亲都在外地工作，哥哥姐姐照顾我生活'}, {val:'D', txt:'父母亲都在外地工作，爷爷奶奶、外公外婆或其他亲戚照顾我生活'},
  {val:'E', txt:'父母亲都在外地工作，没有人照顾我生活'}
];
const OPT_CONTACT_FREQ = [
  {val:'A', txt:'父母中至少一人在家'}, {val:'B', txt:'父母都在外地，每天都联系'}, {val:'C', txt:'父母都在外地，每个星期都联系'},
  {val:'D', txt:'父母都在外地，每个月都联系'}, {val:'E', txt:'父母都在外地，和他们的联系没有固定时间'}, {val:'F', txt:'父母都在外地，开学以来还没有联系过'}
];
const OPT_TALK_FREQ = [
  {val:'A', txt:'每天都谈论'}, {val:'B', txt:'每周都谈论'}, {val:'C', txt:'每个月都谈论'}, {val:'D', txt:'很少谈论'}, {val:'E', txt:'从不过问'}
];
const OPT_MEETING = [
  {val:'A', txt:'父亲或母亲'}, {val:'B', txt:'爷爷奶奶或外公外婆'}, {val:'C', txt:'其他亲戚'}, {val:'D', txt:'没有人参加'}, {val:'E', txt:'这学期没有开家长会'}
];
export default {
  name: "Test12",
  data() {
    return {
      username: localStorage.getItem("username") || "",
      formData: {
        // Init question1-39 (Original Test12)
        ...Array.from({ length: 39 }, (_, i) => i + 1).reduce((acc, curr) => {
          acc[`question${curr}`] = '';
          return acc;
        }, {})
      },
      isSubmitting: false,
      sections: [], // Psych sections
      // 选项数据 (Original Test12)
      question1Options: [
        { value: "A", label: "男" },
        { value: "B", label: "女" }
      ],
      question2Options: [
        { value: "A", label: "汉族" },
        { value: "B", label: "少数民族" }
      ],
      question3Options: [
        { value: "A", label: "不看" },
        { value: "B", label: "1小时以内（含1小时）" },
        { value: "C", label: "1～2小时（含2小时）" },
        { value: "D", label: "2～3小时（含3小时）" },
        { value: "E", label: "3～4小时（含4小时）" },
        { value: "F", label: "4小时以上" }
      ],
      question4Options: [
        { value: "A", label: "不看" },
        { value: "B", label: "1小时以内（含1小时）" },
        { value: "C", label: "1～2小时（含2小时）" },
        { value: "D", label: "2～3小时（含3小时）" },
        { value: "E", label: "3～4小时（含4小时）" },
        { value: "F", label: "4小时以上" }
      ],
      question5Options: [
        { value: "A", label: "7小时以下" },
        { value: "B", label: "7～8小时（含7小时）" },
        { value: "C", label: "8～9小时（含8小时）" },
        { value: "D", label: "9小时及以上" }
      ],
      question6Options: [
        { value: "A", label: "很好" },
        { value: "B", label: "较好" },
        { value: "C", label: "较差" },
        { value: "D", label: "很差" }
      ],
      question7Options: [
        { value: "A", label: "0次" },
        { value: "B", label: "1次" },
        { value: "C", label: "2次" },
        { value: "D", label: "3次及以上" }
      ],
      question8Options: [
        { value: "A", label: "30分钟以内（含30分钟）" },
        { value: "B", label: "30分钟～1小时" },
        { value: "C", label: "1小时及以上" }
      ],
      question9Options: [
        { value: "A", label: "主动尝试克服，坚持到底" },
        { value: "B", label: "在鼓励下愿意尝试" },
        { value: "C", label: "有点害怕，想放弃" },
        { value: "D", label: "直接放弃" }
      ],
      question10Options: [
        { value: "A", label: "总是能自觉遵守" },
        { value: "B", label: "大多数时候能遵守" },
        { value: "C", label: "有时会违反规则" },
        { value: "D", label: "很少遵守规则" }
      ],
      question11Options: [
        { value: "A", label: "总是能做到" },
        { value: "B", label: "大多数时候能做到" },
        { value: "C", label: "有时做不到" },
        { value: "D", label: "很少能做到" }
      ],
      question12Options: [
        { value: "A", label: "总是主动上前帮助" },
        { value: "B", label: "如果看到会去帮助" },
        { value: "C", label: "很少主动去帮助" },
        { value: "D", label: "从不关心" }
      ],
      question13Options: [
        { value: "A", label: "总是能做到" },
        { value: "B", label: "大多数时候能做到" },
        { value: "C", label: "有时做不到" },
        { value: "D", label: "很少能做到" }
      ],
      question14Options: [
        { value: "A", label: "0节" },
        { value: "B", label: "1节" },
        { value: "C", label: "2节" },
        { value: "D", label: "3节" },
        { value: "E", label: "4节及以上" }
      ],
      question15Options: [
        { value: "A", label: "很喜欢" },
        { value: "B", label: "比较喜欢" },
        { value: "C", label: "一般" },
        { value: "D", label: "不太喜欢" },
        { value: "E", label: "很不喜欢" }
      ],
      question16Options: [
        { value: "A", label: "很喜欢" },
        { value: "B", label: "比较喜欢" },
        { value: "C", label: "一般" },
        { value: "D", label: "不太喜欢" },
        { value: "E", label: "很不喜欢" }
      ],
      question17Options: [
        { value: "A", label: "没上过，包含在体育课里" },
        { value: "B", label: "上过，包含在体育课里" },
        { value: "C", label: "上过，包含在其他课里" },
        { value: "D", label: "上过，专门的健康教育课" }
      ],
      question18Options: [
        { value: "A", label: "总是会" },
        { value: "B", label: "经常会" },
        { value: "C", label: "有时会" },
        { value: "D", label: "很少会" },
        { value: "E", label: "从不会" }
      ],
      question19Options: [
        { value: "A", label: "每天都有" },
        { value: "B", label: "经常有（每周3～4天）" },
        { value: "C", label: "有时有（每周1～2天）" },
        { value: "D", label: "很少有（每月1-3次）" },
        { value: "E", label: "从来没有" }
      ],
      question20Options: [
        { value: "A", label: "有" },
        { value: "B", label: "没有" }
      ],
      question21Options: [
        { value: "A", label: "很喜欢" },
        { value: "B", label: "比较喜欢" },
        { value: "C", label: "一般" },
        { value: "D", label: "不太喜欢" },
        { value: "E", label: "很不喜欢" }
      ],
      question22Options: [
        { value: "A", label: "很满意" },
        { value: "B", label: "比较满意" },
        { value: "C", label: "一般" },
        { value: "D", label: "不太满意" },
        { value: "E", label: "很不满意" }
      ],
      question23Options: [
        { value: "A", label: "经常教" },
        { value: "B", label: "有时教" },
        { value: "C", label: "很少教" },
        { value: "D", label: "从来没有" }
      ],
      question24Options: [
        { value: "A", label: "经常教" },
        { value: "B", label: "有时教" },
        { value: "C", label: "很少教" },
        { value: "D", label: "从来没有" }
      ],
      question25Options: [
        { value: "A", label: "从来没有" },
        { value: "B", label: "每两年1次" },
        { value: "C", label: "每学期1次" },
        { value: "D", label: "每年1次" },
        { value: "E", label: "每学期2次及以上" }
      ],
      question26Options: [
        { value: "A", label: "从来没有" },
        { value: "B", label: "每两年1次" },
        { value: "C", label: "每学期1次" },
        { value: "D", label: "每年1次" },
        { value: "E", label: "每学期2次及以上" }
      ],
      question27Options: [
        { value: "A", label: "从来没有" },
        { value: "B", label: "每两年1次" },
        { value: "C", label: "每学期1次" },
        { value: "D", label: "每年1次" },
        { value: "E", label: "每学期2次及以上" }
      ],
      question28Options: [
        { value: "A", label: "从来没有" },
        { value: "B", label: "每两年1次" },
        { value: "C", label: "每学期1次" },
        { value: "D", label: "每年1次" },
        { value: "E", label: "每学期2次及以上" }
      ],
      question29Options: [
        { value: "A", label: "从来没有" },
        { value: "B", label: "每两年1次" },
        { value: "C", label: "每学期1次" },
        { value: "D", label: "每年1次" },
        { value: "E", label: "每学期2次及以上" }
      ],
      question30Options: [
        { value: "A", label: "从来不做" },
        { value: "B", label: "几天一次" },
        { value: "C", label: "每天1次" },
        { value: "D", label: "每天2次" }
      ],
      question31Options: [
        { value: "A", label: "从来不做" },
        { value: "B", label: "几年1次" },
        { value: "C", label: "每年1次" },
        { value: "D", label: "每年2次" },
        { value: "E", label: "每年3次及以上" }
      ],
      question32Options: [
        { value: "A", label: "未组织" },
        { value: "B", label: "三年以上1次" },
        { value: "C", label: "两年1次" },
        { value: "D", label: "一年1次" },
        { value: "E", label: "一年2次" }
      ],
      question33Options: [
        { value: "A", label: "有" },
        { value: "B", label: "没有" }
      ],
      question34Options: [
        { value: "A", label: "总是提醒" },
        { value: "B", label: "经常提醒" },
        { value: "C", label: "有时提醒" },
        { value: "D", label: "很少提醒" },
        { value: "E", label: "从不提醒" }
      ],
      question35Options: [
        { value: "A", label: "未讲过" },
        { value: "B", label: "讲过" }
      ],
      question36Options: [
        { value: "A", label: "不在场" },
        { value: "B", label: "不经常在场" },
        { value: "C", label: "经常在场" }
      ],
      question37Options: [
        { value: "A", label: "总是提醒" },
        { value: "B", label: "经常提醒" },
        { value: "C", label: "有时提醒" },
        { value: "D", label: "很少提醒" },
        { value: "E", label: "从不提醒" }
      ],
      question38Options: [
        { value: "A", label: "总是提醒" },
        { value: "B", label: "经常提醒" },
        { value: "C", label: "有时提醒" },
        { value: "D", label: "很少提醒" },
        { value: "E", label: "从不提醒" }
      ],
      question39Options: [
        { value: "A", label: "总是提醒" },
        { value: "B", label: "经常提醒" },
        { value: "C", label: "有时提醒" },
        { value: "D", label: "很少提醒" },
        { value: "E", label: "从不提醒" }
      ]
    };
  },
  computed: {
    isFormValid() {
      // 验证1-39
      for (let i = 1; i <= 39; i++) {
        if (!this.formData[`question${i}`]) {
          return false;
        }
      }
      
      // 验证Sections (Psych part)
      if (!this.sections || this.sections.length === 0) return false;
      for (const section of this.sections) {
        for (const item of section.items) {
          if (item.type === 'matrix') {
            for (const q of item.questions) {
              if (!this.formData[q.key]) return false;
            }
          } else {
            const val = this.formData[item.key];
            if (Array.isArray(val)) {
              if (val.length === 0) return false;
            } else {
              if (!val) return false;
            }
          }
        }
      }
      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test12_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  created() {
    this.initSections();
    this.initFormData(); // Init Psych array fields
  },
  mounted() {
    this.checkAuth();
    const cached = localStorage.getItem('test12_data');
    if (cached) {
      try {
        const parsed = JSON.parse(cached);
        this.formData = { ...this.formData, ...parsed };
      } catch (e) {
        console.error('Failed to load cached data', e);
      }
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
    initFormData() {
      // Initialize checkboxes as arrays for Psych part
      this.sections.forEach(section => {
        section.items.forEach(item => {
          if (item.inputType === 'checkbox' && !this.formData[item.key]) {
            this.$set(this.formData, item.key, []);
          }
        });
      });
    },
    handleInput(key) {
      // Trigger save cache by watch
    },
    handleCheckboxChange(key, opt) {
      if (opt.hasInput) {
        const val = this.formData[key];
        if (!val.includes(opt.val)) {
          this.$set(this.formData, key + '_text', '');
        }
      }
    },
    saveCache() {
       // Handled by watch
    },
    initSections() {
      // Mapping: Test13 Q1 (Gender) -> Skip
      // Test13 Q2 -> Q40
      // Offset: 38 (Original Index + 38 = New Index). E.g. Q2 -> 2+38 = 40.
      
      this.sections = [
        {
          title: "（一）基本信息（续）",
          items: [
            // Q1 Gender skipped
            { key: 'question40', label: '40.你是独生子女吗？', inputType: 'radio', options: OPT_YESNO },
            { key: 'question41', label: '41.你爸爸的学历：', inputType: 'radio', options: OPT_EDU },
            { key: 'question42', label: '42.你妈妈的学历：', inputType: 'radio', options: OPT_EDU }
          ]
        },
        {
          title: "（二）生活感受",
          desc: "说明：请花一些时间想一想，你的生活中有哪些重要的人和事。然后认真阅读题目，并从选项中选出一个最符合你实际情况的答案。",
          items: [
            {
              type: 'matrix',
              options: OPT_AGREE_7,
              questions: [
                { key: 'question43', label: '43.我现在的生活与我想象中理想的样子非常接近。' },
                { key: 'question44', label: '44.我的生活条件很好。' },
                { key: 'question45', label: '45.我对自己的生活感到满意。' },
                { key: 'question46', label: '46.到目前为止，我已经得到了我认为生活中最重要的东西。' },
                { key: 'question47', label: '47.如果可以回到过去，我不想改变生活中的任何事情。' }
              ]
            }
          ]
        },
        {
          title: "（三）社会支持",
          desc: "说明：接下来，你将看到一些关于家人、亲友、同学的题目，请根据题目和你自身的符合程度回答。",
          items: [
            {
              type: 'matrix',
              options: OPT_CONFORM_5,
              questions: [
                { key: 'question48', label: '48.大多数同学都很关心我。' },
                { key: 'question49', label: '49.面对两难的选择时，我会主动向他人寻求帮助。' },
                { key: 'question50', label: '50.当有烦恼时，我会主动向家人、亲友倾诉。' },
                { key: 'question51', label: '51.我经常能得到同学、朋友的照顾和支持。' },
                { key: 'question52', label: '52.当遇到困难时，我经常会向家人、亲人寻求帮助。' },
                { key: 'question53', label: '53.我周围有许多关系密切、可以给予我支持和帮助的人。' },
                { key: 'question54', label: '54.在我遇到问题时，同学、朋友会出现在我身旁。' },
                { key: 'question55', label: '55.在困难的时候，我可以依靠家人或亲友。' },
                { key: 'question56', label: '56.我经常从同学、朋友那里获得情感上的帮助和支持。' },
                { key: 'question57', label: '57.我经常能得到家人、亲友的照顾和支持。' },
                { key: 'question58', label: '58.需要时，同学、亲友会借钱给我。' },
                { key: 'question59', label: '59.当遇到麻烦时，我通常会主动寻求别人的帮助。' },
                { key: 'question60', label: '60.当我生病时，总能得到家人、亲友的照顾。' },
                { key: 'question61', label: '61.当有烦恼时，我会主动向同学、朋友倾诉。' },
                { key: 'question62', label: '62.在我遇到问题时，家人、亲友会出现在我身旁。' },
                { key: 'question63', label: '63.我经常从家人、亲友那里获得情感上的帮助和支持。' },
                { key: 'question64', label: '64.当遇到困难时，我经常会向同学、朋友寻求帮助。' },
                { key: 'question65', label: '65.我们班同学之间相互尊重，互相关心。' },
                { key: 'question66', label: '66.我们班师生关系和谐，老师公平对待每位学生。' },
                { key: 'question67', label: '67.我们班学习氛围积极向上，能激励我努力学习。' }
              ]
            }
          ]
        },
        {
          title: "（四）作息与网络",
          items: [
            { key: 'question68', label: '68.开学以来，你早上一般几点起床？', inputType: 'radio', options: OPT_SLEEP_WAKE },
            { key: 'question69', label: '69.开学以来，你晚上一般几点上床休息？', inputType: 'radio', options: OPT_SLEEP_BED },
            { key: 'question70', label: '70.你们学校有没有午休？', inputType: 'radio', options: OPT_HAS_NOT }
          ]
        },
        {
          title: "（五）网络使用情况",
          desc: "说明：请根据你上网的情况来回答以下问题，这里提到的“上网”可以是使用电脑、手机、电话手表、平板等各种方式。",
          items: [
            { key: 'question71', label: '71.请问你平时主要用哪种方式上网？【请选择你使用最多的1~3个选项】', inputType: 'checkbox', options: OPT_NET_WAY },
            { key: 'question72', label: '72.你上网主要使用哪些软件？【请选择你使用最多的1~3个选项】', inputType: 'checkbox', options: OPT_NET_APP },
            { key: 'question73', label: '73.你通常会使用哪个软件辅助学习？', inputType: 'radio', options: OPT_STUDY_APP },
            { key: 'question74', label: '74.你通常会使用哪个人工智能软件？', inputType: 'radio', options: OPT_AI_APP },
            { key: 'question75', label: '75.你们学校是否允许带手机或电话手表进入学校？', inputType: 'radio', options: OPT_PHONE_RULE },
            { key: 'question76', label: '76.我知道贵州省的省会是：', inputType: 'radio', options: OPT_CAPITAL },
            {
              type: 'matrix',
              options: OPT_CONFORM_4,
              questions: [
                { key: 'question77', label: '77.我每天早上醒来，第一件想到的事就是上网。' },
                { key: 'question78', label: '78.没有网络，我的生活就毫无乐趣可言。' },
                { key: 'question79', label: '79.我只要有一段时间没有上网就会情绪低落。' },
                { key: 'question80', label: '80.我只要有一段时间没有上网，就会觉得自已好像错过什么。' },
                { key: 'question81', label: '81.不管再累，上网时总觉得很有精神。' },
                { key: 'question82', label: '82.当我上完网后要去做别的事，却又忍不住再次上网看看。' },
                { key: 'question83', label: '83.我发现自己上网的时间越来越长。' },
                { key: 'question84', label: '84.我每周上网的时间比上个学期增加许多。' },
                { key: 'question85', label: '85.比起以前，我必须花更多时间上网才能感到满足。' },
                { key: 'question86', label: '86.其实我每次都只想上网待一小会儿，但常常超出计划的时长。' },
                { key: 'question87', label: '87.上网对我的身体健康造成负面的影响。' },
                { key: 'question88', label: '88.因为上网的原因，我平常休闲活动的时间减少了。' },
                { key: 'question89', label: '89.上网对我的学业已造成一些负面的影响。' },
                { key: 'question90', label: '90.我发现自已因为上网而减少了和身边朋友的联系。' },
                { key: 'question91', label: '91.我曾因上网而腰酸背痛，或有其他身体不适。' },
                { key: 'question92', label: '92.我曾不止一次因为上网而睡眠不足。' },
                { key: 'question93', label: '93.我常因为上网而睡得更晚，尤其是在假期、周末。' },
                { key: 'question94', label: '94.我曾因为熬夜上网而导致白天没有精神。' },
                { key: 'question95', label: '95.曾不只一次有人告诉我，我花了太多时间在网络上。' }
              ]
            }
          ]
        },
        {
          title: "（六）情绪与压力",
          desc: "说明：在最近2周里，你受到过以下哪些问题的困扰，请仔细回忆每个问题出现了多少天。",
          items: [
            {
              type: 'matrix',
              options: OPT_FREQ_4,
              questions: [
                { key: 'question96', label: '96.感觉紧张、焦虑或烦躁。' },
                { key: 'question97', label: '97.不能停止或控制担忧，总是对某件事情感到担忧。' }
              ]
            }
          ]
        },
        {
          desc: "说明:以下题目描述的是考试期间的感受，请你根据自己的情况回答。",
          items: [
            {
              type: 'matrix',
              options: OPT_HAPPEN_4,
              questions: [
                { key: 'question98', label: '98.在考试中，我感到非常紧张。' },
                { key: 'question99', label: '99.我希望不要被考试弄得如此烦恼。' },
                { key: 'question100', label: '100.每到重要的考试，我都有很强的失败感。' },
                { key: 'question101', label: '101.每到重要的考试，我都感到非常恐慌。' },
                { key: 'question102', label: '102.在考试中，我非常紧张，甚至把知道的内容也忘记了。' }
              ]
            }
          ]
        },
        {
          title: "（七）心理健康教育",
          items: [
            { key: 'question103', label: '103.给你上心理健康课的老师：', inputType: 'radio', options: OPT_TEACHER_TYPE },
            { key: 'question104', label: '104.开学以来你参加过以下哪些心理活动：【可多选】', inputType: 'checkbox', options: OPT_PSY_ACT },
            { key: 'question105', label: '105.开学以来，你有没有上过心理健康课：', inputType: 'radio', options: OPT_PSY_CLASS },
            { key: 'question106', label: '106.当你需要寻求心理上的帮助，你们学校提供的主要途径有：【可多选】', inputType: 'checkbox', options: OPT_HELP_WAY },
            { key: 'question107', label: '107.你是否知道你们学校的心理辅导室在哪里？', inputType: 'radio', options: OPT_KNOW_ROOM }
          ]
        },
        {
          title: "（八）近期感受",
          desc: "说明：下面是一些你可能有过或感觉到的情况和想法，请按照过去1周出现的天数作答。",
          items: [
            {
              type: 'matrix',
              options: OPT_FREQ_4_DEP,
              questions: [
                { key: 'question108', label: '108.我感到消沉。' },
                { key: 'question109', label: '109.我觉得沮丧，就算有家人和朋友帮助也不管用。' },
                { key: 'question110', label: '110.我感到不快乐。' },
                { key: 'question111', label: '111.我提不起劲儿来。' },
                { key: 'question112', label: '112.我生活不愉快。' },
                { key: 'question113', label: '113.我感到悲伤难过。' },
                { key: 'question114', label: '114.本题请选择几乎每天都出现。' },
                { key: 'question115', label: '115.我觉得做每件事都费力。' },
                { key: 'question116', label: '116.我觉得孤独。' },
                { key: 'question117', label: '117.我不能集中精力做事。' }
              ]
            }
          ]
        },
        {
          title: "（九）心理韧性",
          desc: "说明：接下来，你将看到一些句子，请你判断句子里提到的事情在你身上发生过多少次。请你根据过去一个月的情况回答。",
          items: [
            {
              type: 'matrix',
              options: OPT_FREQ_5_RES,
              questions: [
                { key: 'question118', label: '118.在遇到困难时，我能够调整并适应变化。' },
                { key: 'question119', label: '119.不管生活或学习中发生什么，我都能应对。' },
                { key: 'question120', label: '120.遇到难题时，我试着乐观面对。' },
                { key: 'question121', label: '121.经历疾病、伤害或其他困难后，我能够很快恢复。' },
                { key: 'question122', label: '122.遇到失败和挫折，我会更加坚强。' },
                { key: 'question123', label: '123.在压力下，我能够集中精力并清晰思考。' },
                { key: 'question124', label: '124.我不会因为失败而感到沮丧。' },
                { key: 'question125', label: '125.在处理生活中的挑战和困难时，我认为自己是一个坚强的人。' },
                { key: 'question126', label: '126.压力之下，我仍然能集中精力思考问题。' },
                { key: 'question127', label: '127.我能够处理不愉快或痛苦的感觉，例如悲伤、害怕和生气。' }
              ]
            }
          ]
        },
        {
          title: "（十）校园欺凌",
          desc: "说明：接下来，你会看到一些关于欺凌的问题。请根据开学以来的实际情况回答。",
          items: [
            {
              type: 'matrix',
              options: OPT_FREQ_5_BUL,
              questions: [
                { key: 'question128', label: '128.给我起外号、嘲笑我。' },
                { key: 'question129', label: '129.故意孤立我，把我排除在朋友圈子之外，或者完全忽视我。' },
                { key: 'question130', label: '130.打、踢、推，或者恶意对待我。' },
                { key: 'question131', label: '131.散播有关于我的谣言。' },
                { key: 'question132', label: '132.拿走我的钱、抢走我的东西或弄坏我的东西。' },
                { key: 'question133', label: '133.强迫我做一些我不愿做的事情。' },
                { key: 'question134', label: '134.在网上给我发伤害或威胁我的信息。' },
                { key: 'question135', label: '135.在网上散播有关我的谣言。' },
                { key: 'question136', label: '136.冒充我的身份在网上发布我的隐私或虚假信息。' },
                { key: 'question137', label: '137.在网上发表与我有关的恶意评论。' },
                { key: 'question138', label: '138.通过网络向他人发送有关我的谣言。' },
                { key: 'question139', label: '139.冒充我的身份在网上发布他人隐私或攻击他人。' },
                { key: 'question140', label: '140.忽视我在微信群、QQ群等群聊发送的信息。' },
                { key: 'question141', label: '141.在微信、QQ、电话手表等将我拉黑，或不允许我访问他的微信朋友圈、QQ空间等。' },
                { key: 'question142', label: '142.未经我允许，公开我发给他/她的信息、留言、聊天记录、照片等。' },
                { key: 'question143', label: '143.将我踢出微信群、QQ群或其他聊天群。' },
                { key: 'question144', label: '144.盗取或破解我的微信、QQ等账号，拿来做坏事。' },
                { key: 'question145', label: '145.通过网络方式向他人发送我的不雅谣言。' },
                { key: 'question146', label: '146.在网上散播与我有关的不雅谣言。' },
                { key: 'question147', label: '147.在网上发布与我有关的不雅照片或视频。' },
                { key: 'question148', label: '148.公开我的私人照片、视频或其它材料。' },
                { key: 'question149', label: '149.向我发送不雅信息，让我感到反感。' },
                { key: 'question150', label: '150.本题请你选择有时发生。' }
              ]
            },
            { key: 'question151', label: '151.你通常会将被欺负的事情告诉哪些人？【本题可多选】', inputType: 'checkbox', options: OPT_TELL_WHO },
            { key: 'question152', label: '152.当你的同学被欺负时，学校老师、工作人员等成年人会及时制止吗？', inputType: 'radio', options: OPT_STOP_BULLY }
          ]
        },
        {
          title: "（十一）家庭情况",
          items: [
            { key: 'question153', label: '153.你是跟随父母从外地来这里上学的吗？', inputType: 'radio', options: OPT_YESNO },
            { key: 'question154', label: '154.你的父母：', inputType: 'radio', options: OPT_PARENTS_WORK },
            { key: 'question155', label: '155.如果你的父母全部都在外地工作，开学以来，你多久和他们联系一次？', inputType: 'radio', options: OPT_CONTACT_FREQ },
            { key: 'question156', label: '156.父母与你谈论学习相关问题的次数？', inputType: 'radio', options: OPT_TALK_FREQ },
            { key: 'question157', label: '157.你本学期的家长会是谁参加的？', inputType: 'radio', options: OPT_MEETING },
            { key: 'question158', label: '158.你是住校生吗？', inputType: 'radio', options: OPT_YESNO }
          ]
        },
        {
          title: "（十二）学习态度",
          desc: "说明：接下来，你将看到一些关于学习的题目，请根据题目和你自身的符合程度回答。",
          items: [
            {
              type: 'matrix',
              options: OPT_CONFORM_5,
              questions: [
                { key: 'question159', label: '159.我没有学习的动力，经常想要放弃。' },
                { key: 'question160', label: '160.我经常感到自己的学习能力不足。' },
                { key: 'question161', label: '161.我对学习失去了兴趣。' },
                { key: 'question162', label: '162.我经常感到学习没有意义。' }
              ]
            }
          ]
        }
      ];
    },
    // 查找第一个未填写的题目ID
    findFirstErrorField() {
      // 1. 验证1-39题
      for (let i = 1; i <= 39; i++) {
        if (!this.formData[`question${i}`]) {
          return `question${i}`;
        }
      }
      
      // 2. 验证Sections
      if (this.sections && this.sections.length > 0) {
        for (const section of this.sections) {
          for (const item of section.items) {
            if (item.type === 'matrix') {
              for (const q of item.questions) {
                if (!this.formData[q.key]) return q.key;
              }
            } else {
              const val = this.formData[item.key];
              if (Array.isArray(val)) {
                if (val.length === 0) return item.key;
              } else {
                if (!val) return item.key;
              }
            }
          }
        }
      }
      return null;
    },

    async submitForm() {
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
      
      this.isSubmitting = true;
      const dataToSubmit = {
          ...this.formData,
          username: this.username
      };
      
      // Process arrays to strings
      // Test13 array fields were: question33, 34, 66, 68, 113.
      // New keys: 71, 72, 104, 106, 151.
      const arrayFields = ['question71', 'question72', 'question104', 'question106', 'question151'];
      arrayFields.forEach(k => {
        if (Array.isArray(dataToSubmit[k])) {
          dataToSubmit[k] = dataToSubmit[k].join(',');
        }
      });
      
      try {
        await request.post("/test12/submit", dataToSubmit);
        this.$message.success('提交成功');
        localStorage.clear();
        this.$router.push('/');
      } catch (error) {
        console.error(error);
        const msg = error.message || (error.response && error.response.data && error.response.data.msg) || '提交失败';
        this.$message.error(msg);
      } finally {
        this.isSubmitting = false;
      }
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
  font-size: 18px;
  color: #FF4D4D;
  margin-bottom: 20px;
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
  color: #555;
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
  border-left: none;
  padding-left: 0;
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
  border: none;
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

.input-underline {
  border: none;
  border-bottom: 1px solid #999;
  background: transparent;
  outline: none;
  margin-left: 10px;
  padding: 0 5px;
  width: 150px;
  transition: border-bottom-color 0.3s;
}

.input-underline:focus {
  border-bottom-color: #009FCC;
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
  width: auto;
  height: auto;
}

.submit-btn:hover:not(:disabled) {
  background-color: #007ea7;
}

.submit-btn:disabled {
  background: linear-gradient(135deg, #bdc3c7 0%, #95a5a6 100%);
  cursor: not-allowed;
}

.ending {
  text-align: center;
  margin-top: 30px;
  padding: 20px;
  background-color: #f8f9fa;
  border-radius: 8px;
  border-left: 4px solid #009FCC;
  border-top: none;
}

.ending p {
  margin: 0;
  font-size: 14px;
  color: #666;
}
</style>
