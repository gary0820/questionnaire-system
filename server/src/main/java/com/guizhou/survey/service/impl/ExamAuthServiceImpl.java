package com.guizhou.survey.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.ResultCode;
import com.guizhou.survey.common.Roles;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.dto.ExamLoginRequest;
import com.guizhou.survey.entity.Roster;
import com.guizhou.survey.mapper.RosterMapper;
import com.guizhou.survey.service.ExamAuthService;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExamAuthServiceImpl implements ExamAuthService {

    private final RosterMapper rosterMapper;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public ExamLoginVO login(ExamLoginRequest request) {
        String username = request.getUsername().trim();
        String realName = normalizeName(request.getRealName());

        // 只有 uk_user 这一条等值查询：学号唯一，走索引，一次索引查找就够。
        // 姓名不放进 SQL —— 见 normalizeName 的注释。
        Roster person = rosterMapper.selectOne(new LambdaQueryWrapper<Roster>()
                .eq(Roster::getUsername, username));

        // 不区分"学号不存在"和"姓名不对"，统一一句话。
        // 一旦区分，拿一份学号列表批量试，就能把全校名单刷出来。
        if (person == null || !realName.equals(normalizeName(person.getRealName()))) {
            throw new BizException(ResultCode.UNAUTHORIZED, "学号或姓名不正确，请核对后重试");
        }

        if (person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系学校");
        }

        // 没配卷子就答不了，现在报错比让他打开一张空白卷子好
        if (!StringUtils.hasText(person.getQuizCode())) {
            throw new BizException(ResultCode.BIZ_ERROR, "该账号尚未分配问卷，请联系学校");
        }

        String token = jwtUtils.generate(person.getId(), person.getUsername(), Roles.EXAMINEE);

        LoginUser session = LoginUser.builder()
                .userId(person.getId())
                .username(person.getUsername())
                .realName(person.getRealName())
                .role(Roles.EXAMINEE)
                .audience(person.getAudience())
                .quizCode(person.getQuizCode())
                .build();

        writeSession(token, session);

        return new ExamLoginVO(token, person.getId(), person.getUsername(), person.getRealName(),
                person.getAudience(), person.getQuizCode(),
                person.getSchoolCode(), person.getSchoolName(), person.getGrade());
    }

    @Override
    public ExamProfileVO me() {
        LoginUser current = UserContext.require();

        // ⚠️ 这个判断一个字都不能省。
        // LoginUser.userId 对答卷者是 roster.id，对后台账号是 sys_user.id ——
        // 两张表的主键会重号。不先看 role 就拿去 selectById，
        // 管理员（或任何非答卷 token）打这个接口，会拿到同 id 的那个学生的档案。
        if (!Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "当前登录不是答卷账号");
        }

        Roster person = rosterMapper.selectById(current.getUserId());

        // 会话还在、名单里的人却被删了或停用了：按登录失效处理，让前端重新登录。
        // 这里刻意不返回一个"空档案" —— 前端拿到空壳会以为还登录着，
        // 然后卡在一张没有题目的页面上，比直接踢回登录页难查得多。
        if (person == null || person.getStatus() == null || person.getStatus() != 1) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        return new ExamProfileVO(person.getId(), person.getUsername(), person.getRealName(),
                person.getAudience(), person.getQuizCode(),
                person.getSchoolCode(), person.getSchoolName(), person.getGrade());
    }

    private void writeSession(String token, LoginUser session) {
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[答卷端登录] 会话序列化失败, rosterId={}", session.getUserId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }
    }

    /**
     * 姓名归一化：去掉所有空白（含全角空格 \u3000）。
     *
     * <p>为什么在 Java 里比、不在 SQL 里 eq：
     * 学生填「张 伟」「张伟 」「张　伟」都该算对，而 SQL 的 = 会判不等。
     * 放 SQL 里比，这些误差就变成了打不完的报错电话。
     */
    private static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceAll("[\\s\\u3000]", "");
    }
}
