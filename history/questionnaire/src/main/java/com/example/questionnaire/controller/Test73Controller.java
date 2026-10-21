package com.example.questionnaire.controller;

import com.example.questionnaire.entity.Test73;
import com.example.questionnaire.mapper.Test73Mapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

// 初中
@RestController
@RequestMapping("test73")
public class Test73Controller {

    @Autowired
    private Test73Mapper test73Mapper;

    @Autowired
    private com.example.questionnaire.service.RabbitMQProducerService producerService;

    @Autowired
    @Qualifier("schoolNumberSet")
    private Set<String> schoolNumberSet;

    @Autowired
    private com.example.questionnaire.util.JwtUtils jwtUtils;

    @Autowired
    private com.example.questionnaire.store.TokenStore tokenStore;

    @PostMapping("/submit")
    public Map<String, Object> submit(@RequestBody Test73 test73) {
        Map<String, Object> response = new HashMap<>();
        try {
            String username = test73.getUsername();
            
            if (username == null || username.trim().isEmpty()) {
                response.put("code", 400);
                response.put("message", "用户名不能为空");
                return response;
            }
            Map<Long, Object> answers = new HashMap<>();
            answers.put(73L, test73);
            com.example.questionnaire.entity.QuestionnaireSubmitMessage msg = new com.example.questionnaire.entity.QuestionnaireSubmitMessage();
            msg.setQuestionnaireId(73L);
            msg.setUserId((long) Math.abs(username.hashCode()));
            msg.setSubmitTime(java.time.LocalDateTime.now());
            msg.setAnswers(answers);
            msg.setIpAddress(null);
            msg.setUserAgent(null);
            try {
                producerService.sendQuestionnaireSubmitMessage(msg);
                response.put("code", 200);
                response.put("message", "问卷提交成功，正在处理中");
            } catch (Exception mqEx) {
                
                test73Mapper.batchUpdate(Collections.singletonList(test73));
                response.put("code", 200);
                response.put("message", "问卷提交成功");
            }
        } catch (Exception e) {
            response.put("code", 500);
            response.put("message", "问卷提交失败: " + e.getMessage());
        }
        return response;
    }
    
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> loginRequest) {
        Map<String, Object> response = new HashMap<>();
        try {
            String username = (String) loginRequest.get("username");
            
            if (username == null || username.trim().isEmpty()) {
                response.put("success", false);
                response.put("message", "请输入账号");
                return response;
            }
            
            if (schoolNumberSet != null && schoolNumberSet.contains(username)) {
                String token = jwtUtils.generateToken(username);
                tokenStore.storeToken(username, token);
                response.put("success", true);
                response.put("message", "登录成功");
                response.put("token", token);
            } else {
                response.put("success", false);
                response.put("message", "该账号不存在，请检查后重试");
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.put("success", false);
            response.put("message", "登录失败");
        }
        return response;
    }
}
