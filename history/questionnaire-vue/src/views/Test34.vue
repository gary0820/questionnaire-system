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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-心理健康教育教师</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！感谢您能抽出时间对我们的问卷进行作答。本问卷旨在了解我省心理健康教育教学状况及专业发展情况。您的回答没有对错之分，请按照您的真实想法和实际情况作答，我们将对您的作答严格保密。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;真诚地感谢您的合作！</p>
      </div>
    </div>

    <!-- 第一部分 基本信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 基本信息</h2>

      <div class="question" id="question1">
        <p class="question-text">1. 性别：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question1" value="A"> 男</label>
          <label><input type="radio" v-model="formData.question1" value="B"> 女</label>
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 所属地区（地州、区县、学校名称选项）：</p>
        <div class="input-group-inline">
          <input type="text" class="underline-input" v-model="formData.question2" placeholder="请输入所属地区">
        </div>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 学校所在区域：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question3" value="A"> 城市</label>
          <label><input type="radio" v-model="formData.question3" value="B"> 乡镇</label>
          <label><input type="radio" v-model="formData.question3" value="C"> 农村</label>
        </div>
      </div>

      <div class="question">
        <div class="input-group-inline">
          <label id="question4">4. 任教年级：<input type="text" class="underline-input" v-model="formData.question4" placeholder="选项1-9"></label>
          <label id="question5">5. 任教班额：<input type="text" class="underline-input" v-model="formData.question5" placeholder="选项1、2...10以上"></label>
        </div>
      </div>

      <div class="question" id="question6">
        <p class="question-text">6. 学历：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question6" value="A"> 中职/高中</label>
          <label><input type="radio" v-model="formData.question6" value="B"> 高职/大专</label>
          <label><input type="radio" v-model="formData.question6" value="C"> 本科</label>
          <label><input type="radio" v-model="formData.question6" value="D"> 研究生及以上</label>
        </div>
      </div>

      <div class="question" id="question7">
        <p class="question-text">7. 教龄：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 0-5年</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 6-10年</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 11-15年</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 16-20年</label>
          <label><input type="radio" v-model="formData.question7" value="E"> 20年以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 职称：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 无</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 初级职称</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 中级职称</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 副高级职称</label>
          <label><input type="radio" v-model="formData.question8" value="E"> 正高级职称</label>
        </div>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 岗位性质：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"> 在编</label>
          <label><input type="radio" v-model="formData.question9" value="B"> 临聘</label>
        </div>
      </div>

      <div class="question" id="question10">
        <p class="question-text">10. 所学专业：</p>
        <div class="input-group-inline">
          <input type="text" class="underline-input" v-model="formData.question10">
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 心理学任教年限：</p>
        <div class="input-group-inline">
          <input type="text" class="underline-input" v-model="formData.question11">
        </div>
      </div>

      <div class="question">
        <div class="input-group-inline">
          <label id="question12">12. 其他任教学科（心理学除外）：<input type="text" class="underline-input" v-model="formData.question12"></label>
          <label id="question13">13. 该学科任教年限：<input type="text" class="underline-input" v-model="formData.question13"></label>
        </div>
      </div>
    </div>

    <!-- 第二部分 问卷主体 -->
    <div class="section">
      <h2 class="section-title">第二部分</h2>
      <p class="section-desc">说明：以下是关于您所在学校心理健康教育的情况调查，请根据您的实际情况进行选择。</p>

      <div class="question" id="question14">
        <p class="question-text">14. 【单选】您所在学校是否配备专职心理健康教师？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question14" value="A"> 无专职心理健康教师</label>
          <label><input type="radio" v-model="formData.question14" value="B"> 配备专职心理健康教师（请填写数量）</label>
          <label><input type="radio" v-model="formData.question14" value="C"> 仅有兼职心理健康教师</label>
        </div>
        <div v-if="formData.question14 === 'B'" class="input-group-inline" style="margin-top: 10px;">
           <label>数量：<input type="text" class="underline-input" v-model="formData.question14_text" placeholder="1-10"></label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">15. 【单选】您所在学校是否建立心理危机干预机制？（如筛查-预警-转介流程）</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question15" value="A"> 是，流程完整</label>
          <label><input type="radio" v-model="formData.question15" value="B"> 是，但执行不明确</label>
          <label><input type="radio" v-model="formData.question15" value="C"> 无</label>
          <label><input type="radio" v-model="formData.question15" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question16">
        <p class="question-text">16. 【多选】您所在学校心理健康教育的主要形式有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question16" value="A"> 心理健康教育课</label>
          <label><input type="checkbox" v-model="formData.question16" value="B"> 学科渗透（如语文/思政课融入）</label>
          <label><input type="checkbox" v-model="formData.question16" value="C"> 心理主题班会</label>
          <label><input type="checkbox" v-model="formData.question16" value="D"> 专题讲座</label>
          <label><input type="checkbox" v-model="formData.question16" value="E"> 主题活动（如525活动月）</label>
          <label><input type="checkbox" v-model="formData.question16" value="F"> 团体心理辅导</label>
          <label><input type="checkbox" v-model="formData.question16" value="G"> 个体心理辅导</label>
          <label><input type="checkbox" v-model="formData.question16" value="H"> 心理社团/第二课堂</label>
          <label><input type="checkbox" v-model="formData.question16" value="I" @change="handleOtherChange('question16', 'question16_text')"> 其他形式</label>
          <input v-if="formData.question16.includes('I')" type="text" class="underline-input" v-model="formData.question16_text">
        </div>
      </div>

      <div class="question" id="question17">
        <p class="question-text">17. 【多选】您所在学校学生心理求助的主要途径有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question17" value="A"> 向班主任或科任老师求助</label>
          <label><input type="checkbox" v-model="formData.question17" value="B"> 向同学及好友求助</label>
          <label><input type="checkbox" v-model="formData.question17" value="C"> 青少年心理援助热线（12355等）</label>
          <label><input type="checkbox" v-model="formData.question17" value="D"> 心理辅导室预约</label>
          <label><input type="checkbox" v-model="formData.question17" value="E"> 心理信箱求助</label>
          <label><input type="checkbox" v-model="formData.question17" value="F"> 线上平台求助（网络咨询/AI咨询等）</label>
          <label><input type="checkbox" v-model="formData.question17" value="G"> 向父母或其他监护人求助</label>
          <label><input type="checkbox" v-model="formData.question17" value="H" @change="handleOtherChange('question17', 'question17_text')"> 其他</label>
          <input v-if="formData.question17.includes('H')" type="text" class="underline-input" v-model="formData.question17_text">
        </div>
      </div>

      <div class="question" id="question18">
        <p class="question-text">18. 【多选】您所在学校心理辅导室有以下哪些配置？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question18" value="A"> 无心理辅导室</label>
          <label><input type="checkbox" v-model="formData.question18" value="B"> 个别辅导室</label>
          <label><input type="checkbox" v-model="formData.question18" value="C"> 团体活动室</label>
          <label><input type="checkbox" v-model="formData.question18" value="D"> 办公接待区</label>
          <label><input type="checkbox" v-model="formData.question18" value="E"> 心理测量区</label>
          <label><input type="checkbox" v-model="formData.question18" value="F"> 放松室</label>
          <label><input type="checkbox" v-model="formData.question18" value="G"> 自主自助活动区</label>
          <label><input type="checkbox" v-model="formData.question18" value="H"> 心理信箱</label>
          <label><input type="checkbox" v-model="formData.question18" value="I" @change="handleOtherChange('question18', 'question18_text')"> 其他</label>
          <input v-if="formData.question18.includes('I')" type="text" class="underline-input" v-model="formData.question18_text">
        </div>
      </div>
      
      <div class="question" id="question19">
        <p class="question-text">19. 【多选】您认为学校心理辅导室建设方面存在的主要问题有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question19" value="A"> 经费保障不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="B"> 场地面积不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="C"> 功能分区不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="D"> 基础办公设施设备不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="E"> 心理辅导专用设备不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="F"> 心理辅导专用设备缺乏适用性和针对性</label>
          <label><input type="checkbox" v-model="formData.question19" value="G"> 心理辅导专用设备难以得到定期维护</label>
          <label><input type="checkbox" v-model="formData.question19" value="H"> 心理测评或心理辅导专用系统/软件不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="I"> 图书、视频、音频资料不足</label>
          <label><input type="checkbox" v-model="formData.question19" value="J"> 心理辅导室位置安排不合理，无法保证隐私性</label>
          <label><input type="checkbox" v-model="formData.question19" value="K"> 心理辅导室离教学区太远，不方便前往</label>
          <label><input type="checkbox" v-model="formData.question19" value="L"> 心理辅导室经常被其他活动占用，影响正常使用</label>
          <label><input type="checkbox" v-model="formData.question19" value="M" @change="handleOtherChange('question19', 'question19_text')"> 其他</label>
          <input v-if="formData.question19.includes('M')" type="text" class="underline-input" v-model="formData.question19_text">
        </div>
      </div>

      <div class="question" id="question20">
        <p class="question-text">20. 【多选】您认为当前心理健康教育有哪些方面需要改进？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question20" value="A"> 理念转变（如全员参与理念）</label>
          <label><input type="checkbox" v-model="formData.question20" value="B"> 顶层设计</label>
          <label><input type="checkbox" v-model="formData.question20" value="C"> 增加专业师资</label>
          <label><input type="checkbox" v-model="formData.question20" value="D"> 完善课程体系</label>
          <label><input type="checkbox" v-model="formData.question20" value="E"> 加强家校社合作</label>
          <label><input type="checkbox" v-model="formData.question20" value="F"> 提供更多培训</label>
          <label><input type="checkbox" v-model="formData.question20" value="G" @change="handleOtherChange('question20', 'question20_text')"> 其他</label>
          <input v-if="formData.question20.includes('G')" type="text" class="underline-input" v-model="formData.question20_text">
        </div>
      </div>
    </div>

    <!-- 第三部分 -->
    <div class="section">
      <h2 class="section-title">第三部分</h2>
      <p class="section-desc">说明：以下是关于心理健康教育教师教学的基本情况调查，请根据您的实际情况进行选择。</p>

      <div class="question" id="question21">
        <p class="question-text">21. 【单选】您所任教班级的心理健康教育课时每周有几节？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question21" value="A"> 没有开课</label>
          <label><input type="radio" v-model="formData.question21" value="B"> 少于每两周1节</label>
          <label><input type="radio" v-model="formData.question21" value="C"> 每两周1节</label>
          <label><input type="radio" v-model="formData.question21" value="D"> 每周1节</label>
          <label><input type="radio" v-model="formData.question21" value="E"> 每周2节</label>
          <label><input type="radio" v-model="formData.question21" value="F"> 每周3节及以上</label>
        </div>
      </div>

      <div class="question" id="question22">
        <p class="question-text">22. 【单选】您平均每周用于备课的时间约为多少？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question22" value="A"> 5小时以下</label>
          <label><input type="radio" v-model="formData.question22" value="B"> 5-10小时</label>
          <label><input type="radio" v-model="formData.question22" value="C"> 10-15小时</label>
          <label><input type="radio" v-model="formData.question22" value="D"> 15小时以上</label>
        </div>
      </div>

      <div class="question" id="question23">
        <p class="question-text">23. 【多选】您获取优质教学资源的主要途径有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question23" value="A"> 校本资源库</label>
          <label><input type="checkbox" v-model="formData.question23" value="B"> 区级教育平台</label>
          <label><input type="checkbox" v-model="formData.question23" value="C"> 市级教育平台</label>
          <label><input type="checkbox" v-model="formData.question23" value="D"> 省级教育平台</label>
          <label><input type="checkbox" v-model="formData.question23" value="E"> 国家级教育平台</label>
          <label><input type="checkbox" v-model="formData.question23" value="F"> 教师同行分享</label>
          <label><input type="checkbox" v-model="formData.question23" value="G"> 互联网公开资源</label>
          <label><input type="checkbox" v-model="formData.question23" value="H" @change="handleOtherChange('question23', 'question23_text')"> 其他</label>
          <input v-if="formData.question23.includes('H')" type="text" class="underline-input" v-model="formData.question23_text">
        </div>
      </div>

      <div class="question" id="question24">
        <p class="question-text">24. 【多选】您所任教心理健康教育课的教学资源来源渠道有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question24" value="A"> 教育部门官方资源（如国家/地方教育局发布的教材、课程标准）</label>
          <label><input type="checkbox" v-model="formData.question24" value="B"> 在线教育平台（如MOOC、智慧教育网公开课）</label>
          <label><input type="checkbox" v-model="formData.question24" value="C"> 校际合作与教师共享（如区域教研组、校内资源库）</label>
          <label><input type="checkbox" v-model="formData.question24" value="D"> 多媒体与数字工具（如心理类APP、科普短视频）</label>
          <label><input type="checkbox" v-model="formData.question24" value="E"> 自主开发或学生反馈（如根据学生需求设计的校本课程）</label>
          <label><input type="checkbox" v-model="formData.question24" value="F" @change="handleOtherChange('question24', 'question24_text')"> 其他</label>
          <input v-if="formData.question24.includes('F')" type="text" class="underline-input" v-model="formData.question24_text">
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 【多选】您在心理健康教育教学过程中遇到的主要困难有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question25" value="A"> 自身关于心理健康教育的知识储备不足</label>
          <label><input type="checkbox" v-model="formData.question25" value="B"> 缺少心理健康教育教学方法，教学能力有限</label>
          <label><input type="checkbox" v-model="formData.question25" value="C"> 自身精力或时间有限</label>
          <label><input type="checkbox" v-model="formData.question25" value="D"> 专业培训不足，专业成长需求难以得到满足</label>
          <label><input type="checkbox" v-model="formData.question25" value="E"> 课时无法得到保证</label>
          <label><input type="checkbox" v-model="formData.question25" value="F"> 没有统一的课标、课程体系</label>
          <label><input type="checkbox" v-model="formData.question25" value="G"> 没有心理健康相关教育教学资源</label>
          <label><input type="checkbox" v-model="formData.question25" value="H"> 评价指标不统一、不量化</label>
          <label><input type="checkbox" v-model="formData.question25" value="I"> 学校教研组支持不足</label>
          <label><input type="checkbox" v-model="formData.question25" value="J"> 学校不重视</label>
          <label><input type="checkbox" v-model="formData.question25" value="K"> 经费不足</label>
          <label><input type="checkbox" v-model="formData.question25" value="L"> 场地不足</label>
          <label><input type="checkbox" v-model="formData.question25" value="M"> 学生积极性不高</label>
          <label><input type="checkbox" v-model="formData.question25" value="N"> 家长不支持</label>
        </div>
      </div>

      <!-- 题目13-17 态度与评价 -->
      <div class="question" id="question26">
        <p class="question-text">26. 在您的课堂，您经常使用鼓励性、发展性的语言与学生沟通交流。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question26" value="A"> 完全不符合</label>
          <label><input type="radio" v-model="formData.question26" value="B"> 不太符合</label>
          <label><input type="radio" v-model="formData.question26" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question26" value="D"> 基本符合</label>
          <label><input type="radio" v-model="formData.question26" value="E"> 完全符合</label>
        </div>
      </div>
      <div class="question" id="question27">
        <p class="question-text">27. 您感到自己的心理健康教育教学工作对学生的成长产生了可见的积极影响。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question27" value="A"> 完全不符合</label>
          <label><input type="radio" v-model="formData.question27" value="B"> 不太符合</label>
          <label><input type="radio" v-model="formData.question27" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question27" value="D"> 基本符合</label>
          <label><input type="radio" v-model="formData.question27" value="E"> 完全符合</label>
        </div>
      </div>
      <div class="question" id="question28">
        <p class="question-text">28. 在您的心理健康教育课堂中，您能清晰地感受到学生的积极参与和正向反馈。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question28" value="A"> 完全不符合</label>
          <label><input type="radio" v-model="formData.question28" value="B"> 不太符合</label>
          <label><input type="radio" v-model="formData.question28" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question28" value="D"> 基本符合</label>
          <label><input type="radio" v-model="formData.question28" value="E"> 完全符合</label>
        </div>
      </div>
      <div class="question" id="question29">
        <p class="question-text">29. 您对自己设计的心理健康教育活动感到满意。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question29" value="A"> 完全不符合</label>
          <label><input type="radio" v-model="formData.question29" value="B"> 不太符合</label>
          <label><input type="radio" v-model="formData.question29" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question29" value="D"> 基本符合</label>
          <label><input type="radio" v-model="formData.question29" value="E"> 完全符合</label>
        </div>
      </div>
      <div class="question" id="question30">
        <p class="question-text">30. 在处理学生个别的心理困扰时，您对自己的应对方式和引导技巧有信心。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question30" value="A"> 完全不符合</label>
          <label><input type="radio" v-model="formData.question30" value="B"> 不太符合</label>
          <label><input type="radio" v-model="formData.question30" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question30" value="D"> 基本符合</label>
          <label><input type="radio" v-model="formData.question30" value="E"> 完全符合</label>
        </div>
      </div>
    </div>

    <!-- 第四部分 -->
    <div class="section">
      <h2 class="section-title">第四部分</h2>
      <p class="section-desc">说明：以下是关于心理健康教育教师培训的基本情况调查，请根据您的实际情况进行选择。</p>

      <div class="question" id="question31">
        <p class="question-text">31. 您本学年参加各级各类教育教学培训的总学时：</p>
        <div class="input-group-inline">
          <input type="text" class="underline-input" v-model="formData.question31">
        </div>
      </div>
      <div class="question" id="question32">
        <p class="question-text">32. 您本学年参加心理健康教育教学培训的总学时：</p>
        <div class="input-group-inline">
          <input type="text" class="underline-input" v-model="formData.question32">
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33. 【多选】您近两年参加过以下哪些级别的培训？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question33" value="A"> 国家级</label>
          <label><input type="checkbox" v-model="formData.question33" value="B"> 省级</label>
          <label><input type="checkbox" v-model="formData.question33" value="C"> 地市级</label>
          <label><input type="checkbox" v-model="formData.question33" value="D"> 区县级</label>
          <label><input type="checkbox" v-model="formData.question33" value="E"> 学区/学片区</label>
          <label><input type="checkbox" v-model="formData.question33" value="F"> 校级</label>
          <label><input type="checkbox" v-model="formData.question33" value="G"> 社会机构相关专业培训</label>
          <label><input type="checkbox" v-model="formData.question33" value="H" @change="handleOtherChange('question33', 'question33_text')"> 其他</label>
          <input v-if="formData.question33.includes('H')" type="text" class="underline-input" v-model="formData.question33_text">
        </div>
      </div>

      <div class="question" id="question34">
        <p class="question-text">34. 【多选】您近两年参加培训所涉及的内容有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question34" value="A"> 课程设计与实施</label>
          <label><input type="checkbox" v-model="formData.question34" value="B"> 课程体系建构</label>
          <label><input type="checkbox" v-model="formData.question34" value="C"> 教学内容、方法及评价</label>
          <label><input type="checkbox" v-model="formData.question34" value="D"> 心理学理论知识</label>
          <label><input type="checkbox" v-model="formData.question34" value="E"> 心理辅导技术</label>
          <label><input type="checkbox" v-model="formData.question34" value="F"> 学校心理危机干预实操</label>
          <label><input type="checkbox" v-model="formData.question34" value="G"> 教学资源的开发和利用</label>
          <label><input type="checkbox" v-model="formData.question34" value="H" @change="handleOtherChange('question34', 'question34_text')"> 其他</label>
          <input v-if="formData.question34.includes('H')" type="text" class="underline-input" v-model="formData.question34_text">
        </div>
      </div>
      
      <!-- 题目22在文本中缺失，跳过 -->

      <div class="question" id="question35">
        <p class="question-text">35. 【多选】您认为以下哪些培训内容对提高您的教育教学能力帮助最大？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question35" value="A"> 课程设计与实施</label>
          <label><input type="checkbox" v-model="formData.question35" value="B"> 课程体系建构</label>
          <label><input type="checkbox" v-model="formData.question35" value="C"> 教学内容、方法及评价</label>
          <label><input type="checkbox" v-model="formData.question35" value="D"> 心理学理论知识</label>
          <label><input type="checkbox" v-model="formData.question35" value="E"> 心理辅导技术</label>
          <label><input type="checkbox" v-model="formData.question35" value="F"> 学校心理危机干预实操</label>
          <label><input type="checkbox" v-model="formData.question35" value="G"> 教学资源的开发和利用</label>
          <label><input type="checkbox" v-model="formData.question35" value="H" @change="handleOtherChange('question35', 'question35_text')"> 其他</label>
          <input v-if="formData.question35.includes('H')" type="text" class="underline-input" v-model="formData.question35_text">
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 【多选】您希望获得哪些专业知识的支持？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question36" value="A"> 心理学相关理论知识</label>
          <label><input type="checkbox" v-model="formData.question36" value="B"> 心理辅导技术</label>
          <label><input type="checkbox" v-model="formData.question36" value="C"> 心理健康教育课程设计及活动策划</label>
          <label><input type="checkbox" v-model="formData.question36" value="D"> 符合学生身心发展特点的课堂教学形式</label>
          <label><input type="checkbox" v-model="formData.question36" value="E"> 学校心理危机干预实操</label>
          <label><input type="checkbox" v-model="formData.question36" value="F"> 学校心理健康教育活动方案设计</label>
          <label><input type="checkbox" v-model="formData.question36" value="G" @change="handleOtherChange('question36', 'question36_text')"> 其他</label>
          <input v-if="formData.question36.includes('G')" type="text" class="underline-input" v-model="formData.question36_text">
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 【多选】您认为以下哪些培训形式对您的帮助较大？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question37" value="A"> 专题式讲座</label>
          <label><input type="checkbox" v-model="formData.question37" value="B"> 参与式研讨</label>
          <label><input type="checkbox" v-model="formData.question37" value="C"> 教学观摩</label>
          <label><input type="checkbox" v-model="formData.question37" value="D"> 实践培训</label>
          <label><input type="checkbox" v-model="formData.question37" value="E"> 课例研究</label>
          <label><input type="checkbox" v-model="formData.question37" value="F"> 网络培训</label>
          <label><input type="checkbox" v-model="formData.question37" value="G"> 校际交流学习</label>
          <label><input type="checkbox" v-model="formData.question37" value="H"> 参观考察</label>
          <label><input type="checkbox" v-model="formData.question37" value="I" @change="handleOtherChange('question37', 'question37_text')"> 其他</label>
          <input v-if="formData.question37.includes('I')" type="text" class="underline-input" v-model="formData.question37_text">
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">38. 【多选】您认为当前您参加过的心理健康教育教学培训存在什么问题？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question38" value="A"> 培训次数太少</label>
          <label><input type="checkbox" v-model="formData.question38" value="B"> 培训次数太多</label>
          <label><input type="checkbox" v-model="formData.question38" value="C"> 每次培训的时间太短</label>
          <label><input type="checkbox" v-model="formData.question38" value="D"> 每次培训的时间太长</label>
          <label><input type="checkbox" v-model="formData.question38" value="E"> 培训形式单一</label>
          <label><input type="checkbox" v-model="formData.question38" value="F"> 培训偏理论，对实践的指导性较差</label>
          <label><input type="checkbox" v-model="formData.question38" value="G"> 培训实效性较差</label>
          <label><input type="checkbox" v-model="formData.question38" value="H"> 培训时间与工作安排冲突</label>
          <label><input type="checkbox" v-model="formData.question38" value="I"> 培训占用假期时间</label>
          <label><input type="checkbox" v-model="formData.question38" value="J"> 培训内容陈旧，缺乏前沿知识与信息</label>
          <label><input type="checkbox" v-model="formData.question38" value="K"> 培训内容过于广泛和综合，针对性不强</label>
          <label><input type="checkbox" v-model="formData.question38" value="L"> 培训内容与地方教学实际不相符</label>
          <label><input type="checkbox" v-model="formData.question38" value="M"> 有培训机会，领导不批准</label>
          <label><input type="checkbox" v-model="formData.question38" value="N"> 学校怕影响教育教学工作，派无关人员参加培训</label>
          <label><input type="checkbox" v-model="formData.question38" value="O"> 培训者专业能力有限</label>
          <label><input type="checkbox" v-model="formData.question38" value="P" @change="handleOtherChange('question38', 'question38_text')"> 其他问题</label>
          <input v-if="formData.question38.includes('P')" type="text" class="underline-input" v-model="formData.question38_text">
        </div>
      </div>
    </div>

    <!-- 第五部分 -->
    <div class="section">
      <h2 class="section-title">第五部分</h2>
      <p class="section-desc">说明：以下是关于心理健康教育教师教研的基本情况调查，请根据您的实际情况进行选择。</p>

      <div class="question" id="question39">
        <p class="question-text">39. 【单选】您本学期参加的校级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question39" value="A"> 无校级教研活动</label>
          <label><input type="radio" v-model="formData.question39" value="B"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question39" value="C"> 效果一般</label>
          <label><input type="radio" v-model="formData.question39" value="D"> 效果较好</label>
          <label><input type="radio" v-model="formData.question39" value="E"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question40">
        <p class="question-text">40. 【单选】您本学期参加的区县级教研活动效果如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question40" value="A"> 无区级教研活动</label>
          <label><input type="radio" v-model="formData.question40" value="B"> 完全没有效果</label>
          <label><input type="radio" v-model="formData.question40" value="C"> 效果一般</label>
          <label><input type="radio" v-model="formData.question40" value="D"> 效果较好</label>
          <label><input type="radio" v-model="formData.question40" value="E"> 效果很好</label>
        </div>
      </div>

      <div class="question" id="question41">
        <p class="question-text">41. 【单选】您学校所在区县是否配备了心理健康教育教研员？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question41" value="A"> 未配备</label>
          <label><input type="radio" v-model="formData.question41" value="B"> 配备，是兼职心理健康教育教研员</label>
          <label><input type="radio" v-model="formData.question41" value="C"> 配备，是专职心理健康教育教研员</label>
          <label><input type="radio" v-model="formData.question41" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question42">
        <p class="question-text">42. 【单选】本学年，您学校所在区县的心理健康教育教研员（含专职与兼职）是否到校指导过心理健康教育教学工作？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question42" value="A"> 没有指导过</label>
          <label><input type="radio" v-model="formData.question42" value="B"> 指导过，没帮助</label>
          <label><input type="radio" v-model="formData.question42" value="C"> 指导过，有帮助</label>
          <label><input type="radio" v-model="formData.question42" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question43">
        <p class="question-text">43. 【多选】您本学期参加过以下哪些级别的教研活动？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question43" value="A"> 国家级</label>
          <label><input type="checkbox" v-model="formData.question43" value="B"> 省级</label>
          <label><input type="checkbox" v-model="formData.question43" value="C"> 地市级</label>
          <label><input type="checkbox" v-model="formData.question43" value="D"> 区县级</label>
          <label><input type="checkbox" v-model="formData.question43" value="E"> 学区/学片区</label>
          <label><input type="checkbox" v-model="formData.question43" value="F"> 校级</label>
          <label><input type="checkbox" v-model="formData.question43" value="G"> 社会机构相关专业培训</label>
          <label><input type="checkbox" v-model="formData.question43" value="H" @change="handleOtherChange('question43', 'question43_text')"> 其他</label>
          <input v-if="formData.question43.includes('H')" type="text" class="underline-input" v-model="formData.question43_text">
        </div>
      </div>

      <div class="question" id="question44">
        <p class="question-text">44. 【多选】您近两年参加过的心理健康教育教研活动形式有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question44" value="A"> 集体备课</label>
          <label><input type="checkbox" v-model="formData.question44" value="B"> 优秀教师观摩课</label>
          <label><input type="checkbox" v-model="formData.question44" value="C"> 说课、议课、磨课、评课</label>
          <label><input type="checkbox" v-model="formData.question44" value="D"> 上公开课，示范课</label>
          <label><input type="checkbox" v-model="formData.question44" value="E"> 专题研讨</label>
          <label><input type="checkbox" v-model="formData.question44" value="F"> 报告、讲座</label>
          <label><input type="checkbox" v-model="formData.question44" value="G"> 校际交流</label>
          <label><input type="checkbox" v-model="formData.question44" value="H"> 网络远程研修</label>
          <label><input type="checkbox" v-model="formData.question44" value="I"> 同课异构</label>
          <label><input type="checkbox" v-model="formData.question44" value="J"> 优质课评比</label>
          <label><input type="checkbox" v-model="formData.question44" value="K" @change="handleOtherChange('question44', 'question44_text')"> 其他</label>
          <input v-if="formData.question44.includes('K')" type="text" class="underline-input" v-model="formData.question44_text">
        </div>
      </div>

      <div class="question" id="question45">
        <p class="question-text">45. 【多选】您认为对心理健康教育教学最有帮助的教研活动形式有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question45" value="A"> 集体备课</label>
          <label><input type="checkbox" v-model="formData.question45" value="B"> 优秀教师观摩课</label>
          <label><input type="checkbox" v-model="formData.question45" value="C"> 说课、议课、磨课、评课</label>
          <label><input type="checkbox" v-model="formData.question45" value="D"> 上公开课，示范课</label>
          <label><input type="checkbox" v-model="formData.question45" value="E"> 专题研讨</label>
          <label><input type="checkbox" v-model="formData.question45" value="F"> 报告、讲座</label>
          <label><input type="checkbox" v-model="formData.question45" value="G"> 校际交流</label>
          <label><input type="checkbox" v-model="formData.question45" value="H"> 网络远程研修</label>
          <label><input type="checkbox" v-model="formData.question45" value="I"> 同课异构</label>
          <label><input type="checkbox" v-model="formData.question45" value="J"> 优质课评比</label>
          <label><input type="checkbox" v-model="formData.question45" value="K" @change="handleOtherChange('question45', 'question45_text')"> 其他</label>
          <input v-if="formData.question45.includes('K')" type="text" class="underline-input" v-model="formData.question45_text">
        </div>
      </div>

      <div class="question" id="question46">
        <p class="question-text">46. 【多选】您近两年参加过的教研活动内容有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question46" value="A"> 从未参加</label>
          <label><input type="checkbox" v-model="formData.question46" value="B"> 学情分析</label>
          <label><input type="checkbox" v-model="formData.question46" value="C"> 教学内容分析</label>
          <label><input type="checkbox" v-model="formData.question46" value="D"> 教学活动设计和组织</label>
          <label><input type="checkbox" v-model="formData.question46" value="E"> 研讨课打磨</label>
          <label><input type="checkbox" v-model="formData.question46" value="F"> 教学问题解决</label>
          <label><input type="checkbox" v-model="formData.question46" value="G"> 教学方法改进</label>
          <label><input type="checkbox" v-model="formData.question46" value="H"> 教学资源的开发与利用</label>
          <label><input type="checkbox" v-model="formData.question46" value="I" @change="handleOtherChange('question46', 'question46_text')"> 其他</label>
          <input v-if="formData.question46.includes('I')" type="text" class="underline-input" v-model="formData.question46_text">
        </div>
      </div>

      <div class="question" id="question47">
        <p class="question-text">47. 【多选】您认为对心理健康教育教学最有帮助的教研活动内容有？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question47" value="A"> 学情分析</label>
          <label><input type="checkbox" v-model="formData.question47" value="B"> 教学内容分析</label>
          <label><input type="checkbox" v-model="formData.question47" value="C"> 教学活动设计和组织</label>
          <label><input type="checkbox" v-model="formData.question47" value="D"> 研讨课打磨</label>
          <label><input type="checkbox" v-model="formData.question47" value="E"> 教学问题解决</label>
          <label><input type="checkbox" v-model="formData.question47" value="F"> 教学方法改进</label>
          <label><input type="checkbox" v-model="formData.question47" value="G"> 教学资源的开发与利用</label>
          <label><input type="checkbox" v-model="formData.question47" value="H" @change="handleOtherChange('question47', 'question47_text')"> 其他</label>
          <input v-if="formData.question47.includes('H')" type="text" class="underline-input" v-model="formData.question47_text">
        </div>
      </div>

      <div class="question" id="question48">
        <p class="question-text">48. 【多选】您认为当前开展的心理健康教育教研活动存在什么问题？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question48" value="A"> 教研活动次数太少</label>
          <label><input type="checkbox" v-model="formData.question48" value="B"> 教研活动次数太多</label>
          <label><input type="checkbox" v-model="formData.question48" value="C"> 每次教研活动时间太短</label>
          <label><input type="checkbox" v-model="formData.question48" value="D"> 每次教研活动时间太长</label>
          <label><input type="checkbox" v-model="formData.question48" value="E"> 教研活动大多为了落实学校行政管理事务</label>
          <label><input type="checkbox" v-model="formData.question48" value="F"> 教研活动多围绕教研组日常事务开展</label>
          <label><input type="checkbox" v-model="formData.question48" value="G"> 教研活动缺乏实践的针对性</label>
          <label><input type="checkbox" v-model="formData.question48" value="H"> 教研主题之间缺乏关联性</label>
          <label><input type="checkbox" v-model="formData.question48" value="I"> 教研活动有发言无交流</label>
          <label><input type="checkbox" v-model="formData.question48" value="J"> 教师大多时候作为听众，被动参与</label>
          <label><input type="checkbox" v-model="formData.question48" value="K"> 教研活动的总结质量较低</label>
          <label><input type="checkbox" v-model="formData.question48" value="L"> 教研活动与工作安排冲突</label>
          <label><input type="checkbox" v-model="formData.question48" value="M" @change="handleOtherChange('question48', 'question48_text')"> 其他问题</label>
          <input v-if="formData.question48.includes('M')" type="text" class="underline-input" v-model="formData.question48_text">
        </div>
      </div>
    </div>

    <!-- 第六部分 -->
    <div class="section">
      <h2 class="section-title">第六部分</h2>
      <p class="section-desc">说明：以下是关于您对教育政策及宏观教育状况看法的调查，请根据您的实际情况进行选择。</p>

      <div class="question" id="question49">
        <p class="question-text">49. 【单选】您对当前教育评价改革（如减少考试排名）的态度是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question49" value="A"> 非常支持</label>
          <label><input type="radio" v-model="formData.question49" value="B"> 支持但有顾虑</label>
          <label><input type="radio" v-model="formData.question49" value="C"> 反对</label>
          <label><input type="radio" v-model="formData.question49" value="D"> 不确定</label>
        </div>
      </div>

      <div class="question" id="question50">
        <p class="question-text">50. 您对当前我省学校心理健康教育发展有哪些可操作建议？</p>
        <div class="input-group-inline">
          <textarea class="textarea-input" v-model="formData.question50" rows="4" style="width: 100%; border: 1px solid #ccc; padding: 10px;"></textarea>
        </div>
      </div>
    </div>

    <div class="submit-section">
      <el-button type="primary" class="submit-btn" :loading="isSubmitting" :disabled="isSubmitting" @click="submitForm">提交问卷</el-button>
    </div>

    <div class="ending">
      <p>感谢您的配合！</p>
    </div>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Test34',
  data() {
    return {
      username: '',
      isSubmitting: false,
      formData: {
        // 第一部分
        question1: '',
        question2: '',
        question3: '',
        question4: '',
        question5: '',
        question6: '',
        question7: '',
        question8: '',
        question9: '',
        question10: '',
        question11: '',
        question12: '',
        question13: '',
        
        // 第二部分
        question14: '', question14_text: '',
        question15: '',
        question16: [], question16_text: '',
        question17: [], question17_text: '',
        question18: [], question18_text: '',
        question19: [], question19_text: '',
        question20: [], question20_text: '',

        // 第三部分
        question21: '',
        question22: '',
        question23: [], question23_text: '',
        question24: [], question24_text: '',
        question25: [],
        question26: '',
        question27: '',
        question28: '',
        question29: '',
        question30: '',

        // 第四部分
        question31: '',
        question32: '',
        question33: [], question33_text: '',
        question34: [], question34_text: '',
        // part4_q22 skipped
        question35: [], question35_text: '',
        question36: [], question36_text: '',
        question37: [], question37_text: '',
        question38: [], question38_text: '',

        // 第五部分
        question39: '',
        question40: '',
        question41: '',
        question42: '',
        question43: [], question43_text: '',
        question44: [], question44_text: '',
        question45: [], question45_text: '',
        question46: [], question46_text: '',
        question47: [], question47_text: '',
        question48: [], question48_text: '',

        // 第六部分
        question49: '',
        question50: ''
      }
    }
  },
  computed: {
    isFormValid() {
      const fd = this.formData;
      const checkStr = key => typeof fd[key] === 'string' ? fd[key].trim().length > 0 : !!fd[key];
      const checkArr = key => Array.isArray(fd[key]) && fd[key].length > 0;

      const requiredSingles = [
        'question1','question2','question3','question4','question5','question6','question7','question8','question9','question10','question11','question12','question13',
        'question14','question15','question21','question22','question26','question27','question28','question29','question30','question31','question32','question39','question40','question41','question42','question49','question50'
      ];
      for (const k of requiredSingles) { if (!checkStr(k)) return false; }

      const requiredArrays = [
        'question16','question17','question18','question19','question20','question23','question24','question25','question33','question34','question35','question36','question37','question38','question43','question44','question45','question46','question47','question48'
      ];
      for (const k of requiredArrays) { if (!checkArr(k)) return false; }

      if (fd.question14 === 'B' && !checkStr('question14_text')) return false;
      if (fd.question16.includes('I') && !checkStr('question16_text')) return false;
      if (fd.question17.includes('H') && !checkStr('question17_text')) return false;
      if (fd.question18.includes('I') && !checkStr('question18_text')) return false;
      if (fd.question19.includes('M') && !checkStr('question19_text')) return false;
      if (fd.question20.includes('G') && !checkStr('question20_text')) return false;
      if (fd.question23.includes('H') && !checkStr('question23_text')) return false;
      if (fd.question24.includes('F') && !checkStr('question24_text')) return false;
      if (fd.question33.includes('H') && !checkStr('question33_text')) return false;
      if (fd.question34.includes('H') && !checkStr('question34_text')) return false;
      if (fd.question35.includes('H') && !checkStr('question35_text')) return false;
      if (fd.question36.includes('G') && !checkStr('question36_text')) return false;
      if (fd.question37.includes('I') && !checkStr('question37_text')) return false;
      if (fd.question38.includes('P') && !checkStr('question38_text')) return false;
      if (fd.question43.includes('H') && !checkStr('question43_text')) return false;
      if (fd.question44.includes('K') && !checkStr('question44_text')) return false;
      if (fd.question45.includes('K') && !checkStr('question45_text')) return false;
      if (fd.question46.includes('I') && !checkStr('question46_text')) return false;
      if (fd.question47.includes('H') && !checkStr('question47_text')) return false;
      if (fd.question48.includes('M') && !checkStr('question48_text')) return false;

      return true;
    }
  },
  mounted() {
    this.checkAuth();
    this.loadFromCache();
  },
  methods: {
    checkAuth() {
      const username = localStorage.getItem('username');
      if (!username) {
        this.$router.push('/');
        return;
      }
      this.username = username;
    },
    handleLogout() {
      localStorage.clear();
      this.$router.push('/');
    },
    loadFromCache() {
      const cached = localStorage.getItem('questionnaire_cache_test34_' + this.username);
      if (cached) {
        try {
          const parsed = JSON.parse(cached);
          Object.keys(parsed).forEach(key => {
            if (this.formData[key] !== undefined) {
              this.formData[key] = parsed[key];
            }
          });
        } catch (e) {
          console.error("Failed to load cache", e);
        }
      }
    },
    handleOtherChange(questionKey, textKey) {
      // 通用处理"其他"选项文本清空逻辑
      // 需根据具体选项值调整，这里简单假设最后一个选项是其他
      // 实际逻辑在模板中已经通过v-if控制显示，这里主要是清理数据
      // 为简化，不做严格清理，提交时处理即可
    },
    findFirstErrorField() {
      const fd = this.formData;
      const checkStr = key => typeof fd[key] === 'string' ? fd[key].trim().length > 0 : !!fd[key];
      const checkArr = key => Array.isArray(fd[key]) && fd[key].length > 0;
      
      for (let i = 1; i <= 50; i++) {
        const key = `question${i}`;
        if (fd[key] === undefined) continue;
        
        let isValid = true;
        if (Array.isArray(fd[key])) {
          isValid = checkArr(key);
        } else {
          if (!checkStr(key)) {
             isValid = false;
          } else {
             if (key === 'question14' && fd.question14 === 'B' && !checkStr('question14_text')) isValid = false;
          }
        }
        
        if (isValid && Array.isArray(fd[key])) {
             if (key === 'question16' && fd.question16.includes('I') && !checkStr('question16_text')) isValid = false;
             if (key === 'question17' && fd.question17.includes('H') && !checkStr('question17_text')) isValid = false;
             if (key === 'question18' && fd.question18.includes('I') && !checkStr('question18_text')) isValid = false;
             if (key === 'question19' && fd.question19.includes('M') && !checkStr('question19_text')) isValid = false;
             if (key === 'question20' && fd.question20.includes('G') && !checkStr('question20_text')) isValid = false;
             if (key === 'question23' && fd.question23.includes('H') && !checkStr('question23_text')) isValid = false;
             if (key === 'question24' && fd.question24.includes('F') && !checkStr('question24_text')) isValid = false;
             if (key === 'question33' && fd.question33.includes('H') && !checkStr('question33_text')) isValid = false;
             if (key === 'question34' && fd.question34.includes('H') && !checkStr('question34_text')) isValid = false;
             if (key === 'question35' && fd.question35.includes('H') && !checkStr('question35_text')) isValid = false;
             if (key === 'question36' && fd.question36.includes('G') && !checkStr('question36_text')) isValid = false;
             if (key === 'question37' && fd.question37.includes('I') && !checkStr('question37_text')) isValid = false;
             if (key === 'question38' && fd.question38.includes('P') && !checkStr('question38_text')) isValid = false;
             if (key === 'question43' && fd.question43.includes('H') && !checkStr('question43_text')) isValid = false;
             if (key === 'question44' && fd.question44.includes('K') && !checkStr('question44_text')) isValid = false;
             if (key === 'question45' && fd.question45.includes('K') && !checkStr('question45_text')) isValid = false;
             if (key === 'question46' && fd.question46.includes('I') && !checkStr('question46_text')) isValid = false;
             if (key === 'question47' && fd.question47.includes('H') && !checkStr('question47_text')) isValid = false;
             if (key === 'question48' && fd.question48.includes('M') && !checkStr('question48_text')) isValid = false;
        }

        if (!isValid) return key;
      }
      return null;
    },
    async submitForm() {
      localStorage.setItem('questionnaire_cache_test34_' + this.username, JSON.stringify(this.formData));

      if (!this.isFormValid) {
        this.$message.warning('请填写完整问卷');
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
      try {
        const submitData = {
          username: this.username,
          ...this.formData
        };
        
        const processedData = {};
        Object.keys(submitData).forEach(key => {
          const val = submitData[key];
          if (Array.isArray(val)) {
            processedData[key] = val.join(',');
          } else {
            processedData[key] = val;
          }
        });

        const res = await request.post('/test34/submit', processedData);
        if (res.code === 200 || res.success) {
           this.$message.success('提交成功');
           localStorage.clear();
           this.$router.push("/");
        } else {
           this.$message.error(res.message || '提交失败');
        }
      } catch (error) {
        console.error(error);
        this.$message.error('提交出错，请稍后重试');
      } finally {
        this.isSubmitting = false;
      }
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('questionnaire_cache_test34_' + this.username, JSON.stringify(val));
      },
      deep: true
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

.subsection-title {
  font-size: 16px;
  color: #555;
  margin-top: 20px;
  margin-bottom: 10px;
  font-weight: bold;
  background-color: #f0f0f0;
  padding: 8px;
  border-left: 3px solid #667eea;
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

.underline-input {
  border: none;
  border-bottom: 1px solid #333;
  outline: none;
  background: transparent;
  width: 200px;
  padding: 0 5px;
  margin-left: 10px;
}

.underline-input:focus {
  border-bottom-color: #009FCC;
}

.input-group-inline {
  display: flex;
  gap: 20px;
  align-items: center;
  flex-wrap: wrap;
}

.textarea-input {
  width: 100%;
  padding: 10px;
  border: 1px solid #ddd;
  border-radius: 4px;
  resize: vertical;
  font-family: inherit;
}
.textarea-input:focus {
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
