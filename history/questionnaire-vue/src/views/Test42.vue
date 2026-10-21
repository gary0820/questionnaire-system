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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-科学（物理）教师</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！感谢您能抽出时间对我们的问卷进行作答。本问卷旨在了解我省科学（物理）教师教育教学状况及其专业发展情况。您的回答没有对错之分，不会对您产生任何不良影响，请按照您的真实想法和实际情况作答。</p>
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
      <h2 class="section-title">第二部分 科学（物理）教师教育教学的基本情况</h2>
      <p class="section-desc">以下是关于科学（物理）教师教育教学的基本情况调查，请根据您的实际情况做出选择。</p>

      <div class="question" id="question7">
        <p class="question-text">1. 您所在班级的九年级科学（物理）周课时数属于以下哪个范围？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 0~3节</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 4~5节</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 6~9节</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 10节及以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">2. 您布置的九年级科学（物理）作业，学生单次完成的平均时长通常为：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 无物理作业</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 15 分钟及以内</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 15～30 分钟（含 30 分钟）</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 30 分钟～1 小时（含 1 小时）</label>
          <label><input type="radio" v-model="formData.question8" value="E"> 1～1.5 小时（含 1.5 小时）</label>
          <label><input type="radio" v-model="formData.question8" value="F"> 1.5～2 小时（含 2 小时）</label>
          <label><input type="radio" v-model="formData.question8" value="G"> 2 小时以上</label>
        </div>
      </div>

      <div class="question" id="question9">
        <p class="question-text">3.【多选】您通常布置的九年级科学（物理）作业类型有：</p>
        <div class="options">
          <label v-for="opt in question9Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question9" :value="opt.value" @change="handleOtherCheck('question9', 'J', 'question9_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'J' && formData.question9.includes('J')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question9_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question10">
        <p class="question-text">4. 您认为科学的本质更接近以下哪种描述？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question10" value="A"> 一系列确定的知识体系</label>
          <label><input type="radio" v-model="formData.question10" value="B"> 基于证据的探究过程</label>
          <label><input type="radio" v-model="formData.question10" value="C"> 对自然现象的解释和预测</label>
          <label><input type="radio" v-model="formData.question10" value="D"> 技术应用的基础</label>
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">5. 在科学（物理）教学中，您最注重培养学生的哪项核心能力？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question11" value="A"> 记忆科学（物理）概念和公式</label>
          <label><input type="radio" v-model="formData.question11" value="B"> 设计和实科学（物理）实验</label>
          <label><input type="radio" v-model="formData.question11" value="C"> 提出问题和解决问题</label>
          <label><input type="radio" v-model="formData.question11" value="D"> 理解科学（物理）与生活的联系</label>
        </div>
      </div>

      <div class="question" id="question12">
        <p class="question-text">6. 您认为学生学习科学（物理）的主要方式应该是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question12" value="A"> 听教师讲解和记笔记</label>
          <label><input type="radio" v-model="formData.question12" value="B"> 阅读教材和完成习题</label>
          <label><input type="radio" v-model="formData.question12" value="C"> 动手操作和自主探究</label>
          <label><input type="radio" v-model="formData.question12" value="D"> 小组讨论和合作学习</label>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">7. 您的科学（物理）课上，学生纪律问题出现的情况？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question13" value="A"> 几乎没有</label>
          <label><input type="radio" v-model="formData.question13" value="B"> 偶尔有</label>
          <label><input type="radio" v-model="formData.question13" value="C"> 经常有</label>
        </div>
      </div>

      <div class="question" id="question14">
        <p class="question-text">8. 您带学生开始科学（物理）学习，通常需要多久进入状态？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question14" value="A"> 1分钟内</label>
          <label><input type="radio" v-model="formData.question14" value="B"> 1-3分钟</label>
          <label><input type="radio" v-model="formData.question14" value="C"> 3 分钟以上</label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">9. 帮助学生专注学习内容或实践操作时，您最常用的办法是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question15" value="A"> 当场提醒</label>
          <label><input type="radio" v-model="formData.question15" value="B"> 调整实验内容</label>
          <label><input type="radio" v-model="formData.question15" value="C"> 课后单独说</label>
        </div>
      </div>

      <div class="question" id="question16">
        <p class="question-text">10. 您会设计没有固定答案、需要学生动手动脑探索的学习任务。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question16" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question16" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question16" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question16" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question17">
        <p class="question-text">11. 您会安排专门时间让学生针对某个科学问题自由地发表看法和进行讨论。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question17" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question17" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question17" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question17" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question18">
        <p class="question-text">12. 您会准备或指导学生查找多种学习资料。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question18" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question18" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question18" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question18" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question19">
        <p class="question-text">13. 您会针对学生的体验和独特感受开展探究性学习，由课内向课外拓展。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question19" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question19" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question19" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question19" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question20">
        <p class="question-text">14. 您经常设计具有开放性、趣味性的问题鼓励学生积极参与课堂上的小组讨论。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question20" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question20" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question20" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question20" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question21">
        <p class="question-text">15. 在学生讨论的过程中，您会观察每个小组的讨论进展，且有时也会参与讨论。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question21" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question21" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question21" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question21" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question22">
        <p class="question-text">16. 您在科学（物理）课堂上使用信息技术的频率是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question22" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question22" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question22" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question22" value="D"> 经常使用</label>
        </div>
      </div>

      <div class="question" id="question23">
        <p class="question-text">17. 您目前可获取的科学（物理）教学信息资源的满意度如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question23" value="A"> 非常满意</label>
          <label><input type="radio" v-model="formData.question23" value="B"> 比较满意</label>
          <label><input type="radio" v-model="formData.question23" value="C"> 不太满意</label>
          <label><input type="radio" v-model="formData.question23" value="D"> 很不满意</label>
        </div>
      </div>
    </div>

    <!-- 第三部分 -->
    <div class="section">
      <h2 class="section-title">第三部分 科学（物理）教师队伍建设的基本情况</h2>
      <p class="section-desc">以下是关于科学（物理）教师队伍建设的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question24">
        <p class="question-text">18. 您的最高学历是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question24" value="A"> 中专以下</label>
          <label><input type="radio" v-model="formData.question24" value="B"> 中专</label>
          <label><input type="radio" v-model="formData.question24" value="C"> 大专</label>
          <label><input type="radio" v-model="formData.question24" value="D"> 本科</label>
          <label><input type="radio" v-model="formData.question24" value="E"> 硕士</label>
          <label><input type="radio" v-model="formData.question24" value="F"> 硕士以上</label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">19. 您认为当前九年级科学（物理）教师数量能否满足日常教学需求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question25" value="A"> 非常充足</label>
          <label><input type="radio" v-model="formData.question25" value="B"> 基本充足</label>
          <label><input type="radio" v-model="formData.question25" value="C"> 一般</label>
          <label><input type="radio" v-model="formData.question25" value="D"> 不足</label>
          <label><input type="radio" v-model="formData.question25" value="E"> 严重不足</label>
        </div>
      </div>

      <div class="question" id="question26">
        <div class="input-group-inline">
          20. 您本学年参加各级各类培训的总学时为：<input type="text" class="underline-input" v-model="formData.question26">
        </div>
      </div>

      <div class="question" id="question27">
        <div class="input-group-inline">
          21. 您本学年参加的科学（物理）教育教学方面培训的总学时为：<input type="text" class="underline-input" v-model="formData.question27">
        </div>
      </div>

      <div class="question" id="question28">
        <p class="question-text">22.【多选】您近两年是否参加过以下级别的培训？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>培训级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(label, index) in trainingLevels" :key="index">
              <td>{{ label }}</td>
              <td><input type="radio" :name="'q28_'+index" v-model="formData['question28_' + (index+1)]" value="A"></td>
              <td><input type="radio" :name="'q28_'+index" v-model="formData['question28_' + (index+1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question29">
        <p class="question-text">23.【多选】您最希望得到的培训内容是什么？</p>
        <div class="options">
          <label v-for="opt in question29Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question29" :value="opt.value" @change="handleOtherCheck('question29', 'J', 'question29_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'J' && formData.question29.includes('J')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question29_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question30">
        <p class="question-text">24.【多选】您认为对教育教学最有帮助的培训形式是什么？</p>
        <div class="options">
          <label v-for="opt in question30Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question30" :value="opt.value" @change="handleOtherCheck('question30', 'I', 'question30_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'I' && formData.question30.includes('I')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question30_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question31">
        <p class="question-text">25.【多选】您认为当前您参加过的培训存在什么问题？</p>
        <div class="options">
          <label v-for="opt in question31Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question31" :value="opt.value" @change="handleOtherCheck('question31', 'P', 'question31_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'P' && formData.question31.includes('P')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question31_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>
    </div>

    <!-- 第四部分 -->
    <div class="section">
      <h2 class="section-title">第四部分 科学（物理）教师教研的基本情况</h2>
      <p class="section-desc">以下是关于科学（物理）教师教研的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" id="question32">
        <p class="question-text">26.【多选】您本学期是否参加过以下级别的教研活动？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th>教研活动级别</th>
              <th>是</th>
              <th>否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(label, index) in researchLevels" :key="index">
              <td>{{ label }}</td>
              <td><input type="radio" :name="'q32_'+index" v-model="formData['question32_' + (index+1)]" value="A"></td>
              <td><input type="radio" :name="'q32_'+index" v-model="formData['question32_' + (index+1)]" value="B"></td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="question" id="question33">
        <p class="question-text">27. 您本学期参加的校级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question33" value="A"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question33" value="B"> 效果一般</label>
          <label><input type="radio" v-model="formData.question33" value="C"> 效果较好</label>
          <label><input type="radio" v-model="formData.question33" value="D"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question34">
        <p class="question-text">28.【多选】您近两年是否参加过以下教研活动形式？</p>
        <div class="options">
          <label v-for="opt in question34Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question34" :value="opt.value">
            {{ opt.label }}
          </label>
        </div>
      </div>

      <div class="question" id="question35">
        <p class="question-text">29.【多选】您认为实际效果较好的教研活动形式是什么？</p>
        <div class="options">
          <label v-for="opt in question34Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question35" :value="opt.value">
            {{ opt.label }}
          </label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">30.【多选】您本学期是否参加过以下教研活动内容？</p>
        <div class="options">
          <label v-for="opt in question36Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question36" :value="opt.value" @change="handleOtherCheck('question36', 'O', 'question36_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'O' && formData.question36.includes('O')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question36_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">31.【多选】您认为对科学（物理）教育教学最有帮助的教研活动内容是什么？</p>
        <div class="options">
          <label v-for="opt in question36Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question37" :value="opt.value" @change="handleOtherCheck('question37', 'O', 'question37_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'O' && formData.question37.includes('O')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question37_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">32.【多选】您认为当前开展的科学（物理）教研活动存在什么问题？</p>
        <div class="options">
          <label v-for="opt in question38Options" :key="opt.value">
            <input type="checkbox" v-model="formData.question38" :value="opt.value" @change="handleOtherCheck('question38', 'L', 'question38_text')">
            {{ opt.label }}
            <input v-if="opt.value === 'L' && formData.question38.includes('L')" 
                   type="text" 
                   class="underline-input" 
                   v-model="formData.question38_text" 
                   @click.stop
                   style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question39">
        <p class="question-text">33. 您学校所在区县是否配备了科学（物理）教研员？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question39" value="A"> 未配备</label>
          <label><input type="radio" v-model="formData.question39" value="B"> 配备，是兼职科学（物理）教研员</label>
          <label><input type="radio" v-model="formData.question39" value="C"> 配备，是专职科学（物理）教研员</label>
          <label><input type="radio" v-model="formData.question39" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question40">
        <p class="question-text">34. 您学校所在区县的科学（物理）教研员（含专职与兼职）是否曾到校指导过科学教学工作？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question40" value="A"> 没有指导过</label>
          <label><input type="radio" v-model="formData.question40" value="B"> 指导过</label>
          <label><input type="radio" v-model="formData.question40" value="C"> 不清楚</label>
        </div>
      </div>
    </div>

    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" :disabled="isSubmitting" :loading="isSubmitting" @click="submitQuestionnaire">提交问卷</el-button>
    </div>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Test42',
  data() {
    return {
      username: localStorage.getItem('username') || 'Guest',
      formData: {
        username: localStorage.getItem('username'),
        question1_1: '', question1_2: '', question1_3: '', question1_4: '',
        question2: '',
        question3: '',
        question4: '',
        question5: '',
        question6_1: '', question6_2: '',
        
        question7: '',
        question8: '',
        question9: [], question9_text: '',
        question10: '',
        question11: '',
        question12: '',
        question13: '',
        question14: '',
        question15: '',
        question16: '',
        question17: '',
        question18: '',
        question19: '',
        question20: '',
        question21: '',
        question22: '',
        question23: '',
        
        question24: '',
        question25: '',
        question26: '',
        question27: '',
        question28_1: '', question28_2: '', question28_3: '', question28_4: '', question28_5: '', question28_6: '',
        question29: [], question29_text: '',
        question30: [], question30_text: '',
        question31: [], question31_text: '',
        
        question32_1: '', question32_2: '', question32_3: '', question32_4: '', question32_5: '',
        question33: '',
        question34: [],
        question35: [],
        question36: [], question36_text: '',
        question37: [], question37_text: '',
        question38: [], question38_text: '',
        question39: '',
        question40: ''
      },
      isSubmitting: false,
      // Options data
      question9Options: [
        { label: 'A. 教材基础练习', value: 'A' },
        { label: 'B. 教辅资料题', value: 'B' },
        { label: 'C. 自编作业单', value: 'C' },
        { label: 'D. 思维导图 、知识梳理', value: 'D' },
        { label: 'E. 物理日记 、反思日志', value: 'E' },
        { label: 'F. 家庭实验 、实践作业', value: 'F' },
        { label: 'G. 科普阅读与写作', value: 'G' },
        { label: 'H. 手抄报、科技制作', value: 'H' },
        { label: 'J. 其他', value: 'J' }
      ],
      trainingLevels: ['国家级', '省级', '地市级', '区县级', '学区/学片区', '校级'],
      question29Options: [
        { label: 'A. 课程标准', value: 'A' },
        { label: 'B. 教材使用', value: 'B' },
        { label: 'C. 科学（物理）或自然相关专业知识与技能', value: 'C' },
        { label: 'D. 教学方法', value: 'D' },
        { label: 'E. 教育教学评价', value: 'E' },
        { label: 'F. 校本资源的开发与利用', value: 'F' },
        { label: 'G. 教育信息技术运用', value: 'G' },
        { label: 'H. 探究教学', value: 'H' },
        { label: 'I. 实验室活动教学', value: 'I' },
        { label: 'J. 其他', value: 'J' }
      ],
      question30Options: [
        { label: 'A. 专题式讲座', value: 'A' },
        { label: 'B. 参与式研讨', value: 'B' },
        { label: 'C. 教学观摩', value: 'C' },
        { label: 'D. 实践培训', value: 'D' },
        { label: 'E. 课例研究', value: 'E' },
        { label: 'F. 网络培训', value: 'F' },
        { label: 'G. 校际交流学习', value: 'G' },
        { label: 'H. 参观考察', value: 'H' },
        { label: 'I. 其他', value: 'I' }
      ],
      question31Options: [
        { label: 'A. 培训次数太少', value: 'A' },
        { label: 'B. 培训次数太多', value: 'B' },
        { label: 'C. 每次培训的时间太短', value: 'C' },
        { label: 'D. 每次培训的时间太长', value: 'D' },
        { label: 'E. 培训形式单一', value: 'E' },
        { label: 'F. 培训偏理论，对实践的指导性较差', value: 'F' },
        { label: 'G. 培训实效性较差', value: 'G' },
        { label: 'H. 培训时间与工作安排冲突', value: 'H' },
        { label: 'I. 培训占用假期时间', value: 'I' },
        { label: 'J. 培训内容陈旧，缺乏前沿知识与信息', value: 'J' },
        { label: 'K. 培训内容过于广泛和综合，针对性不强', value: 'K' },
        { label: 'L. 培训内容与地方教学实际不相符', value: 'L' },
        { label: 'M. 有培训机会，领导不批准', value: 'M' },
        { label: 'N. 学校怕影响教育教学工作，派无关人员参加培训', value: 'N' },
        { label: 'O. 培训者专业能力有限', value: 'O' },
        { label: 'P. 其他问题', value: 'P' }
      ],
      researchLevels: ['省级', '地市级', '区县级', '学区/学片区', '校级'],
      question34Options: [
        { label: 'A. 集体备课', value: 'A' },
        { label: 'B. 观看名师教学录像', value: 'B' },
        { label: 'C. 优秀教师观摩课', value: 'C' },
        { label: 'D. 说课，评课', value: 'D' },
        { label: 'E. 上公开课，示范课', value: 'E' },
        { label: 'F. 主题研讨', value: 'F' },
        { label: 'G. 报告，讲座', value: 'G' },
        { label: 'H. 校级交流', value: 'H' },
        { label: 'I. 网络远程研修', value: 'I' },
        { label: 'J. 同课异构', value: 'J' },
        { label: 'K. 名师工作室', value: 'K' },
        { label: 'L. 赛课', value: 'L' }
      ],
      question36Options: [
        { label: 'A. 学生学习研究', value: 'A' },
        { label: 'B. 教学内容分析', value: 'B' },
        { label: 'C. 课标和教科书解读分析', value: 'C' },
        { label: 'D. 教学方法改进', value: 'D' },
        { label: 'E. 教学活动设计和组织', value: 'E' },
        { label: 'F. 教学问题解决', value: 'F' },
        { label: 'G. 教学进度分析', value: 'G' },
        { label: 'H. 作业设计优化', value: 'H' },
        { label: 'I. 课堂评价', value: 'I' },
        { label: 'J. 考试命题', value: 'J' },
        { label: 'K. 考试分析', value: 'K' },
        { label: 'L. 研讨课打磨', value: 'L' },
        { label: 'M. 教学资源的拓展与应用', value: 'M' },
        { label: 'N. 家庭教育指导', value: 'N' },
        { label: 'O. 其他', value: 'O' }
      ],
      question38Options: [
        { label: 'A. 教研时间太短', value: 'A' },
        { label: 'B. 教研次数太少', value: 'B' },
        { label: 'C. 教研时间不固定', value: 'C' },
        { label: 'D. 缺乏整体教学规划', value: 'D' },
        { label: 'E. 教研深度不足', value: 'E' },
        { label: 'F. 对教学的指导性差', value: 'F' },
        { label: 'G. 缺乏专业指导和优秀课例', value: 'G' },
        { label: 'H. 流于形式', value: 'H' },
        { label: 'I. 教师人数太少，难以开展教研活动', value: 'I' },
        { label: 'J. 不同级别教研活动内容重复', value: 'J' },
        { label: 'K. 参与校级以上教研机会少', value: 'K' },
        { label: 'L. 其他问题', value: 'L' }
      ]
    }
  },
  created() {
    // Load cached data
    const cachedData = localStorage.getItem('test42_form_data');
    if (cachedData) {
      try {
        const parsedData = JSON.parse(cachedData);
        // Ensure username is consistent with current login
        parsedData.username = this.formData.username;
        this.formData = { ...this.formData, ...parsedData };
      } catch (e) {
        console.error('Failed to load cached data', e);
      }
    }
  },
  computed: {
    isFormComplete() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      // Part 1
      if (isEmpty(fd.question1_1) || isEmpty(fd.question1_2) || isEmpty(fd.question1_3) || isEmpty(fd.question1_4)) return false;
      if (isEmpty(fd.question2) || isEmpty(fd.question3) || isEmpty(fd.question4) || isEmpty(fd.question5)) return false;
      if (isEmpty(fd.question6_1) || isEmpty(fd.question6_2)) return false;

      // Part 2
      if (isEmpty(fd.question7) || isEmpty(fd.question8) || isArrEmpty(fd.question9)) return false;
      if (isEmpty(fd.question10) || isEmpty(fd.question11) || isEmpty(fd.question12)) return false;
      if (isEmpty(fd.question13) || isEmpty(fd.question14) || isEmpty(fd.question15)) return false;
      if (isEmpty(fd.question16) || isEmpty(fd.question17) || isEmpty(fd.question18) || isEmpty(fd.question19)) return false;
      if (isEmpty(fd.question20) || isEmpty(fd.question21) || isEmpty(fd.question22) || isEmpty(fd.question23)) return false;

      // Part 3
      if (isEmpty(fd.question24) || isEmpty(fd.question25) || isEmpty(fd.question26) || isEmpty(fd.question27)) return false;
      
      // Q28
      for (let i = 1; i <= 6; i++) {
        if (isEmpty(fd[`question28_${i}`])) return false;
      }

      if (isArrEmpty(fd.question29) || isArrEmpty(fd.question30) || isArrEmpty(fd.question31)) return false;

      // Part 4
      // Q32
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question32_${i}`])) return false;
      }

      if (isEmpty(fd.question33)) return false;
      if (isArrEmpty(fd.question34) || isArrEmpty(fd.question35)) return false;
      if (isArrEmpty(fd.question36) || isArrEmpty(fd.question37) || isArrEmpty(fd.question38)) return false;
      if (isEmpty(fd.question39) || isEmpty(fd.question40)) return false;

      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test42_form_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  methods: {
    handleOtherCheck(field, otherValue, textField) {
      if (!this.formData[field].includes(otherValue)) {
        this.formData[textField] = '';
      }
    },
    handleLogout() {
      // Clear all local storage except the form data for this session if needed, 
      // but usually logout clears everything. 
      // If we want to keep the draft, we might not want to clear everything, 
      // but the requirement implies "logout" -> clear.
      // However, for safety, let's just clear user info or everything as before.
      localStorage.clear();
      this.$router.push('/');
    },
    validateForm() {
      const fd = this.formData;
      const errors = [];

      // Helper to check if empty
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      // Part 1: Basic Info
      if (isEmpty(fd.question1_1)) errors.push('1. 姓名');
      if (isEmpty(fd.question1_2)) errors.push('1. 学校');
      if (isEmpty(fd.question1_3)) errors.push('1. 任教年级');
      if (isEmpty(fd.question1_4)) errors.push('1. 班级');
      if (isEmpty(fd.question2)) errors.push('2. 性别');
      if (isEmpty(fd.question3)) errors.push('3. 教龄');
      if (isEmpty(fd.question4)) errors.push('4. 职称');
      if (isEmpty(fd.question5)) errors.push('5. 在学校的身份');
      if (isEmpty(fd.question6_1)) errors.push('6. 所学专业');
      if (isEmpty(fd.question6_2)) errors.push('6. 目前任教学科');

      // Part 2: Teaching Situation
      if (isEmpty(fd.question7)) errors.push('7. 周课时数');
      if (isEmpty(fd.question8)) errors.push('8. 作业时长');
      if (isArrEmpty(fd.question9)) errors.push('9. 作业类型');
      if (isEmpty(fd.question10)) errors.push('10. 科学本质');
      if (isEmpty(fd.question11)) errors.push('11. 核心能力');
      if (isEmpty(fd.question12)) errors.push('12. 学习方式');
      if (isEmpty(fd.question13)) errors.push('13. 纪律问题');
      if (isEmpty(fd.question14)) errors.push('14. 进入状态时间');
      if (isEmpty(fd.question15)) errors.push('15. 专注办法');
      if (isEmpty(fd.question16)) errors.push('16. 探索任务');
      if (isEmpty(fd.question17)) errors.push('17. 自由讨论');
      if (isEmpty(fd.question18)) errors.push('18. 查找资料');
      if (isEmpty(fd.question19)) errors.push('19. 探究性学习');
      if (isEmpty(fd.question20)) errors.push('20. 小组讨论');
      if (isEmpty(fd.question21)) errors.push('21. 参与讨论');
      if (isEmpty(fd.question22)) errors.push('22. 信息技术');
      if (isEmpty(fd.question23)) errors.push('23. 资源满意度');

      // Part 3: Teacher Team
      if (isEmpty(fd.question24)) errors.push('24. 学历');
      if (isEmpty(fd.question25)) errors.push('25. 教师数量');
      if (isEmpty(fd.question26)) errors.push('26. 培训总学时');
      if (isEmpty(fd.question27)) errors.push('27. 物理培训学时');
      
      // Question 28 (Matrix)
      for (let i = 1; i <= 6; i++) {
        if (isEmpty(fd[`question28_${i}`])) {
          errors.push(`28. 培训级别 (第${i}行)`);
          break; // only report once for the table
        }
      }

      if (isArrEmpty(fd.question29)) errors.push('29. 希望的培训内容');
      if (isArrEmpty(fd.question30)) errors.push('30. 培训形式');
      if (isArrEmpty(fd.question31)) errors.push('31. 培训问题');

      // Part 4: Research
      // Question 32 (Matrix)
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question32_${i}`])) {
          errors.push(`32. 教研活动级别 (第${i}行)`);
          break;
        }
      }

      if (isEmpty(fd.question33)) errors.push('33. 教研效果');
      if (isArrEmpty(fd.question34)) errors.push('34. 参加的教研形式');
      if (isArrEmpty(fd.question35)) errors.push('35. 效果较好的教研形式');
      if (isArrEmpty(fd.question36)) errors.push('36. 参加的教研内容');
      if (isArrEmpty(fd.question37)) errors.push('37. 有帮助的教研内容');
      if (isArrEmpty(fd.question38)) errors.push('38. 教研问题');
      if (isEmpty(fd.question39)) errors.push('39. 教研员配备');
      if (isEmpty(fd.question40)) errors.push('40. 教研员指导');

      if (errors.length > 0) {
        this.$message.error('请完成所有题目后再提交');
        return false;
      }
      return true;
    },
    findFirstErrorField() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      // Part 1
      if (isEmpty(fd.question1_1) || isEmpty(fd.question1_2) || isEmpty(fd.question1_3) || isEmpty(fd.question1_4)) return 'question1';
      if (isEmpty(fd.question2)) return 'question2';
      if (isEmpty(fd.question3)) return 'question3';
      if (isEmpty(fd.question4)) return 'question4';
      if (isEmpty(fd.question5)) return 'question5';
      if (isEmpty(fd.question6_1) || isEmpty(fd.question6_2)) return 'question6';

      // Part 2
      for (let i = 7; i <= 23; i++) {
        const key = `question${i}`;
        if (Array.isArray(fd[key])) {
          if (isArrEmpty(fd[key])) return key;
          if (key === 'question9' && fd.question9.includes('J') && isEmpty(fd.question9_text)) return key;
        } else {
           if (isEmpty(fd[key])) return key;
        }
      }

      // Part 3
      if (isEmpty(fd.question24)) return 'question24';
      if (isEmpty(fd.question25)) return 'question25';
      if (isEmpty(fd.question26)) return 'question26';
      if (isEmpty(fd.question27)) return 'question27';
      
      for (let i = 1; i <= 6; i++) {
        if (isEmpty(fd[`question28_${i}`])) return 'question28';
      }

      if (isArrEmpty(fd.question29)) return 'question29';
      if (fd.question29.includes('J') && isEmpty(fd.question29_text)) return 'question29';
      
      if (isArrEmpty(fd.question30)) return 'question30';
      if (fd.question30.includes('I') && isEmpty(fd.question30_text)) return 'question30';

      if (isArrEmpty(fd.question31)) return 'question31';
      if (fd.question31.includes('P') && isEmpty(fd.question31_text)) return 'question31';

      // Part 4
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question32_${i}`])) return 'question32';
      }

      if (isEmpty(fd.question33)) return 'question33';
      if (isArrEmpty(fd.question34)) return 'question34';
      if (isArrEmpty(fd.question35)) return 'question35';

      if (isArrEmpty(fd.question36)) return 'question36';
      if (fd.question36.includes('O') && isEmpty(fd.question36_text)) return 'question36';

      if (isArrEmpty(fd.question37)) return 'question37';
      if (fd.question37.includes('O') && isEmpty(fd.question37_text)) return 'question37';

      if (isArrEmpty(fd.question38)) return 'question38';
      if (fd.question38.includes('L') && isEmpty(fd.question38_text)) return 'question38';

      if (isEmpty(fd.question39)) return 'question39';
      if (isEmpty(fd.question40)) return 'question40';

      return null;
    },
    submitQuestionnaire() {
      if (!this.validateForm()) {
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
      // Prepare data - convert arrays to strings
      const submitData = { ...this.formData };
      
      // Helper to join array fields
      const arrayFields = [
        'question9', 'question29', 'question30', 'question31',
        'question34', 'question35', 'question36', 'question37', 'question38'
      ];
      
      arrayFields.forEach(field => {
        if (Array.isArray(submitData[field])) {
          submitData[field] = submitData[field].join(',');
        }
      });

      request.post('/test42/submit', submitData)
        .then(res => {
          if (res.code === 200) {
            this.$message.success('提交成功');
            // Remove the specific form data cache
            localStorage.removeItem('test42_form_data');
            // Clear all local storage if that's the intention (logout behavior), 
            // but usually we just clear the form data or keep user login.
            // The original code had localStorage.clear(), which logs the user out.
            // I will keep localStorage.clear() if that was the original intent for "Test" views which seem to be one-off.
            // But usually we just want to clear the form.
            // Let's stick to the original behavior + ensure our key is gone.
            localStorage.clear();
            // Optional: redirect or clear form
            this.$router.push('/');
          } else {
            this.$message.error(res.message || '提交失败');
          }
        })
        .catch(err => {
          console.error(err);
          this.$message.error('提交出错，请检查网络');
        })
        .finally(() => {
          this.isSubmitting = false;
        });
    }
  }
}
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
  font-size: 20px;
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

.completion-hint {
  color: #f56c6c;
  font-size: 14px;
  margin-top: 10px;
}
</style>
