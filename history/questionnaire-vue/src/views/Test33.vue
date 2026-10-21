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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-体育教师</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！诚挚感谢您在百忙之中抽出宝贵时间参与本次义务教育质量监测问卷调查。本问卷旨在全面了解我省体育教师的教育教学状况及专业发展需求，为进一步优化教师支持政策、提升教育质量提供参考。问卷所有问题均无对错之分，您的回答将受到严格保密，仅作整体分析使用，不会对您个人产生任何影响。恳请您根据实际情况和真实感受填写。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;再次感谢您的支持与合作！</p>
      </div>
    </div>

    <!-- 第一部分 基本信息 -->
    <div class="section">
      <h2 class="section-title">基本信息</h2>
      
      <div class="question" id="question1">
        <p class="question-text">1. 您的性别：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question1" value="A"> 男</label>
          <label><input type="radio" v-model="formData.question1" value="B"> 女</label>
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 年龄：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question2" value="A"> 29岁及以下</label>
          <label><input type="radio" v-model="formData.question2" value="B"> 30-39岁</label>
          <label><input type="radio" v-model="formData.question2" value="C"> 40-49岁</label>
          <label><input type="radio" v-model="formData.question2" value="D"> 50岁及以上</label>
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
        <p class="question-text">5. 学历：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question5" value="A"> 专科及以下</label>
          <label><input type="radio" v-model="formData.question5" value="B"> 本科</label>
          <label><input type="radio" v-model="formData.question5" value="C"> 硕士研究生</label>
          <label><input type="radio" v-model="formData.question5" value="D"> 博士研究生</label>
        </div>
      </div>

      <div class="question" id="question6">
        <p class="question-text">6. 在学校的身份：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question6" value="A"> 在编教师</label>
          <label><input type="radio" v-model="formData.question6" value="B"> 临聘教师</label>
        </div>
      </div>
    </div>

    <!-- 一、体育教学与体育教师工作状况 -->
    <div class="section">
      <h2 class="section-title">一、体育教学与体育教师工作状况</h2>

      <h3 class="subsection-title">（一） 体育课程开设</h3>
      <div class="question" id="question7">
        <p class="question-text">7. 本学期，您授课班级的体育课每周安排多少课时？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 0节</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 1节</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 2节</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 3节</label>
          <label><input type="radio" v-model="formData.question7" value="E"> 4节及以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 您是否了解并落实《义务教育体育与健康课程标准》中提出的“教会、勤练、常赛”要求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 完全了解并落实</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 基本了解并落实</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 了解但落实有限</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 不太了解</label>
          <label><input type="radio" v-model="formData.question8" value="E"> 完全不了解</label>
        </div>
      </div>

      <h3 class="subsection-title">（二） 健康教育课程</h3>
      <div class="question" id="question9">
        <p class="question-text">9. 你们学校是怎样上健康教育课的？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"> 有专门的健康教育课</label>
          <label><input type="radio" v-model="formData.question9" value="B"> 内容包含在体育课里</label>
          <label><input type="radio" v-model="formData.question9" value="C"> 内容包含在其他课里</label>
          <label><input type="radio" v-model="formData.question9" value="D"> 没上过</label>
        </div>
      </div>

      <h3 class="subsection-title">（三）体育教学方式</h3>
      <div class="question" id="question10">
        <p class="question-text">10. 在体育教学中，您做到“有讲解、有示范、有指导”地教授体育运动项目的情况是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question10" value="A"> 总是能</label>
          <label><input type="radio" v-model="formData.question10" value="B"> 经常能</label>
          <label><input type="radio" v-model="formData.question10" value="C"> 有时能</label>
          <label><input type="radio" v-model="formData.question10" value="D"> 很少能</label>
          <label><input type="radio" v-model="formData.question10" value="E"> 不能</label>
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 您在体育课教学中使用信息技术的频率是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question11" value="A"> 不使用</label>
          <label><input type="radio" v-model="formData.question11" value="B"> 很少使用</label>
          <label><input type="radio" v-model="formData.question11" value="C"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question11" value="D"> 经常使用</label>
        </div>
      </div>

      <h3 class="subsection-title">（四）教师工作感受</h3>
      <div class="question" id="question12">
        <p class="question-text">12. 您对体育教师这一职业的认同感如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question12" value="A"> 很认同</label>
          <label><input type="radio" v-model="formData.question12" value="B"> 比较认同</label>
          <label><input type="radio" v-model="formData.question12" value="C"> 一般</label>
          <label><input type="radio" v-model="formData.question12" value="D"> 不太认同</label>
          <label><input type="radio" v-model="formData.question12" value="E"> 很不认同</label>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">13. 您是否愿意继续从事体育教师工作？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question13" value="A"> 很愿意</label>
          <label><input type="radio" v-model="formData.question13" value="B"> 比较愿意</label>
          <label><input type="radio" v-model="formData.question13" value="C"> 一般</label>
          <label><input type="radio" v-model="formData.question13" value="D"> 不太愿意</label>
          <label><input type="radio" v-model="formData.question13" value="E"> 很不愿意</label>
        </div>
      </div>

      <h3 class="subsection-title">（五）学校支持</h3>
      <div class="question" id="question14">
        <p class="question-text">14. 本学期，校长（或主管副校长）到您的体育课上听（看）课的情况？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question14" value="A"> 0次</label>
          <label><input type="radio" v-model="formData.question14" value="B"> 1次</label>
          <label><input type="radio" v-model="formData.question14" value="C"> 2次</label>
          <label><input type="radio" v-model="formData.question14" value="D"> 3次</label>
          <label><input type="radio" v-model="formData.question14" value="E"> 4次</label>
          <label><input type="radio" v-model="formData.question14" value="F"> 5次</label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">15. 近一年来，学校用于体育方面的年度经费总体变化趋势是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question15" value="A"> 大幅度增加</label>
          <label><input type="radio" v-model="formData.question15" value="B"> 有所增加</label>
          <label><input type="radio" v-model="formData.question15" value="C"> 基本不变</label>
          <label><input type="radio" v-model="formData.question15" value="D"> 有所减少</label>
          <label><input type="radio" v-model="formData.question15" value="E"> 大幅度减少</label>
        </div>
      </div>

      <div class="question" id="question16">
        <p class="question-text">16. 本学期，学校校务会讨论体育教学工作的次数是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question16" value="A"> 0次</label>
          <label><input type="radio" v-model="formData.question16" value="B"> 1次</label>
          <label><input type="radio" v-model="formData.question16" value="C"> 2次</label>
          <label><input type="radio" v-model="formData.question16" value="D"> 3次</label>
          <label><input type="radio" v-model="formData.question16" value="E"> 4次</label>
          <label><input type="radio" v-model="formData.question16" value="F"> 5次及以上</label>
        </div>
      </div>

      <div class="question" id="question17">
        <p class="question-text">17. 您认为，当前影响学校体育教学工作顺利开展的主要障碍有哪些？（可多选）</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question17" value="A"> 师资不足</label>
          <label><input type="checkbox" v-model="formData.question17" value="B"> 运动场地不足</label>
          <label><input type="checkbox" v-model="formData.question17" value="C"> 体育器材不足</label>
          <label><input type="checkbox" v-model="formData.question17" value="D"> 经费投入不足</label>
          <label><input type="checkbox" v-model="formData.question17" value="E"> 被其他主科挤占时间</label>
          <label><input type="checkbox" v-model="formData.question17" value="F"> 担心学生运动安全</label>
          <label class="other-option">
            <input type="checkbox" v-model="formData.question17" value="G" @change="handleOtherChange('question17', 'G', 'question17_text')">
            其他（请注明）
            <input v-if="formData.question17.includes('G')" type="text" class="underline-input" v-model="formData.question17_text">
          </label>
        </div>
      </div>
    </div>

    <!-- 二、学校体育卫生工作状况 -->
    <div class="section">
      <h2 class="section-title">二、学校体育卫生工作状况</h2>

      <h3 class="subsection-title">（一） 校内体育活动</h3>
      <div class="question" id="question18">
        <p class="question-text">18. 您所在学校是否每天都安排大课间体育活动？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question18" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question18" value="B"> 否</label>
        </div>
      </div>

      <div class="question" id="question19">
        <p class="question-text">19. 您所在学校是否开设了体育兴趣小组、社团或俱乐部等活动？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question19" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question19" value="B"> 否</label>
        </div>
      </div>

      <div class="question" id="question20">
        <p class="question-text">20. 学校是否建立了班级、年级、校级体育竞赛体系？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question20" value="A"> 是，已常态化开展</label>
          <label><input type="radio" v-model="formData.question20" value="B"> 是，但开展不规律</label>
          <label><input type="radio" v-model="formData.question20" value="C"> 部分建立</label>
          <label><input type="radio" v-model="formData.question20" value="D"> 尚未建立</label>
        </div>
      </div>

      <div class="question" id="question21">
        <p class="question-text">21. 学校是否建立学生体质健康档案并定期向家长反馈？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question21" value="A"> 是，定期反馈</label>
          <label><input type="radio" v-model="formData.question21" value="B"> 是，但反馈不规律</label>
          <label><input type="radio" v-model="formData.question21" value="C"> 有档案但不反馈</label>
          <label><input type="radio" v-model="formData.question21" value="D"> 未建立档案</label>
        </div>
      </div>

      <div class="question" id="question22">
        <p class="question-text">22. 学校是否将学生体质健康水平纳入教师绩效考核？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question22" value="A"> 是，重要指标</label>
          <label><input type="radio" v-model="formData.question22" value="B"> 是，但比重较小</label>
          <label><input type="radio" v-model="formData.question22" value="C"> 未纳入</label>
          <label><input type="radio" v-model="formData.question22" value="D"> 不清楚</label>
        </div>
      </div>

      <div class="question" id="question23">
        <p class="question-text">23. 学校是否将体育工作成效纳入校长年度考核？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question23" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question23" value="B"> 否</label>
          <label><input type="radio" v-model="formData.question23" value="C"> 不清楚</label>
        </div>
      </div>

      <h3 class="subsection-title">（二） 体育设施保障</h3>
      <div class="question" id="question24">
        <p class="question-text">24. 您认为，学校现有的体育器材配置情况如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question24" value="A"> 超过《小学/中学体育器材设备配备目录》标准</label>
          <label><input type="radio" v-model="formData.question24" value="B"> 达到《小学/中学体育器材设备配备目录》标准</label>
          <label><input type="radio" v-model="formData.question24" value="C"> 接近《小学/中学体育器材设备配备目录》标准</label>
          <label><input type="radio" v-model="formData.question24" value="D"> 与《小学/中学体育器材设备配备目录》标准相差很远</label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 学校对体育器材和设备进行维护和更新的情况如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question25" value="A"> 定期维护和更新</label>
          <label><input type="radio" v-model="formData.question25" value="B"> 出现损坏时维修或更新</label>
          <label><input type="radio" v-model="formData.question25" value="C"> 没有维护和更新</label>
        </div>
      </div>

      <div class="question" id="question26">
        <p class="question-text">26. 学校对运动场地和运动设施进行排查整修的情况如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question26" value="A"> 定期排查整修</label>
          <label><input type="radio" v-model="formData.question26" value="B"> 出现损坏或事故时整修</label>
          <label><input type="radio" v-model="formData.question26" value="C"> 没有排查和整修</label>
        </div>
      </div>

      <h3 class="subsection-title">（三） 医疗卫生</h3>
      <div class="question" id="question27">
        <p class="question-text">27. 学校安排做眼保健操的情况如何？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question27" value="A"> 每天2次</label>
          <label><input type="radio" v-model="formData.question27" value="B"> 每天1次</label>
          <label><input type="radio" v-model="formData.question27" value="C"> 几天1次</label>
          <label><input type="radio" v-model="formData.question27" value="D"> 从不安排</label>
        </div>
      </div>

      <div class="question" id="question28">
        <p class="question-text">28. 学校每年组织学生视力检查的次数是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question28" value="A"> 0次</label>
          <label><input type="radio" v-model="formData.question28" value="B"> 1次</label>
          <label><input type="radio" v-model="formData.question28" value="C"> 2次</label>
          <label><input type="radio" v-model="formData.question28" value="D"> 3次及以上</label>
        </div>
      </div>

      <div class="question" id="question29">
        <p class="question-text">29. 学校每年组织学生健康体检的次数是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question29" value="A"> 0次</label>
          <label><input type="radio" v-model="formData.question29" value="B"> 1次</label>
          <label><input type="radio" v-model="formData.question29" value="C"> 2次</label>
          <label><input type="radio" v-model="formData.question29" value="D"> 3次及以上</label>
        </div>
      </div>

      <div class="question" id="question30">
        <p class="question-text">30. 学校是否配有医务室？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question30" value="A"> 是</label>
          <label><input type="radio" v-model="formData.question30" value="B"> 否</label>
        </div>
      </div>

      <h3 class="subsection-title">（四）习惯督促</h3>
      <div class="question" id="question31">
        <p class="question-text">31. 您是否经常督促学生进行体育锻炼？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question31" value="A"> 总是</label>
          <label><input type="radio" v-model="formData.question31" value="B"> 经常</label>
          <label><input type="radio" v-model="formData.question31" value="C"> 有时</label>
          <label><input type="radio" v-model="formData.question31" value="D"> 很少</label>
          <label><input type="radio" v-model="formData.question31" value="E"> 从不</label>
        </div>
      </div>

      <div class="question" id="question32">
        <p class="question-text">32. 您是否经常督促学生参加课外体育活动？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question32" value="A"> 总是</label>
          <label><input type="radio" v-model="formData.question32" value="B"> 经常</label>
          <label><input type="radio" v-model="formData.question32" value="C"> 有时</label>
          <label><input type="radio" v-model="formData.question32" value="D"> 很少</label>
          <label><input type="radio" v-model="formData.question32" value="E"> 从不</label>
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33. 您是否经常督促学生养成良好的饮食与睡眠习惯？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question33" value="A"> 总是</label>
          <label><input type="radio" v-model="formData.question33" value="B"> 经常</label>
          <label><input type="radio" v-model="formData.question33" value="C"> 有时</label>
          <label><input type="radio" v-model="formData.question33" value="D"> 很少</label>
          <label><input type="radio" v-model="formData.question33" value="E"> 从不</label>
        </div>
      </div>
    </div>

    <!-- 三、教师发展 -->
    <div class="section">
      <h2 class="section-title">三、教师发展</h2>

      <div class="question" id="question34">
        <p class="question-text">34. 您接受过正规、操作规范的急救培训，如心肺复苏等。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question34" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question34" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question34" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question34" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question34" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question35">
        <p class="question-text">35. 您所在学校体育教师的岗位编制是否充足？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question35" value="A"> 编制充足</label>
          <label><input type="radio" v-model="formData.question35" value="B"> 基本充足</label>
          <label><input type="radio" v-model="formData.question35" value="C"> 编制紧张</label>
          <label><input type="radio" v-model="formData.question35" value="D"> 严重缺编</label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 近三年，您是否参加过区县级及以上的体育教师专项培训？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question36" value="A"> 是，多次参加</label>
          <label><input type="radio" v-model="formData.question36" value="B"> 是，参加过1次</label>
          <label><input type="radio" v-model="formData.question36" value="C"> 未参加</label>
          <label><input type="radio" v-model="formData.question36" value="D"> 无相关培训机会</label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 您认为当前体育教师培训的内容是否满足教学需求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question37" value="A"> 完全满足</label>
          <label><input type="radio" v-model="formData.question37" value="B"> 基本满足</label>
          <label><input type="radio" v-model="formData.question37" value="C"> 一般</label>
          <label><input type="radio" v-model="formData.question37" value="D"> 不太满足</label>
          <label><input type="radio" v-model="formData.question37" value="E"> 完全不满足</label>
        </div>
      </div>
    </div>

    <!-- 提交按钮 -->
    <div class="submit-section">
      <el-button type="primary" class="submit-btn" @click="submitForm" :disabled="isSubmitting" :loading="isSubmitting">提交问卷</el-button>
    </div>

    <!-- 结束语 -->
    <div class="ending">
      <p>真诚地感谢您的合作！</p>
    </div>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Test33',
  data() {
    return {
      username: '',
      isSubmitting: false,
      formData: {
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
        question14: '',
        question15: '',
        question16: '',
        question17: [], question17_text: '',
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
        question28: '',
        question29: '',
        question30: '',
        question31: '',
        question32: '',
        question33: '',
        question34: '',
        question35: '',
        question36: '',
        question37: ''
      }
    };
  },
  mounted() {
    this.checkAuth();
    this.loadFromCache();
  },
  watch: {
    formData: {
      handler(newVal) {
        if (this.username) {
          localStorage.setItem('test33_cache_' + this.username, JSON.stringify(newVal));
        }
      },
      deep: true
    }
  },
  computed: {
    isFormValid() {
      // Basic validation
      for (const key in this.formData) {
        if (key.endsWith('_text')) {
          const parentKey = key.replace('_text', '');
          const mapping = {
            'question17': 'G'
          };
          const requiredVal = mapping[parentKey];
          if (requiredVal && this.formData[parentKey].includes(requiredVal)) {
            if (!this.formData[key] || String(this.formData[key]).trim() === '') return false;
          }
          continue;
        }
        
        const val = this.formData[key];
        if (Array.isArray(val)) {
           // Array fields must not be empty
           if (val.length === 0) return false;
        } else {
           if (!val || String(val).trim() === '') return false;
        }
      }
      return true;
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
      const cached = localStorage.getItem('test33_cache_' + this.username);
      if (cached) {
        try {
          const parsed = JSON.parse(cached);
          this.formData = { ...this.formData, ...parsed };
        } catch (e) {
          console.error("Failed to load cache", e);
        }
      }
    },
    handleOtherChange(questionKey, val, textKey) {
      if (!this.formData[questionKey].includes(val)) {
        this.formData[textKey] = '';
      }
    },
    findFirstErrorField() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;
      const isArrEmpty = (val) => !Array.isArray(val) || val.length === 0;

      for (let i = 1; i <= 37; i++) {
        const key = `question${i}`;
        if (fd[key] === undefined) continue;

        if (Array.isArray(fd[key])) {
          if (isArrEmpty(fd[key])) return key;
          // Check "Other"
          if (key === 'question17' && fd.question17.includes('G') && isEmpty(fd.question17_text)) return key;
        } else {
          if (isEmpty(fd[key])) return key;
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
      
      // Convert arrays to strings
      ['question17'].forEach(k => {
        if (Array.isArray(submitData[k])) submitData[k] = submitData[k].join(',');
      });

      this.isSubmitting = true;
      request.post("/test33/submit", submitData).then(res => {
        if (res.code === 200) {
          this.$message.success("提交成功");
          localStorage.clear();
          this.$router.push("/");
        } else {
          this.$message.error(res.message || "提交失败");
        }
      }).finally(() => this.isSubmitting = false);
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

.other-option {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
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
