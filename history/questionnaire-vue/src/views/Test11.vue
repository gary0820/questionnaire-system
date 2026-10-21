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
      <h1 class="title">贵州省2025年义务教育质量监测学生问卷（六年级）</h1>
      <div class="introduction" style="text-align:left">
        <p>亲爱的同学：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;你好！感谢你抽出时间回答本次调查问卷。本问卷旨在了解学生数学和科学学习情况。我们郑重承诺：你提供的所有信息将会绝对保密！请放心填写。你的回答没有对错之分，请按照你的真实想法和实际情况作答。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;真诚地感谢你的合作！</p>
      </div>
    </div>

    <!-- 第一部分 基本信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 基本信息</h2>
      <p style="margin-bottom: 15px; color: #666;">请根据实际情况做出选择。</p>
      
      <div class="question" id="question1">
        <p class="question-text">1. 性别：</p>
        <div class="options">
          <label v-for="option in question1Options" :key="option.value">
            <input type="radio" v-model="formData.question1" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 父母文化程度：（请填写父母文中文化程度最高的一个）</p>
        <div class="options">
          <label v-for="option in question2Options" :key="option.value">
            <input type="radio" v-model="formData.question2" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 你现在是：</p>
        <div class="options">
          <label v-for="option in question3Options" :key="option.value">
            <input type="radio" v-model="formData.question3" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第二部分 数学问卷 -->
    <div class="section">
      <h2 class="section-title">第二部分 数学问卷</h2>
      <p style="margin-bottom: 15px; color: #666;">以下是关于数学学习态度和习惯的基本情况调查，请根据你的实际情况做出选择。</p>

      <!-- Q1-Q15 Likert Scale (question4 - question18) -->
      <div class="question" v-for="(q, index) in p2_likert_questions" :key="'q' + (index + 4)" :id="'question' + (index + 4)">
        <p class="question-text">{{ q }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 4)]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q16 (question19) -->
      <div class="question" id="question19">
        <p class="question-text">19. 你的数学老师布置数学作业的方式是</p>
        <div class="options">
          <label v-for="option in question19Options" :key="option.value">
            <input type="radio" v-model="formData.question19" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q17 Multiple Choice (question20) -->
      <div class="question" id="question20">
        <p class="question-text">20. 【多选】你的数学老师平时布置次数较多的数学作业类型是</p>
        <div class="options">
          <label v-for="option in question20Options" :key="option.value">
            <input type="checkbox" v-model="formData.question20" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q18 (question21) -->
      <div class="question" id="question21">
        <p class="question-text">21. 你每天的数学作业平均完成时间为</p>
        <div class="options">
          <label v-for="option in question21Options" :key="option.value">
            <input type="radio" v-model="formData.question21" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q19 (question22) -->
      <div class="question" id="question22">
        <p class="question-text">22. 你认为数学老师布置的数学作业对你的数学学习的帮助程度为</p>
        <div class="options">
          <label v-for="option in question22Options" :key="option.value">
            <input type="radio" v-model="formData.question22" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q20 Multiple Choice (question23) -->
      <div class="question" id="question23">
        <p class="question-text">23. 【多选】你认为数学老师布置的数学作业存在的问题有</p>
        <div class="options">
          <label v-for="option in question23Options" :key="option.value">
            <input type="checkbox" v-model="formData.question23" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第三部分 科学问卷 -->
    <div class="section">
      <h2 class="section-title">第三部分 科学问卷</h2>
      <p style="margin-bottom: 15px; color: #666;">以下是关于科学学习态度和习惯的基本情况调查，请根据你的实际情况做出选择。</p>

      <!-- Q1-Q12 Likert Scale (question24 - question35) -->
      <div class="question" v-for="(q, index) in p3_likert_questions_1" :key="'q' + (index + 24)" :id="'question' + (index + 24)">
        <p class="question-text">{{ q }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 24)]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q13 (question36) -->
      <div class="question" id="question36">
        <p class="question-text">36. 每周科学课上你动手做实验的频率为</p>
        <div class="options">
          <label v-for="option in question36Options" :key="option.value">
            <input type="radio" v-model="formData.question36" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- Q14-Q16 Likert Scale (question37 - question39) -->
      <div class="question" v-for="(q, index) in p3_likert_questions_2" :key="'q' + (index + 37)" :id="'question' + (index + 37)">
        <p class="question-text">{{ q }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 37)]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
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
      <p>如若无法提交，请检查题目是否回答完整</p>
      <p>再次感谢您的宝贵时间与反馈！</p>
      <p>（问卷结束）</p>
    </div>
  </div>
