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
      <h1 class="title">贵州省2025年义务教育质量监测学生问卷（九年级）</h1>
      <div class="introduction" style="text-align:left">
        <p>亲爱的同学：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;你好！感谢你抽出时间回答本次调查问卷。本问卷旨在了解学生数学和科学（物理）学习情况。我们郑重承诺：你提供的所有信息将会绝对保密！请放心填写。你的回答没有对错之分，请按照你的真实想法和实际情况作答。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;真诚地感谢你的合作！</p>
      </div>
    </div>

    <!-- 第一部分 基本信息 -->
    <div class="section">
      <h2 class="section-title">第一部分 基本信息</h2>
      <p style="color: #666; margin-bottom: 20px;">请根据实际情况做出选择。</p>

      <div class="question" id="question1">
        <p class="question-text">1. 性别：</p>
        <div class="options">
          <label v-for="option in basic1Options" :key="option.value">
            <input type="radio" v-model="formData.question1" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 父母文化程度：（请填写父母文中文化程度最高的一个）</p>
        <div class="options">
          <label v-for="option in basic2Options" :key="option.value">
            <input type="radio" v-model="formData.question2" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 你现在是：</p>
        <div class="options">
          <label v-for="option in basic3Options" :key="option.value">
            <input type="radio" v-model="formData.question3" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第二部分 数学问卷 -->
    <div class="section">
      <h2 class="section-title">第二部分 数学问卷</h2>
      <p style="color: #666; margin-bottom: 20px;">以下是关于数学学习态度和习惯的基本情况调查，请根据你的实际情况做出选择。</p>

      <div class="question" v-for="(qText, index) in mathQuestions" :key="'math-' + index" :id="'question' + (index + 4)">
        <p class="question-text">{{ qText }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 4)]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>
    </div>

    <!-- 第三部分 科学（物理）问卷 -->
    <div class="section">
      <h2 class="section-title">第三部分 科学（物理）问卷</h2>
      <p style="color: #666; margin-bottom: 20px;">以下是关于科学（物理）学习态度和习惯的基本情况调查，请根据你的实际情况做出选择。</p>

      <!-- 1-17 (对应 question24 - question40) -->
      <div class="question" v-for="(qText, index) in phyQuestionsPart1" :key="'phy-' + index" :id="'question' + (index + 24)">
        <p class="question-text">{{ qText }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 24)]" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- 18 (question41) -->
      <div class="question" id="question41">
        <p class="question-text">41. 你在学科（物理）课上动手做科学实验的频率为</p>
        <div class="options">
          <label v-for="option in phy18Options" :key="option.value">
            <input type="radio" v-model="formData.question41" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- 19 (question42) -->
      <div class="question" id="question42">
        <p class="question-text">42. 你每天的科学（物理）家庭作业平均完成时间为</p>
        <div class="options">
          <label v-for="option in phy19Options" :key="option.value">
            <input type="radio" v-model="formData.question42" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- 20 (Checkbox) (question43) -->
      <div class="question" id="question43">
        <p class="question-text">43. 【多选】你的科学（物理）老师布置次数较多的作业形式是</p>
        <div class="options">
          <label v-for="option in phy20Options" :key="option.value">
            <input type="checkbox" v-model="formData.question43" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- 21 (question44) -->
      <div class="question" id="question44">
        <p class="question-text">44. 你每周的科学(物理)课时数为?</p>
        <div class="options">
          <label v-for="option in phy21Options" :key="option.value">
            <input type="radio" v-model="formData.question44" :value="option.value">
            <span class="option-label">{{ option.value }}. {{ option.label }}</span>
          </label>
        </div>
      </div>

      <!-- 22-23 (对应 question45 - question46) -->
      <div class="question" v-for="(qText, index) in phyQuestionsPart2" :key="'phy-part2-' + index" :id="'question' + (index + 45)">
        <p class="question-text">{{ qText }}</p>
        <div class="options">
          <label v-for="option in likertOptions" :key="option.value">
            <input type="radio" v-model="formData['question' + (index + 45)]" :value="option.value">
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
  name: 'Test21',
  data() {
    // Initialize form data
    const formData = {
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
      question28: '',
      question29: '',
      question30: '',
      question31: '',
      question32: '',
      question33: '',
      question34: '',
      question35: '',
      question36: '',
      question37: '',
      question38: '',
      question39: '',
      question40: '',
      question41: '',
      question42: '',
      question43: [],
      question44: '',
      question45: '',
      question46: ''
    };

    return {
      username: '',
      formData: formData,
      isSubmitting: false,
      likertOptions: [
        { value: 'A', label: '完全符合' },
        { value: 'B', label: '基本符合' },
        { value: 'C', label: '不确定' },
        { value: 'D', label: '不太符合' },
        { value: 'E', label: '完全不符合' }
      ],
      basic1Options: [
        { value: 'A', label: '女' },
        { value: 'B', label: '男' }
      ],
      basic2Options: [
        { value: 'A', label: '小学' },
        { value: 'B', label: '初中' },
        { value: 'C', label: '高中' },
        { value: 'D', label: '大学本科' },
        { value: 'E', label: '研究生' }
      ],
      basic3Options: [
        { value: 'A', label: '农村留守儿童' },
        { value: 'B', label: '农村非留守儿童' },
        { value: 'C', label: '进城务工人员随迁子女' },
        { value: 'D', label: '城市本地儿童' }
      ],
      phy18Options: [
        { value: 'A', label: '从来没有' },
        { value: 'B', label: '1～2次' },
        { value: 'C', label: '3～5次' },
        { value: 'D', label: '6次及以上' }
      ],
      phy19Options: [
        { value: 'A', label: '没有物理作业' },
        { value: 'B', label: '15分钟及以内' },
        { value: 'C', label: '15～30分钟（含30分钟）' },
        { value: 'D', label: '30分钟～1小时（含1小时）' },
        { value: 'E', label: '1～1.5小时（含1.5小时）' },
        { value: 'F', label: '1.5～2小时（含2小时）' },
        { value: 'G', label: '2小时以上' }
      ],
      phy20Options: [
        { value: 'A', label: '物理书上的练习' },
        { value: 'B', label: '教辅资料' },
        { value: 'C', label: '作业单' },
        { value: 'D', label: '手抄报、写物理日记或思维导图' },
        { value: 'E', label: '家庭实验或实践类作业' },
        { value: 'F', label: '阅读类作业' }
      ],
      phy21Options: [
        { value: 'A', label: '2节' },
        { value: 'B', label: '3节' },
        { value: 'C', label: '4节' },
        { value: 'D', label: '5节' },
        { value: 'E', label: '6节及以上' }
      ],
      mathQuestions: [
        "4.你喜欢上数学课。",
        "5.在数学课堂上，你会注意力集中，专心听讲。",
        "6.数学老师很有趣，上课时会表扬鼓励你，你喜欢听他上课。",
        "7.在数学课上，你喜欢主动参与课堂讨论。",
        "8.你希望班级里或学校能组建数学课外活动小组和数学课外活动。",
        "9.如果学校举办数学竞赛活动，你会主动报名参加。",
        "10.你认为在课堂上学到的数学知识，能够帮助你解决生活中的很多实际问题。",
        "11.你愿意在课余时间花精力去钻研那些有挑战性的数学题目。",
        "12.在数学课堂上，你不愿意回答老师提出的问题。",
        "13.遇到难度较大的数学问题时，你首先会自己钻研，尽力想法解答。",
        "14.你相信自己有能力学好数学。",
        "15.在考试中，即使遇到不会的题目，你也能保持冷静，继续专心作答。",
        "16.你会积极与老师在课上互动，大胆地发表自己的观点。",
        "17.你会提前预习并查阅相关资料，为上新课做好准备。",
        "18.在数学课后，你会主动去复习上节数学课所学的知识。",
        "19.当在数学课上没听懂时，你会在课后主动向老师或同学请教。",
        "20.在数学课上，你会习惯性地记录老师讲解的重点。",
        "21.你会主动、独立地完成数学老师布置的作业并认真仔细检查。",
        "22.你会及时订正做错的数学作业并反思错误的原因。",
        "23.你会定期（如每周）复习错题本，避免重复犯错。"
      ],
      phyQuestionsPart1: [
        "24.你喜欢上科学（物理）课。",
        "25.你愿意花费课外的时间学习更多的科学（物理）知识。",
        "26.你喜欢科学（物理）老师，所以也喜欢科学（物理）。",
        "27.老师经常在科学（物理）学习中给予你帮助。",
        "28.你能较快接受课堂中的科学（物理）知识。",
        "29.你觉得你没有学科学（物理）的潜质。",
        "30.在科学（物理）课上，你能够积极回答老师提出的问题。",
        "31.课堂上未及时解决的科学（物理）问题，你会课下与同学讨论交流。",
        "32.在课后你会阅读与科学（物理）有关的书籍、观看科学（物理）类电视节目。",
        "33.学习科学（物理）的时候，你总是感到不安、紧张和担忧。",
        "34.参加科学（物理）考试的时候，你总是感到不安、紧张和担忧。",
        "35.你会提前预习并查阅相关资料，为上新课做好准备。",
        "36.在科学（物理）课堂上，你会注意力集中，专心听讲。",
        "37.你会主动完成科学（物理）老师布置的作业并认真仔细检查。",
        "38.你会及时订正做错的科学（物理）作业并反思错误的原因。",
        "39.在科学（物理）课后，你会主动去复习上节科学（物理）课所学的知识。",
        "40.遇到难度较大的科学（物理）问题时,你首先会自己钻研,尽力想法解答。"
      ],
      phyQuestionsPart2: [
        "45.在科学（物理）课堂上，你和同学们能保持良好的课堂纪律。",
        "46.在科学（物理）课堂开始时，你能马上跟上老师，快速进入学习状态。"
      ]
    };
  },
  computed: {
    isFormValid() {
      // Basic info check (question1 - question3)
      if (!this.formData.question1 || !this.formData.question2 || !this.formData.question3) return false;
      
      // Math check (question4 - question23)
      for (let i = 4; i <= 23; i++) {
        if (!this.formData[`question${i}`]) return false;
      }
      
      // Physics check (question24 - question46)
      for (let i = 24; i <= 46; i++) {
        if (i === 43) {
          if (!this.formData.question43 || this.formData.question43.length === 0) return false;
        } else {
          if (!this.formData[`question${i}`]) return false;
        }
      }
      
      return true;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test21_form_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  mounted() {
    this.checkAuth();
    // 加载保存的数据
    const savedData = localStorage.getItem('test21_form_data');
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
      for (let i = 1; i <= 46; i++) {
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
      
      // 处理提交数据
      const submitData = {
        username: this.username,
        ...this.formData
      };

      // Convert array to string for question43
      if (Array.isArray(submitData.question43)) {
        submitData.question43 = submitData.question43.join(',');
      }
      
      // 发送提交请求
      this.isSubmitting = true
      request.post("/test21/submit", submitData)
      .then(data => {
        const msg = (data && data.message) || "";
        if (data.code === 200 || msg.includes("已提交过问卷")) {
          localStorage.clear();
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
</style>
