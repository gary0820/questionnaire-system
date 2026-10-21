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
      <h1 class="title">贵州省2025年义务教育质量监测校长问卷-中学学段</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的校长：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！欢迎您参加本次问卷调查。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;本次调查的目的是了解贵校当前义务教育质量优质均衡创建过程中与学生学业发展相关的学校管理现状。您的回答没有对错之分，请按照您的真实想法和实际情况作答。问卷包含选择题和填空题两类题型。</p>
      </div>
    </div>

    <!-- 第一部分 学校背景信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 学校背景信息</h2>
      
      <div class="question" id="question1">
        <p class="question-text">
          1. 您的学校是 
          <input type="text" class="inline-input" v-model="formData.question1" style="width: 200px; text-align: left;">
        </p>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 您的身份是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question2" value="A"><span class="option-label">校长</span></label>
          <label><input type="radio" v-model="formData.question2" value="B"><span class="option-label">副校长</span></label>
        </div>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 您的性别是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question3" value="A"><span class="option-label">男</span></label>
          <label><input type="radio" v-model="formData.question3" value="B"><span class="option-label">女</span></label>
        </div>
      </div>

      <div class="question" id="question4">
        <p class="question-text">
          4. 您在本校任职的时长有 
          <input type="text" class="inline-input" v-model="formData.question4"> 
          年。
        </p>
      </div>

      <div class="question" id="question5">
        <p class="question-text">5. 您的最高学历是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question5" value="A"><span class="option-label">中专以下</span></label>
          <label><input type="radio" v-model="formData.question5" value="B"><span class="option-label">中专</span></label>
          <label><input type="radio" v-model="formData.question5" value="C"><span class="option-label">大专</span></label>
          <label><input type="radio" v-model="formData.question5" value="D"><span class="option-label">本科</span></label>
          <label><input type="radio" v-model="formData.question5" value="E"><span class="option-label">硕士及以上</span></label>
        </div>
      </div>

      <div class="question" id="question6">
        <p class="question-text">
          6. 您学校这一学年在校人数有 
          <input type="text" class="inline-input" v-model="formData.question6_1"> 
          人，其中男生 
          <input type="text" class="inline-input" v-model="formData.question6_2"> 
          人，女生 
          <input type="text" class="inline-input" v-model="formData.question6_3"> 
          人。
        </p>
      </div>

      <div class="question" id="question7">
        <p class="question-text">7. 您学校是否存在超过班级学生数（小学45人，初中50人）的班级。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"><span class="option-label">完全没有</span></label>
          <label><input type="radio" v-model="formData.question7" value="B"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question7" value="C"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question7" value="D"><span class="option-label">很多</span></label>
        </div>
      </div>
    </div>

    <!-- 第二部分 学校师资队伍 -->
    <div class="section">
      <h2 class="section-title">第二部分 学校师资队伍</h2>

      <div class="question" id="question8">
        <p class="question-text">
          8. 您学校的专任教师总数有 
          <input type="text" class="inline-input" v-model="formData.question8_1"> 
          人，其中数学专任教师有 
          <input type="text" class="inline-input" v-model="formData.question8_2"> 
          人，科学（物理）专任教师有 
          <input type="text" class="inline-input" v-model="formData.question8_3"> 
          人。
        </p>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 您学校的数学学科教师数量是否能够满足教学需求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"><span class="option-label">严重不足</span></label>
          <label><input type="radio" v-model="formData.question9" value="B"><span class="option-label">不太满足</span></label>
          <label><input type="radio" v-model="formData.question9" value="C"><span class="option-label">基本满足</span></label>
          <label><input type="radio" v-model="formData.question9" value="D"><span class="option-label">完全满足</span></label>
        </div>
      </div>

      <div class="question" id="question10">
        <p class="question-text">10. 您学校的科学（物理）学科教师数量是否能够满足教学需求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question10" value="A"><span class="option-label">严重不足</span></label>
          <label><input type="radio" v-model="formData.question10" value="B"><span class="option-label">不太满足</span></label>
          <label><input type="radio" v-model="formData.question10" value="C"><span class="option-label">基本满足</span></label>
          <label><input type="radio" v-model="formData.question10" value="D"><span class="option-label">完全满足</span></label>
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 您学校的教师学历结构是：</p>
        <div style="display:flex; flex-direction:column; gap:10px;">
          <div>中专以下 <input type="text" class="inline-input" v-model="formData.question11_1"> 人</div>
          <div>中专 <input type="text" class="inline-input" v-model="formData.question11_2"> 人</div>
          <div>大专 <input type="text" class="inline-input" v-model="formData.question11_3"> 人</div>
          <div>本科 <input type="text" class="inline-input" v-model="formData.question11_4"> 人</div>
          <div>硕士及以上 <input type="text" class="inline-input" v-model="formData.question11_5"> 人</div>
        </div>
      </div>

      <div class="question" id="question12">
        <p class="question-text">12. 您学校的职称结构是：</p>
        <div style="display:flex; flex-direction:column; gap:10px;">
          <div>骨干教师 <input type="text" class="inline-input" v-model="formData.question12_1"> 人</div>
          <div>正高级教师 <input type="text" class="inline-input" v-model="formData.question12_2"> 人</div>
          <div>高级职称教师 <input type="text" class="inline-input" v-model="formData.question12_3"> 人</div>
          <div>中级职称教师 <input type="text" class="inline-input" v-model="formData.question12_4"> 人</div>
          <div>初级职称教师 <input type="text" class="inline-input" v-model="formData.question12_5"> 人</div>
          <div>未评定职称等级教师 <input type="text" class="inline-input" v-model="formData.question12_6"> 人</div>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">13. 您学校教师近三年所承担的课题类型及项数：</p>
        <div style="display:flex; flex-direction:column; gap:10px;">
          <div>国家级课题 <input type="text" class="inline-input" v-model="formData.question13_1"> 项</div>
          <div>省级课题 <input type="text" class="inline-input" v-model="formData.question13_2"> 项</div>
          <div>市（州）级课题 <input type="text" class="inline-input" v-model="formData.question13_3"> 项</div>
          <div>区（县）课题 <input type="text" class="inline-input" v-model="formData.question13_4"> 项</div>
          <div>校级课题 <input type="text" class="inline-input" v-model="formData.question13_5"> 项</div>
        </div>
      </div>

      <div class="question" id="question14">
        <p class="question-text">14. 您学校是否要求教师定期撰写教育教学论文或教学反思?</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question14" value="A"><span class="option-label">是</span></label>
          <label><input type="radio" v-model="formData.question14" value="B"><span class="option-label">否</span></label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">
          15. 您学校教师近三年撰写的教育教学论文有 
          <input type="text" class="inline-input" v-model="formData.question15_1"> 
          篇，其中已经在学术期刊上发表的论文有 
          <input type="text" class="inline-input" v-model="formData.question15_2"> 
          篇。
        </p>
      </div>
    </div>

    <!-- 第三部分 教学资源配备 -->
    <div class="section">
      <h2 class="section-title">第三部分 教学资源配备</h2>

      <div class="question" id="question16">
        <p class="question-text">16. 您学校是否配备了科学（物理）实验室？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question16" value="A"><span class="option-label">是</span></label>
          <label><input type="radio" v-model="formData.question16" value="B"><span class="option-label">否</span></label>
        </div>
      </div>

      <div class="question" id="question17">
        <p class="question-text">17. 您学校是否配备了科学（物理）实验仪器设备？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question17" value="A"><span class="option-label">是</span></label>
          <label><input type="radio" v-model="formData.question17" value="B"><span class="option-label">否</span></label>
        </div>
      </div>

      <div class="question" id="question18">
        <p class="question-text">18. 您学校的科学（物理）实验仪器能够满足教学需求吗？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question18" value="A"><span class="option-label">严重不足</span></label>
          <label><input type="radio" v-model="formData.question18" value="B"><span class="option-label">不太满足</span></label>
          <label><input type="radio" v-model="formData.question18" value="C"><span class="option-label">基本满足</span></label>
          <label><input type="radio" v-model="formData.question18" value="D"><span class="option-label">完全满足</span></label>
        </div>
      </div>

      <div class="question" id="question19">
        <p class="question-text">
          19. 您学校的网络多媒体教室数量为 
          <input type="text" class="inline-input" v-model="formData.question19"> 
          间。
        </p>
      </div>

      <div class="question" id="question20">
        <p class="question-text">20. 您学校的网络多媒体教室能够满足教学需求吗？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question20" value="A"><span class="option-label">严重不足</span></label>
          <label><input type="radio" v-model="formData.question20" value="B"><span class="option-label">不太满足</span></label>
          <label><input type="radio" v-model="formData.question20" value="C"><span class="option-label">基本满足</span></label>
          <label><input type="radio" v-model="formData.question20" value="D"><span class="option-label">完全满足</span></label>
        </div>
      </div>

      <div class="question" id="question21">
        <p class="question-text">
          21. 您学校是否有图书室或图书阅览室，藏书量册数为 
          <input type="text" class="inline-input" v-model="formData.question21"> 
          本。（无藏书数填0）
        </p>
      </div>

      <div class="question" id="question22">
        <p class="question-text">22. 您学校是否购买了数字图书馆资源？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question22" value="A"><span class="option-label">没有配备</span></label>
          <label><input type="radio" v-model="formData.question22" value="B"><span class="option-label">配备不能满足教学需求</span></label>
          <label><input type="radio" v-model="formData.question22" value="C"><span class="option-label">配备能够满足教学需求</span></label>
        </div>
      </div>

      <div class="question" id="question23">
        <p class="question-text">23. 您学校是否为教师开展教学提供了电子化教材？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question23" value="A"><span class="option-label">没有配备</span></label>
          <label><input type="radio" v-model="formData.question23" value="B"><span class="option-label">配备不能满足教学需求</span></label>
          <label><input type="radio" v-model="formData.question23" value="C"><span class="option-label">配备能够满足教学需求</span></label>
        </div>
      </div>

      <div class="question" id="question24">
        <p class="question-text">24. 您学校是否为教师开展教学提供了教育专网的学习资源？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question24" value="A"><span class="option-label">没有配备</span></label>
          <label><input type="radio" v-model="formData.question24" value="B"><span class="option-label">配备不能满足教学需求</span></label>
          <label><input type="radio" v-model="formData.question24" value="C"><span class="option-label">配备能够满足教学需求</span></label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 您学校是否配备了智慧教室？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question25" value="A"><span class="option-label">没有配备</span></label>
          <label><input type="radio" v-model="formData.question25" value="B"><span class="option-label">配备不能满足教学需求</span></label>
          <label><input type="radio" v-model="formData.question25" value="C"><span class="option-label">配备能够满足教学需求</span></label>
        </div>
      </div>
    </div>

    <!-- 第四部分 教育教学管理状况 -->
    <div class="section">
      <h2 class="section-title">第四部分 教育教学管理状况</h2>

      <div class="question" id="question26">
        <p class="question-text">26. 您学校制定了以下与数学学科相关的、完备的教育发展规划。</p>
        <div class="table-container">
          <table class="matrix-table">
            <thead>
              <tr>
                <th>教育发展规划类型</th>
                <th>完全符合</th>
                <th>基本符合</th>
                <th>不确定</th>
                <th>不太符合</th>
                <th>完全不符合</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>数学学习评价</td>
                <td><input type="radio" v-model="formData.question26_1" value="A"></td>
                <td><input type="radio" v-model="formData.question26_1" value="B"></td>
                <td><input type="radio" v-model="formData.question26_1" value="C"></td>
                <td><input type="radio" v-model="formData.question26_1" value="D"></td>
                <td><input type="radio" v-model="formData.question26_1" value="E"></td>
              </tr>
              <tr>
                <td>数学教学评价</td>
                <td><input type="radio" v-model="formData.question26_2" value="A"></td>
                <td><input type="radio" v-model="formData.question26_2" value="B"></td>
                <td><input type="radio" v-model="formData.question26_2" value="C"></td>
                <td><input type="radio" v-model="formData.question26_2" value="D"></td>
                <td><input type="radio" v-model="formData.question26_2" value="E"></td>
              </tr>
              <tr>
                <td>数学活动支持</td>
                <td><input type="radio" v-model="formData.question26_3" value="A"></td>
                <td><input type="radio" v-model="formData.question26_3" value="B"></td>
                <td><input type="radio" v-model="formData.question26_3" value="C"></td>
                <td><input type="radio" v-model="formData.question26_3" value="D"></td>
                <td><input type="radio" v-model="formData.question26_3" value="E"></td>
              </tr>
              <tr>
                <td>数学教师培养与发展</td>
                <td><input type="radio" v-model="formData.question26_4" value="A"></td>
                <td><input type="radio" v-model="formData.question26_4" value="B"></td>
                <td><input type="radio" v-model="formData.question26_4" value="C"></td>
                <td><input type="radio" v-model="formData.question26_4" value="D"></td>
                <td><input type="radio" v-model="formData.question26_4" value="E"></td>
              </tr>
              <tr>
                <td>数学课堂质量与提升</td>
                <td><input type="radio" v-model="formData.question26_5" value="A"></td>
                <td><input type="radio" v-model="formData.question26_5" value="B"></td>
                <td><input type="radio" v-model="formData.question26_5" value="C"></td>
                <td><input type="radio" v-model="formData.question26_5" value="D"></td>
                <td><input type="radio" v-model="formData.question26_5" value="E"></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="question" id="question27">
        <p class="question-text">27. 您学校是否制定了以下与科学（物理）学科相关的、完备的教育发展规划？</p>
        <div class="table-container">
          <table class="matrix-table">
            <thead>
              <tr>
                <th>教育发展规划类型</th>
                <th>完全符合</th>
                <th>基本符合</th>
                <th>不确定</th>
                <th>不太符合</th>
                <th>完全不符合</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td>科学（物理）学习评价</td>
                <td><input type="radio" v-model="formData.question27_1" value="A"></td>
                <td><input type="radio" v-model="formData.question27_1" value="B"></td>
                <td><input type="radio" v-model="formData.question27_1" value="C"></td>
                <td><input type="radio" v-model="formData.question27_1" value="D"></td>
                <td><input type="radio" v-model="formData.question27_1" value="E"></td>
              </tr>
              <tr>
                <td>科学（物理）教学评价</td>
                <td><input type="radio" v-model="formData.question27_2" value="A"></td>
                <td><input type="radio" v-model="formData.question27_2" value="B"></td>
                <td><input type="radio" v-model="formData.question27_2" value="C"></td>
                <td><input type="radio" v-model="formData.question27_2" value="D"></td>
                <td><input type="radio" v-model="formData.question27_2" value="E"></td>
              </tr>
              <tr>
                <td>科学（物理）学科相关活动支持</td>
                <td><input type="radio" v-model="formData.question27_3" value="A"></td>
                <td><input type="radio" v-model="formData.question27_3" value="B"></td>
                <td><input type="radio" v-model="formData.question27_3" value="C"></td>
                <td><input type="radio" v-model="formData.question27_3" value="D"></td>
                <td><input type="radio" v-model="formData.question27_3" value="E"></td>
              </tr>
              <tr>
                <td>科学（物理）教师培养与发展</td>
                <td><input type="radio" v-model="formData.question27_4" value="A"></td>
                <td><input type="radio" v-model="formData.question27_4" value="B"></td>
                <td><input type="radio" v-model="formData.question27_4" value="C"></td>
                <td><input type="radio" v-model="formData.question27_4" value="D"></td>
                <td><input type="radio" v-model="formData.question27_4" value="E"></td>
              </tr>
              <tr>
                <td>科学（物理）课堂质量与提升</td>
                <td><input type="radio" v-model="formData.question27_5" value="A"></td>
                <td><input type="radio" v-model="formData.question27_5" value="B"></td>
                <td><input type="radio" v-model="formData.question27_5" value="C"></td>
                <td><input type="radio" v-model="formData.question27_5" value="D"></td>
                <td><input type="radio" v-model="formData.question27_5" value="E"></td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <div class="question" id="question28">
        <p class="question-text">28.【多选】您学校本学年是否为数学教师集体备课提供以下支持？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question28" value="A"><span class="option-label">邀请教研员参加集体备课</span></label>
          <label><input type="checkbox" v-model="formData.question28" value="B"><span class="option-label">对集体备课贡献较大的教师给予奖励</span></label>
          <label><input type="checkbox" v-model="formData.question28" value="C"><span class="option-label">利用集体备课成果评估教研组工作绩效</span></label>
          <label><input type="checkbox" v-model="formData.question28" value="D"><span class="option-label">利用网络平台建设学校优质教学资源库</span></label>
          <label><input type="checkbox" v-model="formData.question28" value="E" @change="handleOtherChange('question28', 'question28_text', 'E')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question28_text" style="text-align: left; width: 200px;" v-if="formData.question28.includes('E')"></label>
        </div>
      </div>

      <div class="question" id="question29">
        <p class="question-text">29.【多选】您学校本学年是否为科学（物理）教师集体备课提供以下支持？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question29" value="A"><span class="option-label">邀请教研员参加集体备课</span></label>
          <label><input type="checkbox" v-model="formData.question29" value="B"><span class="option-label">对集体备课贡献较大的教师给予奖励</span></label>
          <label><input type="checkbox" v-model="formData.question29" value="C"><span class="option-label">利用集体备课成果评估教研组工作绩效</span></label>
          <label><input type="checkbox" v-model="formData.question29" value="D"><span class="option-label">利用网络平台建设学校优质教学资源库</span></label>
          <label><input type="checkbox" v-model="formData.question29" value="E" @change="handleOtherChange('question29', 'question29_text', 'E')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question29_text" style="text-align: left; width: 200px;" v-if="formData.question29.includes('E')"></label>
        </div>
      </div>

      <div class="question" id="question30">
        <p class="question-text">30.【多选】您学校是否建立了以下数学教研制度？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question30" value="A"><span class="option-label">教研组和备课组工作管理制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="B"><span class="option-label">教师自我评价语自我专业反思制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="C"><span class="option-label">教研成果与过程交流制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="D"><span class="option-label">教师间的同伴互助帮扶制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="E"><span class="option-label">骨干教师和学科带头人和校外专业人员引领制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="F"><span class="option-label">学校教研课题规划及管理制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="G"><span class="option-label">集体备课制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="H"><span class="option-label">监督反馈制度</span></label>
          <label><input type="checkbox" v-model="formData.question30" value="I" @change="handleOtherChange('question30', 'question30_text', 'I')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question30_text" style="text-align: left; width: 200px;" v-if="formData.question30.includes('I')"></label>
        </div>
      </div>

      <div class="question" id="question31">
        <p class="question-text">31.【多选】您学校是否建立了以下科学（物理）教研制度？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question31" value="A"><span class="option-label">教研组和备课组工作管理制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="B"><span class="option-label">教师自我评价语自我专业反思制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="C"><span class="option-label">教研成果与过程交流制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="D"><span class="option-label">教师间的同伴互助帮扶制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="E"><span class="option-label">骨干教师和学科带头人和校外专业人员引领制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="F"><span class="option-label">学校教研课题规划及管理制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="G"><span class="option-label">集体备课制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="H"><span class="option-label">监督反馈制度</span></label>
          <label><input type="checkbox" v-model="formData.question31" value="I" @change="handleOtherChange('question31', 'question31_text', 'I')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question31_text" style="text-align: left; width: 200px;" v-if="formData.question31.includes('I')"></label>
        </div>
      </div>

      <div class="question" id="question32">
        <p class="question-text">32.【多选】您学校是否为数学教师开展教研活动提供了以下支持？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question32" value="A"><span class="option-label">拨付教研专用经费</span></label>
          <label><input type="checkbox" v-model="formData.question32" value="B"><span class="option-label">提供教研有关的专业培训</span></label>
          <label><input type="checkbox" v-model="formData.question32" value="C"><span class="option-label">利用教研成果评估教研组工作绩效</span></label>
          <label><input type="checkbox" v-model="formData.question32" value="D"><span class="option-label">学校层面组织大型的教研汇报活动</span></label>
          <label><input type="checkbox" v-model="formData.question32" value="E" @change="handleOtherChange('question32', 'question32_text', 'E')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question32_text" style="text-align: left; width: 200px;" v-if="formData.question32.includes('E')"></label>
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33.【多选】您学校是否为科学（物理）教师开展教研活动提供了以下支持？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question33" value="A"><span class="option-label">拨付教研专用经费</span></label>
          <label><input type="checkbox" v-model="formData.question33" value="B"><span class="option-label">提供教研有关的专业培训</span></label>
          <label><input type="checkbox" v-model="formData.question33" value="C"><span class="option-label">利用教研成果评估教研组工作绩效</span></label>
          <label><input type="checkbox" v-model="formData.question33" value="D"><span class="option-label">学校层面组织大型的教研汇报活动</span></label>
          <label><input type="checkbox" v-model="formData.question33" value="E" @change="handleOtherChange('question33', 'question33_text', 'E')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question33_text" style="text-align: left; width: 200px;" v-if="formData.question33.includes('E')"></label>
        </div>
      </div>

      <div class="question" id="question34">
        <p class="question-text">34. 您学校在统筹校内外科学教育资源，与高校、科研院所、科技场馆或企业建立常态联动机制方面，目前的状况更接近于以下哪一种？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question34" value="A"><span class="option-label">尚未建立常态化机制，仅有零散、临时的合作项目。</span></label>
          <label><input type="radio" v-model="formData.question34" value="B"><span class="option-label">已与1-2家机构建立稳定合作关系，有初步的合作框架或协议。</span></label>
          <label><input type="radio" v-model="formData.question34" value="C"><span class="option-label">已与多家机构形成深度合作关系，形成了系统化的联动机制（如定期活动、课程共建、师资共享等）。</span></label>
          <label><input type="radio" v-model="formData.question34" value="D"><span class="option-label">已构建了区域性的“科学教育共同体”或联盟，实现了资源的常态化、课程化流通与共享。</span></label>
        </div>
      </div>

      <div class="question" id="question35">
        <p class="question-text">35.【多选】在过去一学年中，您学校利用校外资源开展科学教育活动的主要形式有哪些？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question35" value="A"><span class="option-label">组织学生到科技场馆、企业等进行观摩体验。</span></label>
          <label><input type="checkbox" v-model="formData.question35" value="B"><span class="option-label">邀请校外专家（科学家、工程师等）进校园开展讲座或工作坊。</span></label>
          <label><input type="checkbox" v-model="formData.question35" value="C"><span class="option-label">合作开展长周期的科学探究、专题研究或工程实践项目。</span></label>
          <label><input type="checkbox" v-model="formData.question35" value="D"><span class="option-label">利用校外资源进行教师培训或教研活动。</span></label>
          <label><input type="checkbox" v-model="formData.question35" value="E" @change="handleOtherChange('question35', 'question35_text', 'E')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question35_text" style="text-align: left; width: 200px;" v-if="formData.question35.includes('E')"></label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 您学校通过物理环境（如标牌、标本、科普宣传栏等）营造校园科学文化氛围的现状是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question36" value="A"><span class="option-label">相关设施较少，科学文化元素在校园环境中不突出。</span></label>
          <label><input type="radio" v-model="formData.question36" value="B"><span class="option-label">设有固定的科普宣传栏、标本展示角等，但内容更新不及时，互动性不强。</span></label>
          <label><input type="radio" v-model="formData.question36" value="C"><span class="option-label">校园科学环境经过精心设计，标牌、标本、海报等元素丰富，并能定期更新，形成了一定的科学教育场域。</span></label>
          <label><input type="radio" v-model="formData.question36" value="D"><span class="option-label">科学环境建设已成为学校文化特色，设有主题科学长廊、互动体验区等，并能鼓励学生参与内容创作与维护。</span></label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 我校为学生提供“谈科学”（如演讲、辩论、小老师等）的平台和机会情况如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question37" value="A"><span class="option-label">机会较少，仅限于少数优秀学生在特定场合展示。</span></label>
          <label><input type="radio" v-model="formData.question37" value="B"><span class="option-label">每年举办校级科学演讲或答辩活动。</span></label>
          <label><input type="radio" v-model="formData.question37" value="C"><span class="option-label">在班级、年级和学校层面均设有常态化的科学交流平台（如班级科学播报、年级科学讲坛等），鼓励多数学生参与。</span></label>
          <label><input type="radio" v-model="formData.question37" value="D"><span class="option-label">科学表达与交流已渗透到科学课堂与社团活动中，成为学生科学学习过程的常规组成部分。</span></label>
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">38.【多选】您认为当前制约学校数学教育教学质量提升的因素有哪些？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question38" value="A"><span class="option-label">数学教师数量不足</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="B"><span class="option-label">数学教师队伍结构不合理</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="C"><span class="option-label">数学教师自身学科专业素养有待提升</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="D"><span class="option-label">数学教师教学方法有待提升</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="E"><span class="option-label">学校数学中层管理者缺乏有效管理方法</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="F"><span class="option-label">学校数学教研机制不够完善</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="G"><span class="option-label">学生家长对数学学习的重视程度不足</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="H"><span class="option-label">数学学科建设经费紧张</span></label>
          <label><input type="checkbox" v-model="formData.question38" value="I" @change="handleOtherChange('question38', 'question38_text', 'I')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question38_text" style="text-align: left; width: 200px;" v-if="formData.question38.includes('I')"></label>
        </div>
      </div>

      <div class="question" id="question39">
        <p class="question-text">39.【多选】您认为当前制约学校科学（物理）教育教学质量提升的因素有哪些？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question39" value="A"><span class="option-label">科学（物理）教师数量不足</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="B"><span class="option-label">科学（物理）教师队伍结构不合理</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="C"><span class="option-label">科学（物理）教师自身学科专业素养有待提升</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="D"><span class="option-label">科学（物理）教师教学方法有待提升</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="E"><span class="option-label">学校科学（物理）中层管理者缺乏有效管理方法</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="F"><span class="option-label">学校科学（物理）教研机制不够完善</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="G"><span class="option-label">学生家长对科学（物理）学习的重视程度不足</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="H"><span class="option-label">科学（物理）学科建设经费紧张</span></label>
          <label><input type="checkbox" v-model="formData.question39" value="I" @change="handleOtherChange('question39', 'question39_text', 'I')"><span class="option-label">其他</span><input type="text" class="inline-input" v-model="formData.question39_text" style="text-align: left; width: 200px;" v-if="formData.question39.includes('I')"></label>
        </div>
      </div>

      <div class="question" id="question40">
        <p class="question-text">40. 您学校是否会每月抽查数学教师教案或作业批改情况？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question40" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question40" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question40" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question40" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question41">
        <p class="question-text">41. 您学校是否会每月抽查科学（物理）教师教案或作业批改情况？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question41" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question41" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question41" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question41" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question42">
        <p class="question-text">42. 您学校是否每学期开展学生数学能力测试并分析数据？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question42" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question42" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question42" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question42" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question43">
        <p class="question-text">43. 您学校是否每学期开展学生科学（物理）能力测试并分析数据？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question43" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question43" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question43" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question43" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question44">
        <p class="question-text">44. 您学校是否推动跨学科融合？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question44" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question44" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question44" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question44" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question45">
        <p class="question-text">45. 您学校存在学生逃课的现象。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question45" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question45" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question45" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question45" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question46">
        <p class="question-text">46. 您学校存在学生酗酒的现象。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question46" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question46" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question46" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question46" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question47">
        <p class="question-text">47. 您学校存在校园霸凌的现象。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question47" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question47" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question47" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question47" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question48">
        <p class="question-text">48. 您学校存在学生上课不专心的现象。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question48" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question48" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question48" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question48" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question49">
        <p class="question-text">49. 您学校存在教师无故缺勤的现象。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question49" value="A"><span class="option-label">很多</span></label>
          <label><input type="radio" v-model="formData.question49" value="B"><span class="option-label">一小部分</span></label>
          <label><input type="radio" v-model="formData.question49" value="C"><span class="option-label">非常少</span></label>
          <label><input type="radio" v-model="formData.question49" value="D"><span class="option-label">完全没有</span></label>
        </div>
      </div>

      <div class="question" id="question50">
        <p class="question-text">
          50. 您学校召开家长会的次数是 
          <input type="text" class="inline-input" v-model="formData.question50"> 
          次/学年。
        </p>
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
  name: "Test61",
  data() {
    return {
      username: localStorage.getItem("username") || "",
      formData: {
        question1: "",
        question2: "",
        question3: "",
        question4: "",
        question5: "",
        question6_1: "",
        question6_2: "",
        question6_3: "",
        question7: "",
        question8_1: "",
        question8_2: "",
        question8_3: "",
        question9: "",
        question10: "",
        question11_1: "",
        question11_2: "",
        question11_3: "",
        question11_4: "",
        question11_5: "",
        question12_1: "",
        question12_2: "",
        question12_3: "",
        question12_4: "",
        question12_5: "",
        question12_6: "",
        question13_1: "",
        question13_2: "",
        question13_3: "",
        question13_4: "",
        question13_5: "",
        question14: "",
        question15_1: "",
        question15_2: "",
        question16: "",
        question17: "",
        question18: "",
        question19: "",
        question20: "",
        question21: "",
        question22: "",
        question23: "",
        question24: "",
        question25: "",
        question26_1: "",
        question26_2: "",
        question26_3: "",
        question26_4: "",
        question26_5: "",
        question27_1: "",
        question27_2: "",
        question27_3: "",
        question27_4: "",
        question27_5: "",
        question28: [],
        question28_text: "",
        question29: [],
        question29_text: "",
        question30: [],
        question30_text: "",
        question31: [],
        question31_text: "",
        question32: [],
        question32_text: "",
        question33: [],
        question33_text: "",
        question34: "",
        question35: [],
        question35_text: "",
        question36: "",
        question37: "",
        question38: [],
        question38_text: "",
        question39: [],
        question39_text: "",
        question40: "",
        question41: "",
        question42: "",
        question43: "",
        question44: "",
        question45: "",
        question46: "",
        question47: "",
        question48: "",
        question49: "",
        question50: ""
      },
      isSubmitting: false
    };
  },
  computed: {
    isFormValid() {
      // 验证必填项
      const requiredFields = [
        'question1', 'question2', 'question3', 'question4', 'question5', 
        'question6_1', 'question6_2', 'question6_3', 
        'question7', 
        'question8_1', 'question8_2', 'question8_3', 
        'question9', 'question10', 
        'question11_1', 'question11_2', 'question11_3', 'question11_4', 'question11_5', 
        'question12_1', 'question12_2', 'question12_3', 'question12_4', 'question12_5', 'question12_6', 
        'question13_1', 'question13_2', 'question13_3', 'question13_4', 'question13_5', 
        'question14', 
        'question15_1', 'question15_2', 
        'question16', 'question17', 'question18', 'question19', 'question20', 
        'question21', 
        'question22', 'question23', 'question24', 'question25', 
        'question26_1', 'question26_2', 'question26_3', 'question26_4', 'question26_5', 
        'question27_1', 'question27_2', 'question27_3', 'question27_4', 'question27_5', 
        'question28', 'question29', 'question30', 'question31', 'question32', 'question33', 
        'question34', 'question35', 'question36', 'question37', 'question38', 'question39', 
        'question40', 'question41', 'question42', 'question43', 'question44', 'question45', 
        'question46', 'question47', 'question48', 'question49', 'question50'
      ];

      for (const field of requiredFields) {
        const value = this.formData[field];
        if (Array.isArray(value)) {
          if (value.length === 0) return false;
        } else {
          if (!value || value.trim() === '') return false;
        }
      }
      
      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test61_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  mounted() {
    this.checkAuth();
    const savedData = localStorage.getItem('test61_data');
    if (savedData) {
      try {
        const parsed = JSON.parse(savedData);
        Object.assign(this.formData, parsed);
      } catch (e) {
        console.error('Failed to load saved form data', e);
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
    handleOtherChange(field, textField, value) {
      this.$nextTick(() => {
        if (!this.formData[field].includes(value)) {
          this.formData[textField] = "";
        }
      });
    },
    findFirstErrorField() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      // Q1-Q5
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      // Q6
      if (isEmpty(fd.question6_1) || isEmpty(fd.question6_2) || isEmpty(fd.question6_3)) return 'question6';
      
      // Q7
      if (isEmpty(fd.question7)) return 'question7';
      
      // Q8
      if (isEmpty(fd.question8_1) || isEmpty(fd.question8_2) || isEmpty(fd.question8_3)) return 'question8';
      
      // Q9-Q10
      for (let i = 9; i <= 10; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      // Q11
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question11_${i}`])) return 'question11';
      }
      
      // Q12
      for (let i = 1; i <= 6; i++) {
        if (isEmpty(fd[`question12_${i}`])) return 'question12';
      }
      
      // Q13
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question13_${i}`])) return 'question13';
      }
      
      // Q14
      if (isEmpty(fd.question14)) return 'question14';
      
      // Q15
      if (isEmpty(fd.question15_1) || isEmpty(fd.question15_2)) return 'question15';
      
      // Q16-Q25
      for (let i = 16; i <= 25; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      // Q26
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question26_${i}`])) return 'question26';
      }
      
      // Q27
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question27_${i}`])) return 'question27';
      }
      
      // Q28
      if (isArrEmpty(fd.question28)) return 'question28';
      if (fd.question28.includes('E') && isEmpty(fd.question28_text)) return 'question28';
      
      // Q29
      if (isArrEmpty(fd.question29)) return 'question29';
      if (fd.question29.includes('E') && isEmpty(fd.question29_text)) return 'question29';
      
      // Q30
      if (isArrEmpty(fd.question30)) return 'question30';
      if (fd.question30.includes('I') && isEmpty(fd.question30_text)) return 'question30';
      
      // Q31
      if (isArrEmpty(fd.question31)) return 'question31';
      if (fd.question31.includes('I') && isEmpty(fd.question31_text)) return 'question31';
      
      // Q32
      if (isArrEmpty(fd.question32)) return 'question32';
      if (fd.question32.includes('E') && isEmpty(fd.question32_text)) return 'question32';
      
      // Q33
      if (isArrEmpty(fd.question33)) return 'question33';
      if (fd.question33.includes('E') && isEmpty(fd.question33_text)) return 'question33';
      
      // Q34
      if (isEmpty(fd.question34)) return 'question34';
      
      // Q35
      if (isArrEmpty(fd.question35)) return 'question35';
      if (fd.question35.includes('E') && isEmpty(fd.question35_text)) return 'question35';
      
      // Q36-Q37
      if (isEmpty(fd.question36)) return 'question36';
      if (isEmpty(fd.question37)) return 'question37';
      
      // Q38
      if (isArrEmpty(fd.question38)) return 'question38';
      if (fd.question38.includes('I') && isEmpty(fd.question38_text)) return 'question38';
      
      // Q39
      if (isArrEmpty(fd.question39)) return 'question39';
      if (fd.question39.includes('I') && isEmpty(fd.question39_text)) return 'question39';
      
      // Q40-Q50
      for (let i = 40; i <= 50; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      return null;
    },
    submitForm() {
      if (!this.isFormValid) {
        this.$message.error("请完成所有必填项");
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
      const arrayFields = ['question28', 'question29', 'question30', 'question31', 'question32', 'question33', 'question35', 'question38', 'question39'];
      for (const field of arrayFields) {
        if (Array.isArray(submitData[field])) {
          submitData[field] = submitData[field].join(',');
        }
      }
      
      this.isSubmitting = true
      request.post("/test61/submit", submitData)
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
  color: #2c3e50;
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
  padding: 8px;
  border-radius: 4px;
  transition: background-color 0.2s;
}

.options label:hover {
  background-color: #e9ecef;
}

.options input[type="radio"],
.options input[type="checkbox"] {
  margin-right: 10px;
}

.option-label {
  font-size: 14px;
}

.text-input {
  width: 100%;
  padding: 8px 12px;
  border: 1px solid #ced4da;
  border-radius: 4px;
  margin-top: 10px;
  font-size: 14px;
}

.text-input:focus {
  border-color: #009FCC;
  outline: none;
  box-shadow: 0 0 0 2px rgba(0, 159, 204, 0.2);
}

.submit-section {
  text-align: center;
  margin-top: 40px;
}

.submit-btn {
  padding: 12px 50px;
  font-size: 16px;
  background-color: #009FCC;
  border-color: #009FCC;
}

.submit-btn:hover {
  background-color: #0088b3;
  border-color: #0088b3;
}

.ending {
  margin-top: 40px;
  text-align: center;
  color: #6c757d;
  font-size: 14px;
}

.inline-input {
  width: 80px;
  padding: 4px 8px;
  border: none;
  border-bottom: 1px solid #333;
  border-radius: 0;
  font-size: 14px;
  text-align: center;
  margin: 0 5px;
  background: transparent;
}

.inline-input:focus {
  outline: none;
  border-bottom: 2px solid #009FCC;
}

.inline-input:disabled {
  background-color: #f5f5f5;
  cursor: not-allowed;
  border-bottom: 1px solid #ddd;
}

.table-container {
  overflow-x: auto;
  margin-top: 15px;
}

.matrix-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 14px;
}

.matrix-table th,
.matrix-table td {
  border: 1px solid #e0e0e0;
  padding: 10px;
  text-align: center;
}

.matrix-table th {
  background-color: #f8f9fa;
  font-weight: bold;
  color: #009FCC;
}

.matrix-table td:first-child {
  text-align: left;
  font-weight: bold;
  background-color: #fafafa;
}

.matrix-table tr:nth-child(even) {
  background-color: #fcfcfc;
}

.matrix-table tr:hover {
  background-color: #f0f8ff;
}
</style>
