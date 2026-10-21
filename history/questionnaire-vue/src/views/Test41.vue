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
      <h1 class="title">贵州省2025年义务教育质量监测教师问卷-九年级数学</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的老师：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！感谢您能抽出时间对我们的问卷进行作答。本问卷旨在全面了解我省九年级数学教师的教育教学实践状况与专业发展需求。您的回答没有对错之分，不会对您产生任何不良影响，请按照您的真实想法和实际情况作答。</p>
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

    <!-- 第二部分 -->
    <div class="section">
      <h2 class="section-title">第二部分 九年级数学教育教学状况</h2>

      <div class="question" id="question7">
        <p class="question-text">7. 您的最高学历是：</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question7" value="A"> 中专以下</label>
          <label><input type="radio" v-model="formData.question7" value="B"> 中专</label>
          <label><input type="radio" v-model="formData.question7" value="C"> 大专</label>
          <label><input type="radio" v-model="formData.question7" value="D"> 本科</label>
          <label><input type="radio" v-model="formData.question7" value="E"> 硕士</label>
          <label><input type="radio" v-model="formData.question7" value="F"> 硕士以上</label>
        </div>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 您所在学校初中数学每周规定的课时数，是否符合国家课程标准要求？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question8" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question8" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question8" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question8" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question8" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 您每周布置数学书面作业的次数大约是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question9" value="A"> 1-2次</label>
          <label><input type="radio" v-model="formData.question9" value="B"> 3-4次</label>
          <label><input type="radio" v-model="formData.question9" value="C"> 5-6次</label>
          <label><input type="radio" v-model="formData.question9" value="D"> 7次及以上</label>
        </div>
      </div>

      <div class="question" id="question10">
        <p class="question-text">10. 您布置的数学作业内容是否进行分层设计（如针对不同水平学生设计不同难度作业）？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question10" value="A"> 每次都分层</label>
          <label><input type="radio" v-model="formData.question10" value="B"> 经常分层</label>
          <label><input type="radio" v-model="formData.question10" value="C"> 偶尔分层</label>
          <label><input type="radio" v-model="formData.question10" value="D"> 从不分层</label>
        </div>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 您布置的数学作业中是否包含探究性或实践性作业（如测量物体体积、统计家庭开支等）？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question11" value="A"> 每次都包含</label>
          <label><input type="radio" v-model="formData.question11" value="B"> 经常包含</label>
          <label><input type="radio" v-model="formData.question11" value="C"> 偶尔包含</label>
          <label><input type="radio" v-model="formData.question11" value="D"> 从不包含</label>
        </div>
      </div>

      <div class="question" id="question12">
        <p class="question-text">12. 您是否会对学生的数学作业进行个性化反馈？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question12" value="A"> 每次都反馈</label>
          <label><input type="radio" v-model="formData.question12" value="B"> 经常反馈</label>
          <label><input type="radio" v-model="formData.question12" value="C"> 偶尔反馈</label>
          <label><input type="radio" v-model="formData.question12" value="D"> 从不反馈</label>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">13. 您在教学中是否以“学生思维发展”为核心？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question13" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question13" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question13" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question13" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question13" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question14">
        <p class="question-text">14. 您是否认同数学核心素养（逻辑推理、数学建模、直观想象等）的培养目标，并在教学中落实？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question14" value="A"> 完全认同并积极落实</label>
          <label><input type="radio" v-model="formData.question14" value="B"> 基本认同，偶尔落实</label>
          <label><input type="radio" v-model="formData.question14" value="C"> 不太认同，很少落实</label>
          <label><input type="radio" v-model="formData.question14" value="D"> 完全不认同，从不落实</label>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">15. 您是否会在数学教学中融入数学文化（如介绍数学家故事、数学史知识）？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question15" value="A"> 每次教学都融入</label>
          <label><input type="radio" v-model="formData.question15" value="B"> 经常融入</label>
          <label><input type="radio" v-model="formData.question15" value="C"> 偶尔融入</label>
          <label><input type="radio" v-model="formData.question15" value="D"> 从不融入</label>
        </div>
      </div>

      <div class="question" id="question16">
        <p class="question-text">16. 您会在数学课中经常开展合作学习活动。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question16" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question16" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question16" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question16" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question16" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question17">
        <p class="question-text">17. 您通常以活动为媒介，促进学生间的交流讨论，如小组互助、小组竞赛等。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question17" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question17" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question17" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question17" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question17" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question18">
        <p class="question-text">18. 您会鼓励学生对教材中的例题、解题方法提出质疑，并通过启发、小组探究培养学生的逻辑推理与综合应用能力。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question18" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question18" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question18" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question18" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question18" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question19">
        <p class="question-text">19. 您会经常在课前、课中、课后布置一些开放性、探究性和创新性的作业内容。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question19" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question19" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question19" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question19" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question19" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question20">
        <p class="question-text">20. 您是否采用过项目式教学（如让学生以小组为单位完成“校园垃圾分类数据统计与分析”项目）？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question20" value="A"> 经常采用</label>
          <label><input type="radio" v-model="formData.question20" value="B"> 偶尔采用</label>
          <label><input type="radio" v-model="formData.question20" value="C"> 很少采用</label>
          <label><input type="radio" v-model="formData.question20" value="D"> 从未采用</label>
        </div>
      </div>

      <div class="question" id="question21">
        <p class="question-text">21. 在数学思想方法（如分类讨论、数形结合）教学中，您主要通过讲解典型例题的方式，帮助学生理解应用。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question21" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question21" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question21" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question21" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question21" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question22">
        <p class="question-text">22. 在九年级重点知识（如二次函数、圆的综合应用）时，您会采用多种教学方法（如自主探究、小组合作、中考真题拆解）。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question22" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question22" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question22" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question22" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question22" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question23">
        <p class="question-text">23. 您认为课堂导入应包含激发学生兴趣、新旧知识联系以及提高课堂效率等多方面。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question23" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question23" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question23" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question23" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question23" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question24">
        <p class="question-text">24. 您在制定教学目标时，会结合九年级学生的数学基础、中考考纲、课程标准及教参综合设计。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question24" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question24" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question24" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question24" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question24" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question25">
        <p class="question-text">25. 您能从单元整体角度思考教学目标和教学重难点，注重学生结构性知识的掌握。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question25" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question25" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question25" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question25" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question25" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question26">
        <p class="question-text">26. 设计整体教学方案时，您会认真思考如何让学生更容易地吸收所教内容。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question26" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question26" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question26" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question26" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question26" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question27">
        <p class="question-text">27. 您的数学课堂大多时间用于逐题讲解、逐知识点串讲，帮助学生掌握内容。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question27" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question27" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question27" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question27" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question27" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question28">
        <p class="question-text">28. 在教学课堂中，您会经常开展小组评比活动，给予学生展示解题思路的机会。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question28" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question28" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question28" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question28" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question28" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question29">
        <p class="question-text">29. 您会让学生利用课堂时间进行自主探究讨论数学问题。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question29" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question29" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question29" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question29" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question29" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question30">
        <p class="question-text">30. 您会在学生遇到复杂的数学概念时，您会引导其通过教材、中考真题案例辅助理解。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question30" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question30" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question30" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question30" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question30" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question31">
        <p class="question-text">31. 开展中考专题复习前，您会提前告知学生复习目标，让学生提前梳理知识点。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question31" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question31" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question31" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question31" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question31" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question32">
        <p class="question-text">32. 您会以多样化的方式向学生呈现学习资料，如文字资料、影像资料、图片资料等。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question32" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question32" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question32" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question32" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question32" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question33">
        <p class="question-text">33. 您会给学生提供明确的学习主题, 鼓励学生尝试从不同思路出发制定探究计划。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question33" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question33" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question33" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question33" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question33" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question34">
        <p class="question-text">34. 您会针对学生的体验和独特感受开展探究性学习，由课内向课外拓展。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question34" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question34" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question34" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question34" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question34" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question35">
        <p class="question-text">35. 您经常设计具有开放性、生活性及趣味性的问题鼓励学生积极参与课堂上的小组讨论。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question35" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question35" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question35" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question35" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question35" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question36">
        <p class="question-text">36. 在学生讨论的过程中，您会观察每个小组的讨论进展，且有时也会参与讨论。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question36" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question36" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question36" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question36" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question36" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question37">
        <p class="question-text">37. 在讨论结束后，您会引导学生进行小组互评,并做好评估和总结。</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question37" value="A"> 完全符合</label>
          <label><input type="radio" v-model="formData.question37" value="B"> 基本符合</label>
          <label><input type="radio" v-model="formData.question37" value="C"> 不确定</label>
          <label><input type="radio" v-model="formData.question37" value="D"> 不太符合</label>
          <label><input type="radio" v-model="formData.question37" value="E"> 完全不符合</label>
        </div>
      </div>

      <div class="question" id="question38">
        <p class="question-text">38. 您在数学课堂上使用多媒体教学设备的频率是？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question38" value="A"> 从不使用</label>
          <label><input type="radio" v-model="formData.question38" value="B"> 偶尔使用</label>
          <label><input type="radio" v-model="formData.question38" value="C"> 经常使用</label>
        </div>
      </div>
    </div>

    <!-- 第三部分 -->
    <div class="section">
      <h2 class="section-title">第三部分 九年级数学教师培训基本情况</h2>

      <div class="question" id="question39">
        <div class="input-group-inline">
          39. 您本学年参加各级各类培训的总学时为：<input type="text" class="underline-input" v-model="formData.question39">
        </div>
      </div>

      <div class="question" id="question40">
        <div class="input-group-inline">
          40. 您本学期参加的数学教育教学方面的学时为：<input type="text" class="underline-input" v-model="formData.question40">
        </div>
      </div>

      <div class="question" id="question41">
        <p class="question-text">41. 您近两年是否参加过以下级别的培训？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th style="text-align: left;">培训级别</th>
              <th width="100">是</th>
              <th width="100">否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in ['国家级', '省级', '地市级', '区县级', '学区/学片区', '校级']" :key="index">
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
              <th style="text-align: left;">培训内容</th>
              <th width="100">是</th>
              <th width="100">否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in ['数学课程标准', '教材使用', '数学相关专业知识与技能', '教育教学评价', '数学校本资源的开发与利用', '教育信息技术', '九年级重点知识点解读', '九年级数学教学设计', '教育科学研究方法', '初中生数学学习心理', '考试研讨']" :key="index">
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
              <th style="text-align: left;">培训内容</th>
              <th width="100">是</th>
              <th width="100">否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in ['数学课程标准', '教材使用', '数学相关专业知识与技能', '教育教学评价', '数学校本资源的开发与利用', '教育信息技术', '九年级重点知识点解读', '九年级数学教学设计', '教育科学研究方法', '初中生数学学习心理', '考试研讨']" :key="index">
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
          <label><input type="checkbox" v-model="formData.question45" value="A"> 专题式讲座</label>
          <label><input type="checkbox" v-model="formData.question45" value="B"> 参与式研讨</label>
          <label><input type="checkbox" v-model="formData.question45" value="C"> 教学观摩</label>
          <label><input type="checkbox" v-model="formData.question45" value="D"> 实践培训</label>
          <label><input type="checkbox" v-model="formData.question45" value="E"> 课例研究</label>
          <label><input type="checkbox" v-model="formData.question45" value="F"> 网络培训</label>
          <label><input type="checkbox" v-model="formData.question45" value="G"> 校际交流学习</label>
          <label><input type="checkbox" v-model="formData.question45" value="H"> 参观考察</label>
        </div>
      </div>

      <div class="question" id="question46">
        <p class="question-text">46. 【多选】您认为当前您参加过的培训存在什么问题？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question46" value="A"> 培训次数太少</label>
          <label><input type="checkbox" v-model="formData.question46" value="B"> 培训次数太多</label>
          <label><input type="checkbox" v-model="formData.question46" value="C"> 每次培训的时间太短</label>
          <label><input type="checkbox" v-model="formData.question46" value="D"> 每次培训的时间太长</label>
          <label><input type="checkbox" v-model="formData.question46" value="E"> 培训形式单一</label>
          <label><input type="checkbox" v-model="formData.question46" value="F"> 培训偏理论，对实践的指导性较差</label>
          <label><input type="checkbox" v-model="formData.question46" value="G"> 培训实效性较差</label>
          <label><input type="checkbox" v-model="formData.question46" value="H"> 培训时间与工作安排冲突</label>
          <label><input type="checkbox" v-model="formData.question46" value="I"> 培训占用假期时间</label>
          <label><input type="checkbox" v-model="formData.question46" value="J"> 培训内容陈旧，缺乏前沿知识与信息</label>
          <label><input type="checkbox" v-model="formData.question46" value="K"> 培训内容过于广泛和综合，针对性不强</label>
          <label><input type="checkbox" v-model="formData.question46" value="L"> 培训内容与地方教学实际不相符</label>
          <label><input type="checkbox" v-model="formData.question46" value="M"> 有培训机会，领导不批准</label>
          <label><input type="checkbox" v-model="formData.question46" value="N"> 学校怕影响教育教学工作，派无关人员参加培训</label>
          <label><input type="checkbox" v-model="formData.question46" value="O"> 培训者专业能力有限</label>
          <label>
            <input type="checkbox" v-model="formData.question46" value="P">
            其他问题
            <input type="text" class="underline-input" v-if="formData.question46.includes('P')" v-model="formData.question46_text" placeholder="请输入其他问题" style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>
    </div>

    <!-- 第四部分 -->
    <div class="section">
      <h2 class="section-title">第四部分 九年级数学教师教研基本情况</h2>

      <div class="question" id="question47">
        <p class="question-text">47. 您本学期是否参加过以下级别的教研活动？</p>
        <table class="matrix-table">
          <thead>
            <tr>
              <th style="text-align: left;">教研级别</th>
              <th width="100">是</th>
              <th width="100">否</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(item, index) in ['省级', '地市级', '区县级', '学区/学片区', '校级']" :key="index">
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
          <label><input type="checkbox" v-model="formData.question50" value="A"> 集体备课</label>
          <label><input type="checkbox" v-model="formData.question50" value="B"> 观看名师教学录像</label>
          <label><input type="checkbox" v-model="formData.question50" value="C"> 优秀教师观摩课</label>
          <label><input type="checkbox" v-model="formData.question50" value="D"> 说课，评课</label>
          <label><input type="checkbox" v-model="formData.question50" value="E"> 上公开课，示范课</label>
          <label><input type="checkbox" v-model="formData.question50" value="F"> 主题研讨</label>
          <label><input type="checkbox" v-model="formData.question50" value="G"> 报告，讲座</label>
          <label><input type="checkbox" v-model="formData.question50" value="H"> 校级交流</label>
          <label><input type="checkbox" v-model="formData.question50" value="I"> 网络远程研修</label>
          <label><input type="checkbox" v-model="formData.question50" value="J"> 同课异构</label>
          <label><input type="checkbox" v-model="formData.question50" value="K"> 名师工作室</label>
          <label><input type="checkbox" v-model="formData.question50" value="L"> 赛课（如优质课比赛）</label>
        </div>
      </div>

      <div class="question" id="question51">
        <p class="question-text">51. 【多选】您认为实际效果较好的教研活动形式是什么？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question51" value="A"> 集体备课</label>
          <label><input type="checkbox" v-model="formData.question51" value="B"> 观看名师教学录像</label>
          <label><input type="checkbox" v-model="formData.question51" value="C"> 优秀教师观摩课</label>
          <label><input type="checkbox" v-model="formData.question51" value="D"> 说课，评课</label>
          <label><input type="checkbox" v-model="formData.question51" value="E"> 上公开课，示范课</label>
          <label><input type="checkbox" v-model="formData.question51" value="F"> 主题研讨</label>
          <label><input type="checkbox" v-model="formData.question51" value="G"> 报告，讲座</label>
          <label><input type="checkbox" v-model="formData.question51" value="H"> 校级交流</label>
          <label><input type="checkbox" v-model="formData.question51" value="I"> 网络远程研修</label>
          <label><input type="checkbox" v-model="formData.question51" value="J"> 同课异构</label>
          <label><input type="checkbox" v-model="formData.question51" value="K"> 名师工作室</label>
          <label><input type="checkbox" v-model="formData.question51" value="L"> 赛课（如优质课比赛）</label>
        </div>
      </div>

      <div class="question" id="question52">
        <p class="question-text">52. 【多选】您本学期是否参加以下教研活动内容？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question52" value="A"> 学生学习研究</label>
          <label><input type="checkbox" v-model="formData.question52" value="B"> 教学内容分析</label>
          <label><input type="checkbox" v-model="formData.question52" value="C"> 课标和教科书解读分析</label>
          <label><input type="checkbox" v-model="formData.question52" value="D"> 教学方法改进</label>
          <label><input type="checkbox" v-model="formData.question52" value="E"> 教学活动设计和组织</label>
          <label><input type="checkbox" v-model="formData.question52" value="F"> 教学问题解决</label>
          <label><input type="checkbox" v-model="formData.question52" value="G"> 教学进度分析</label>
          <label><input type="checkbox" v-model="formData.question52" value="H"> 作业设计优化</label>
          <label><input type="checkbox" v-model="formData.question52" value="I"> 课堂评价</label>
          <label><input type="checkbox" v-model="formData.question52" value="J"> 考试命题</label>
          <label><input type="checkbox" v-model="formData.question52" value="K"> 考试分析</label>
          <label><input type="checkbox" v-model="formData.question52" value="L"> 研讨课打磨</label>
          <label><input type="checkbox" v-model="formData.question52" value="M"> 教学资源的拓展与应用</label>
          <label><input type="checkbox" v-model="formData.question52" value="N"> 家庭教育指导</label>
          <label>
            <input type="checkbox" v-model="formData.question52" value="O">
            其他
            <input type="text" class="underline-input" v-if="formData.question52.includes('O')" v-model="formData.question52_text" placeholder="请输入其他内容" style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question53">
        <p class="question-text">53. 【多选】您认为对数学教育教学最有帮助的教研活动内容是什么？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question53" value="A"> 学生学习研究</label>
          <label><input type="checkbox" v-model="formData.question53" value="B"> 教学内容分析</label>
          <label><input type="checkbox" v-model="formData.question53" value="C"> 课标和教科书解读分析</label>
          <label><input type="checkbox" v-model="formData.question53" value="D"> 教学方法改进</label>
          <label><input type="checkbox" v-model="formData.question53" value="E"> 教学活动设计和组织</label>
          <label><input type="checkbox" v-model="formData.question53" value="F"> 教学问题解决</label>
          <label><input type="checkbox" v-model="formData.question53" value="G"> 教学进度分析</label>
          <label><input type="checkbox" v-model="formData.question53" value="H"> 作业设计优化</label>
          <label><input type="checkbox" v-model="formData.question53" value="I"> 课堂评价</label>
          <label><input type="checkbox" v-model="formData.question53" value="J"> 考试命题</label>
          <label><input type="checkbox" v-model="formData.question53" value="K"> 考试分析</label>
          <label><input type="checkbox" v-model="formData.question53" value="L"> 研讨课打磨</label>
          <label><input type="checkbox" v-model="formData.question53" value="M"> 教学资源的拓展与应用</label>
          <label><input type="checkbox" v-model="formData.question53" value="N"> 家庭教育指导</label>
          <label>
            <input type="checkbox" v-model="formData.question53" value="O">
            其他
            <input type="text" class="underline-input" v-if="formData.question53.includes('O')" v-model="formData.question53_text" placeholder="请输入其他内容" style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question54">
        <p class="question-text">54. 【多选】您认为当前开展的数学教研活动存在什么问题？</p>
        <div class="options">
          <label><input type="checkbox" v-model="formData.question54" value="A"> 教研活动次数太少</label>
          <label><input type="checkbox" v-model="formData.question54" value="B"> 教研活动次数太多</label>
          <label><input type="checkbox" v-model="formData.question54" value="C"> 每次教研活动时间太短</label>
          <label><input type="checkbox" v-model="formData.question54" value="D"> 每次教研活动时间太长</label>
          <label><input type="checkbox" v-model="formData.question54" value="E"> 教研活动大多为了落实学校行政管理事务</label>
          <label><input type="checkbox" v-model="formData.question54" value="F"> 教研活动多围绕教研组日常事务开展（如核对试卷、检查教案等）</label>
          <label><input type="checkbox" v-model="formData.question54" value="G"> 教研活动缺乏实践的针对性</label>
          <label><input type="checkbox" v-model="formData.question54" value="H"> 教研主题之间缺乏关联性</label>
          <label><input type="checkbox" v-model="formData.question54" value="I"> 教研活动有发言无交流</label>
          <label><input type="checkbox" v-model="formData.question54" value="J"> 教师大多时候作为听众，被动参与</label>
          <label><input type="checkbox" v-model="formData.question54" value="K"> 教研活动的总结质量较低</label>
          <label><input type="checkbox" v-model="formData.question54" value="L"> 教研活动与工作安排冲突</label>
          <label>
            <input type="checkbox" v-model="formData.question54" value="M">
            其他问题
            <input type="text" class="underline-input" v-if="formData.question54.includes('M')" v-model="formData.question54_text" placeholder="请输入其他问题" style="margin-left: 10px; width: 150px;">
          </label>
        </div>
      </div>

      <div class="question" id="question55">
        <p class="question-text">55. 您学校所在区县是否配备了数学教研员？</p>
        <div class="options">
          <label><input type="radio" v-model="formData.question55" value="A"> 未配备</label>
          <label><input type="radio" v-model="formData.question55" value="B"> 配备，是兼职</label>
          <label><input type="radio" v-model="formData.question55" value="C"> 配备，是专职</label>
          <label><input type="radio" v-model="formData.question55" value="D"> 有，但未到校指导过</label>
        </div>
      </div>

      <div class="question" id="question56">
        <p class="question-text">56. 您学校所在区县的数学教研员（含专职与兼职）是否曾到校指导过九年级数学教学工作？</p>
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
      <p>感谢您的参与！您的回答将有助于我们更好地了解和改进教学工作。</p>
    </div>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Test41',
  data() {
    return {
      username: '',
      formData: {
        question1_1: '', question1_2: '', question1_3: '', question1_4: '',
        question2: '', question3: '', question4: '', question5: '',
        question6_1: '', question6_2: '',
        question7: '', question8: '', question9: '', question10: '', question11: '',
        question12: '', question13: '', question14: '', question15: '', question16: '',
        question17: '', question18: '', question19: '', question20: '', question21: '',
        question22: '', question23: '', question24: '', question25: '', question26: '',
        question27: '', question28: '', question29: '', question30: '', question31: '',
        question32: '', question33: '', question34: '', question35: '', question36: '',
        question37: '', question38: '',
        question39: '', question40: '',
        question41_1: '', question41_2: '', question41_3: '', question41_4: '', question41_5: '', question41_6: '',
        question42_1: '', question42_2: '', question42_3: '', question42_4: '', question42_5: '', question42_6: '', question42_7: '', question42_8: '', question42_9: '', question42_10: '', question42_11: '',
        question43_1: '', question43_2: '', question43_3: '', question43_4: '', question43_5: '', question43_6: '', question43_7: '', question43_8: '', question43_9: '', question43_10: '', question43_11: '',
        question44: '',
        question45: [],
        question46: [], question46_text: '',
        question47_1: '', question47_2: '', question47_3: '', question47_4: '', question47_5: '',
        question48: '', question49: '',
        question50: [],
        question51: [],
        question52: [], question52_text: '',
        question53: [], question53_text: '',
        question54: [], question54_text: '',
        question55: '',
        question56: ''
      },
      isSubmitting: false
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
  mounted() {
    this.checkAuth();
    // 加载本地缓存
    try {
      const cached = localStorage.getItem('questionnaire_cache_test41');
      if (cached) {
        const parsed = JSON.parse(cached);
        // 确保数组类型的字段被正确还原
        Object.keys(parsed).forEach(key => {
          if (this.formData[key] !== undefined) {
            this.formData[key] = parsed[key];
          }
        });
      }
    } catch (e) {
      console.error('Failed to load cache', e);
    }
  },
  watch: {
    formData: {
      handler(val) {
        // 监听 formData 变化，处理“其他”选项逻辑
        
        // Q46 (Old Q40)
        if (!val.question46.includes('P')) {
          this.formData.question46_text = '';
        }
        // Q52 (Old Q46)
        if (!val.question52.includes('O')) {
          this.formData.question52_text = '';
        }
        // Q53 (Old Q47)
        if (!val.question53.includes('O')) {
          this.formData.question53_text = '';
        }
        // Q54 (Old Q48)
        if (!val.question54.includes('M')) {
          this.formData.question54_text = '';
        }

        // 保存到本地缓存
        localStorage.setItem('questionnaire_cache_test41', JSON.stringify(val));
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
        this.$message.warning('请完成所有必填项');
        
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

      // Convert arrays to strings
      ['question45', 'question46', 'question50', 'question51', 'question52', 'question53', 'question54'].forEach(key => {
        if (Array.isArray(submitData[key])) {
          submitData[key] = submitData[key].join(',');
        }
      });

      this.isSubmitting = true;
      request.post('/test41/submit', submitData).then(res => {
        if (res.code === 200) {
          this.$message.success('提交成功');
          localStorage.clear();
          this.$router.push('/');
        } else {
          this.$message.error(res.message || '提交失败');
        }
      }).finally(() => {
        this.isSubmitting = false;
      });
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