</template>

<script>
import request from "@/utils/requests";

export default {
  name: "Test11",
  data() {
    return {
      username: localStorage.getItem("username") || "",
      formData: {
        question1: "",
        question2: "",
        question3: "",
        question4: "",
        question5: "",
        question6: "",
        question7: "",
        question8: "",
        question9: "",
        question10: "",
        question11: "",
        question12: "",
        question13: "",
        question14: "",
        question15: "",
        question16: "",
        question17: "",
        question18: "",
        question19: "",
        question20: [], // 多选
        question21: "",
        question22: "",
        question23: [], // 多选
        question24: "",
        question25: "",
        question26: "",
        question27: "",
        question28: "",
        question29: "",
        question30: "",
        question31: "",
        question32: "",
        question33: "",
        question34: "",
        question35: "",
        question36: "",
        question37: "",
        question38: "",
        question39: ""
      },
      isSubmitting: false,
      
      // 选项数据 - 统一使用 value: "A", "B"...
      likertOptions: [
        { value: "A", label: "完全符合" },
        { value: "B", label: "基本符合" },
        { value: "C", label: "不确定" },
        { value: "D", label: "不太符合" },
        { value: "E", label: "完全不符合" }
      ],

      // 第一部分选项
      question1Options: [
        { value: "A", label: "女" },
        { value: "B", label: "男" }
      ],
      question2Options: [
        { value: "A", label: "小学" },
        { value: "B", label: "初中" },
        { value: "C", label: "高中" },
        { value: "D", label: "大学本科" },
        { value: "E", label: "研究生" }
      ],
      question3Options: [
        { value: "A", label: "农村留守儿童" },
        { value: "B", label: "农村非留守儿童" },
        { value: "C", label: "进城务工人员随迁子女" },
        { value: "D", label: "城市本地儿童" }
      ],

      // 第二部分问题文本 (Likert)
      p2_likert_questions: [
        "4.你喜欢上数学课。",
        "5.在数学课堂上，你会注意力集中，专心听讲。",
        "6.数学老师很有趣，上课时会表扬鼓励你，你喜欢听他上课。",
        "7.你希望班级里或学校能组建数学课外活动小组和数学课外活动。",
        "8.如果学校举办数学竞赛活动，你会主动报名参加。",
        "9.在数学课堂上，你不愿意回答老师提出的问题。",
        "10.遇到难度较大的数学问题时，你首先会自己钻研，尽力想法解答。",
        "11.你会积极与老师在课上互动，大胆地发表自己的观点。",
        "12.在数学课堂上，老师提问时，你会感到紧张和不安。",
        "13.想到数学考试，你就会感到非常焦虑和担忧。",
        "14.遇到难度较大的数学问题时，你会感到心烦意乱。",
        "15.你会提前预习并查阅相关资料，为上新课做好准备。",
        "16.在解数学题时，你会主动思考多种解题方法。",
        "17.你会主动完成数学老师布置的作业并认真仔细检查。",
        "18.你会及时订正做错的数学作业并反思错误的原因。"
      ],
      // 第二部分其他选项
      question19Options: [
        { value: "A", label: "统一布置" },
        { value: "B", label: "分层布置" },
        { value: "C", label: "学生自主选择" }
      ],
      question20Options: [
        { value: "A", label: "练习题、口头型作业" },
        { value: "B", label: "动手操作型作业" },
        { value: "C", label: "整理型作业" },
        { value: "D", label: "游戏型作业" },
        { value: "E", label: "合作探究型作业" }
      ],
      question21Options: [
        { value: "A", label: "没有数学作业" },
        { value: "B", label: "15分钟以内（含15分钟）" },
        { value: "C", label: "15分钟~30分钟（含30分钟）" },
        { value: "D", label: "30分钟~1小时（含1小时）" },
        { value: "E", label: "1～1.5小时（含1.5小时）" },
        { value: "F", label: "1.5小时以上" }
      ],
      question22Options: [
        { value: "A", label: "没有帮助" },
        { value: "B", label: "帮助较小" },
        { value: "C", label: "不确定" },
        { value: "D", label: "帮助较大" },
        { value: "E", label: "帮助很大" }
      ],
      question23Options: [
        { value: "A", label: "重复性、机械性作业、作业形式单一" },
        { value: "B", label: "作业内容脱离生活实际" },
        { value: "C", label: "没有根据我们的兴趣和不同能力水平布置不同作业" },
        { value: "D", label: "作业反馈不及时" },
        { value: "E", label: "作业反馈缺乏针对性" },
        { value: "F", label: "作业量大" },
        { value: "G", label: "完成时间长" }
      ],

      // 第三部分问题文本 (Likert)
      p3_likert_questions_1: [
        "24.你喜欢上科学课。",
        "25.你愿意花费课外的时间学习更多的科学知识。",
        "26.你喜欢科学老师，所以也喜欢科学。",
        "27.老师经常在科学学习中给予你帮助。",
        "28.你希望班级里或学校能组建科学课外活动小组和科学课外活动。",
        "29.如果学校举办科学活动，你会主动报名参加。",
        "30.你能较快接受课堂中的科学知识。",
        "31.你觉得你没有学科学的潜质。",
        "32.在科学课上，你能够积极回答老师提出的问题。",
        "33.课堂上未及时解决的科学问题，你会课下与同学讨论交流。",
        "34.你会通过阅读与科学有关的书籍、观看科学类电视节目来学习科学知识。",
        "35.科学课后，你会参加科学课外活动，如科普研学、科技创新活动等。"
      ],
      question36Options: [
        { value: "A", label: "0次" },
        { value: "B", label: "1次" },
        { value: "C", label: "2次" },
        { value: "D", label: "3次及以上" }
      ],
      p3_likert_questions_2: [
        "37.科学课前，你会使用AI辅助预习课上将要学习的内容。",
        "38.科学课上，你们老师会使用AI辅助进行教学。",
        "39.科学课后，你会使用AI辅助完成或批改修订科学作业"
      ]
    };
  },
  computed: {
    isFormValid() {
      const d = this.formData;
      
      // 遍历检查 question1 到 question39
      for (let i = 1; i <= 39; i++) {
        const val = d['question' + i];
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
        localStorage.setItem('test11_form_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  mounted() {
    this.checkAuth();
    // 加载保存的数据
    const savedData = localStorage.getItem('test11_form_data');
    if (savedData) {
      try {
        const parsed = JSON.parse(savedData);
        Object.assign(this.formData, parsed);
      } catch (e) {
        console.error('读取本地缓存失败', e);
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
    // 查找第一个未填写的题目ID
    findFirstErrorField() {
      for (let i = 1; i <= 39; i++) {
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
      
      const submitData = {
        username: this.username,
        ...this.formData
      };
      
      // 如果后端需要多选题是字符串，可以在这里转换，例如：
      if (Array.isArray(submitData.question20)) {
        submitData.question20 = submitData.question20.join(',');
      }
      if (Array.isArray(submitData.question23)) {
        submitData.question23 = submitData.question23.join(',');
      }

      this.isSubmitting = true
      request.post("/test11/submit", submitData)
      .then(data => {
        const msg = (data && data.message) || "";
        if (data.code === 200 || msg.includes("已提交过问卷")) {
          localStorage.clear(); // 清除本地缓存
          this.$message.success("提交成功");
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
  color: #666;
}
.ending p {
  margin: 5px 0;
}
</style>
