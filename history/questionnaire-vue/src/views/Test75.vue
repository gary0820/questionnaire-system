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
      <h1 class="title">贵州省2025年义务教育质量监测校长问卷-完全中学</h1>
      <div class="introduction" style="text-align:left">
        <p>尊敬的校长：</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;您好！欢迎您参加本次问卷调查。</p>
        <p>&nbsp;&nbsp;&nbsp;&nbsp;本次调查的目的是了解贵校当前义务教育质量优质均衡创建过程中与学生学业发展相关的学校管理现状。您的回答没有对错之分，请按照您的真实想法和实际情况作答。</p>
      </div>
    </div>

    <!-- 问卷内容 -->
    <div class="section">
      <h2 class="section-title">问卷内容</h2>
      
      <div class="question" id="question1">
        <p class="question-text">1. 您所在学校的类型为：</p>
        <el-radio-group v-model="formData.question1">
          <el-radio label="A">A.小学</el-radio>
          <el-radio label="B">B.初中</el-radio>
          <el-radio label="C">C.九年一贯制</el-radio>
          <el-radio label="D">D.完全中学</el-radio>
          <el-radio label="E">E.十二年一贯制</el-radio>
          <el-radio label="F">F.教学点</el-radio>
        </el-radio-group>
      </div>

      <div class="question" id="question2">
        <p class="question-text">2. 您所在学校的初中学生人数：<input type="text" class="inline-input" v-model="formData.question2" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
      </div>

      <div class="question" id="question3">
        <p class="question-text">3. 您所在学校初中段的班级数：<input type="text" class="inline-input" v-model="formData.question3" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*请填写阿拉伯数字</p>
      </div>

      <div class="question" id="question4">
        <p class="question-text">4. 您学校初中部在岗专任教师中拥有专科及以上学历的人数为：<input type="text" class="inline-input" v-model="formData.question4" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*完全中学、九年一贯制、十二年一贯制学校分学段报送；对于在多校区上课的教师，只能计入其中一个校区</p>
      </div>

      <div class="question" id="question5">
        <p class="question-text">5. 您学校初中部在岗专任教师中拥有骨干教师称号的人数为：<input type="text" class="inline-input" v-model="formData.question5" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*县级（含）以上骨干教师是指经县级及以上教育行政部门认定的具有专业性称号的在岗优秀教师，如骨干教师、教坛新秀、学科带头人、名师名校长、特级教师、优秀教师、优秀班主任等；需要以认定文件为准。</p>
      </div>

      <div class="question" id="question6">
        <p class="question-text">6. 您学校初中部体育、艺术（美术、音乐）专任教师的人数为：<input type="text" class="inline-input" v-model="formData.question6" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <div style="margin-left: 20px; margin-top: 10px;">
          <p class="sub-question">(1) 您学校初中部体育专任教师的人数为：<input type="text" class="inline-input" v-model="formData.question6_1" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(2) 您学校初中部美术专任教师的人数为：<input type="text" class="inline-input" v-model="formData.question6_2" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(3) 您学校初中部音乐专任教师的人数为：<input type="text" class="inline-input" v-model="formData.question6_3" style="width: 100px;"> <span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        </div>
        <p class="description">*请注意：上述三个数字相加应等于本题的总人数</p>
        <p class="description">*体育、艺术（美术、音乐）专任教师数是指拥有音乐、体育、美术教师资格证的专任教师之和。对 50 人以上但不足 100 人的乡村小规模学校和教学点，统计人数时，需包含交流轮岗、兼职等的音乐、体育、美术专任教师。</p>
        <!-- <p class="description">*请注意，第8题至第13题，均针对初中部，若无法拆分，请按照全校报送。</p> -->
      </div>

      <div class="question" id="question7">
        <p class="question-text">7. 我校上报的教室数量、面积、教学仪器等数据：</p>
        <el-radio-group v-model="formData.question7">
          <el-radio label="A">A.仅为初中部分</el-radio>
          <el-radio label="B">B.因无法拆分，故上报了全校数据</el-radio>
        </el-radio-group>
      </div>

      <div class="question" id="question8">
        <p class="question-text">8. 您学校初中部教学及辅助用房建筑面积为：<input type="text" class="inline-input" v-model="formData.question8" style="width: 100px;"> <span class="note">平方米【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*教学及辅助用房建筑面积是指教学用房与辅助用房建筑面积之和，不含体育运动馆面积。</p>
      </div>

      <div class="question" id="question9">
        <p class="question-text">9. 您学校初中部体育运动场馆面积为：<input type="text" class="inline-input" v-model="formData.question9" style="width: 100px;"> <span class="note">平方米【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*体育运动场馆面积是指学校中的体育运动场地占地面积与体育馆（室）建筑面积之和。运动场地占地面积是指学校专门用于室外体育运动并有相应设施所占土地面积。</p>
      </div>

      <div class="question" id="question10">
        <p class="question-text">10. 您学校初中部教学仪器设备值为：<input type="text" class="inline-input" v-model="formData.question10" style="width: 100px;"> <span class="note">元【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*教学仪器设备值是指学校固定资产中用于教学、实验等仪器设备的资产总值。</p>
      </div>

      <div class="question" id="question11">
        <p class="question-text">11. 您学校初中部网络多媒体教室数量为：<input type="text" class="inline-input" v-model="formData.question11" style="width: 100px;"> <span class="note">间【请填写阿拉伯数字，无初中部请填写0】</span></p>
        <p class="description">*网络多媒体教室是指接入互联网或校园网、 并可实现数字教育资源等多媒体教学内容展示的教室。</p>
      </div>

      <div class="question" id="question12">
        <p class="question-text">12. 音乐专用教室配备情况：</p>
        <div style="margin-left: 20px;">
          <p class="sub-question">(1) 您学校初中部配备的音乐专用教室数量为：<input type="text" class="inline-input" v-model="formData.question12_1" style="width: 100px;"> 间<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(2) 您学校初中部配备的音乐专用教室总面积为：<input type="text" class="inline-input" v-model="formData.question12_2" style="width: 100px;"> 平方米<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        </div>
      </div>

      <div class="question" id="question13">
        <p class="question-text">13. 美术专用教室配备情况：</p>
        <div style="margin-left: 20px;">
          <p class="sub-question">(1) 您学校初中部配备的美术专用教室数量为：<input type="text" class="inline-input" v-model="formData.question13_1" style="width: 100px;"> 间<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(2) 您学校初中部配备的美术专用教室总面积为：<input type="text" class="inline-input" v-model="formData.question13_2" style="width: 100px;"> 平方米<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        </div>
      </div>

      <div class="question" id="question14">
        <p class="question-text">14. 班额情况：</p>
        <div style="margin-left: 20px;">
          <p class="sub-question">(1) 您学校初中部最小班额为：<input type="text" class="inline-input" v-model="formData.question14_1" style="width: 100px;"> 人<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(2) 您学校初中部最大班额为：<input type="text" class="inline-input" v-model="formData.question14_2" style="width: 100px;"> 人<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        </div>
      </div>

      <div class="question" id="question15">
        <p class="question-text">15. 交流轮岗：</p>
        <div style="margin-left: 20px;">
          <p class="sub-question">(1) 您学校初中部今年交流轮岗教师的人数为：<input type="text" class="inline-input" v-model="formData.question15_1" style="width: 100px;"> 人<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
          <p class="sub-question">(2) 您学校初中部今年交流轮岗的骨干教师人数为：<input type="text" class="inline-input" v-model="formData.question15_2" style="width: 100px;"> 人<span class="note">【请填写阿拉伯数字，无初中部请填写0】</span></p>
        </div>
        <p class="description">*县级以上骨干教师是指经县级及以上教育行政部门认定的具有专业性称号的在岗优秀教师，如骨干教师、教坛新秀、学科带头人、名师名校长、特级教师、优秀教师、优秀班主任等；需要以认定文件为准。</p>
      </div>

      <div class="question" id="question16">
        <p class="question-text">16. 您学校初中部在岗专任教师中尚未取得教师资格的人数为：<input type="text" class="inline-input" v-model="formData.question16" style="width: 100px;"> <span class="note">人【请填写阿拉伯数字，无此类人员或无初中部请填写0】</span></p>
      </div>

      <div class="question" id="question17">
        <p class="question-text">17. 您所在的学校是否制定了学校章程：</p>
        <el-radio-group v-model="formData.question17">
          <el-radio label="A">A.是</el-radio>
          <el-radio label="B">B.否</el-radio>
        </el-radio-group>
        
        <div v-if="formData.question17 === 'A'" style="margin-left: 20px; margin-top: 15px;">
          <p class="sub-question">(1) 若您所在学校制定了章程，请告知学校章程共有：<input type="text" class="inline-input" v-model="formData.question17_1" style="width: 80px;"> 章<span class="note">【请填写阿拉伯数字，无章程请填写0】</span></p>
          <p class="sub-question">(2) 若您所在学校制定了章程，请告知学校章程共有：<input type="text" class="inline-input" v-model="formData.question17_2" style="width: 80px;"> 条<span class="note">【请填写阿拉伯数字，无章程请填写0】</span></p>
          <p class="sub-question">(3) 若您所在学校制定了章程，请告知学校章程共有：<input type="text" class="inline-input" v-model="formData.question17_3" style="width: 80px;"> 字<span class="note">【请填写阿拉伯数字，无章程请填写0】</span></p>
        </div>
      </div>

      <div class="question" id="question18">
        <p class="question-text">18. 您所在学校在实现信息化管理的主要方式为：</p>
        <el-radio-group v-model="formData.question18">
          <el-radio label="A">A.定制平台</el-radio>
          <el-radio label="B">B.企业微信</el-radio>
          <el-radio label="C">C.钉钉</el-radio>
          <el-radio label="D">D.其他商业平台</el-radio>
          <el-radio label="E">E.未实现信息化管理</el-radio>
        </el-radio-group>
      </div>

      <div class="question" id="question19">
        <p class="question-text">19. 您所在的学校在下列哪些方面实现了信息化管理：</p>
        <table class="custom-table">
          <thead>
            <tr>
              <th>管理维度</th>
              <th>是否实现了信息化</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>行政管理</td>
              <td>
                <el-radio-group v-model="formData.question19_1">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>教学管理</td>
              <td>
                <el-radio-group v-model="formData.question19_2">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>师资管理</td>
              <td>
                <el-radio-group v-model="formData.question19_3">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>学籍管理</td>
              <td>
                <el-radio-group v-model="formData.question19_4">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>财务管理</td>
              <td>
                <el-radio-group v-model="formData.question19_5">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>图书管理</td>
              <td>
                <el-radio-group v-model="formData.question19_6">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
            <tr>
              <td>后勤管理</td>
              <td>
                <el-radio-group v-model="formData.question19_7">
                  <el-radio label="A">是</el-radio>
                  <el-radio label="B">否</el-radio>
                </el-radio-group>
              </td>
            </tr>
          </tbody>
        </table>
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
  name: 'Test75',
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
        question6_1: '',
        question6_2: '',
        question6_3: '',
        question7: '',
        question8: '',
        question9: '',
        question10: '',
        question11: '',
        question12_1: '',
        question12_2: '',
        question13_1: '',
        question13_2: '',
        question14_1: '',
        question14_2: '',
        question15_1: '',
        question15_2: '',
        question16: '',
        question17: '',
        question17_1: '',
        question17_2: '',
        question17_3: '',
        question18: '',
        question19_1: '',
        question19_2: '',
        question19_3: '',
        question19_4: '',
        question19_5: '',
        question19_6: '',
        question19_7: ''
      }
    }
  },
  computed: {
    isFormValid() {
      // 基础必填项
      const basicFields = [
        'question1', 'question2', 'question3', 'question4', 'question5',
        'question6', 'question6_1', 'question6_2', 'question6_3',
        'question7', 'question8', 'question9', 'question10',
        'question11', 'question12_1', 'question12_2', 'question13_1', 'question13_2', 
        'question14_1', 'question14_2', 'question15_1', 'question15_2', 'question16', 
        'question17', 'question18', 
        'question19_1', 'question19_2', 'question19_3', 'question19_4', 'question19_5', 'question19_6', 'question19_7'
      ];
      
      const isBasicValid = basicFields.every(field => this.formData[field] && this.formData[field].trim() !== '');
      
      // 条件校验：学校章程
      let isConditionalValid = true;
      if (this.formData.question17 === 'A') {
        const conditionalFields = ['question17_1', 'question17_2', 'question17_3'];
        isConditionalValid = conditionalFields.every(field => this.formData[field] && this.formData[field].trim() !== '');
      }
      
      return isBasicValid && isConditionalValid;
    }
  },
  watch: {
    formData: {
      handler(val) {
        localStorage.setItem('test75_data', JSON.stringify(val));
      },
      deep: true
    }
  },
  mounted() {
    this.checkAuth();
    const savedData = localStorage.getItem('test75_data');
    if (savedData) {
      try {
        const parsed = JSON.parse(savedData);
        // Only merge if keys exist in current formData to avoid using old keys
        Object.keys(parsed).forEach(key => {
            if (key in this.formData) {
                this.formData[key] = parsed[key];
            }
        });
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

    findFirstErrorField() {
      const fd = this.formData;
      const isEmpty = (val) => val === '' || val === null || val === undefined;

      // Q1-Q5
      for (let i = 1; i <= 5; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      // Q6
      if (isEmpty(fd.question6) || isEmpty(fd.question6_1) || isEmpty(fd.question6_2) || isEmpty(fd.question6_3)) return 'question6';
      
      // Q7-Q11
      for (let i = 7; i <= 11; i++) {
        if (isEmpty(fd[`question${i}`])) return `question${i}`;
      }
      
      // Q12-Q15
      for (let i = 12; i <= 15; i++) {
        if (isEmpty(fd[`question${i}_1`]) || isEmpty(fd[`question${i}_2`])) return `question${i}`;
      }
      
      // Q16
      if (isEmpty(fd.question16)) return 'question16';
      
      // Q17
      if (isEmpty(fd.question17)) return 'question17';
      if (fd.question17 === 'A') {
        if (isEmpty(fd.question17_1) || isEmpty(fd.question17_2) || isEmpty(fd.question17_3)) return 'question17';
      }
      
      // Q18
      if (isEmpty(fd.question18)) return 'question18';
      
      // Q19
      for (let i = 1; i <= 7; i++) {
        if (isEmpty(fd[`question19_${i}`])) return 'question19';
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
      
      this.isSubmitting = true
      request.post("/test75/submit", submitData)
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

.note {
  font-size: 12px;
  color: #999;
  margin-left: 5px;
}

.description {
  font-size: 12px;
  color: #e6a23c;
  margin-top: 5px;
  line-height: 1.5;
}

.sub-question {
  font-size: 14px;
  margin-bottom: 10px;
  color: #606266;
}

.custom-table {
  width: 100%;
  border-collapse: collapse;
  margin-top: 15px;
}

.custom-table th, .custom-table td {
  border: 1px solid #ddd;
  padding: 8px;
  text-align: left;
}

.custom-table th {
  background-color: #f2f2f2;
  font-weight: bold;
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
</style>