package com.guizhou.survey.auth.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** 后台账号随机登录名与统一初始密码。 */
@Component
@RequiredArgsConstructor
public class AdminAccountCredentialService {
    public static final String DEFAULT_PASSWORD = "Aa123456";
    private static final int USERNAME_LENGTH = 10;
    private static final int MAX_GENERATE_ATTEMPTS = 30;
    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALPHANUMERIC = LETTERS + DIGITS;

    private final SysUserMapper userMapper;
    private final SecureRandom random = new SecureRandom();

    /**
     * 生成数据库内唯一的 10 位随机账号。
     *
     * @return 账号与统一初始密码
     */
    public GeneratedCredential generateUnique() {
        for (int attempt = 0; attempt < MAX_GENERATE_ATTEMPTS; attempt++) {
            String username = candidate();
            Long count = userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username));
            if (count == null || count == 0) {
                return new GeneratedCredential(username, DEFAULT_PASSWORD);
            }
        }
        throw new BizException(ResultCode.SERVER_ERROR, "无法生成唯一后台账号，请稍后重试");
    }

    private String candidate() {
        char[] chars = new char[USERNAME_LENGTH];
        chars[0] = LETTERS.charAt(random.nextInt(LETTERS.length()));
        chars[1] = DIGITS.charAt(random.nextInt(DIGITS.length()));
        for (int index = 2; index < USERNAME_LENGTH; index++) {
            chars[index] = ALPHANUMERIC.charAt(random.nextInt(ALPHANUMERIC.length()));
        }
        for (int index = chars.length - 1; index > 1; index--) {
            int swap = 1 + random.nextInt(index);
            char value = chars[index];
            chars[index] = chars[swap];
            chars[swap] = value;
        }
        return new String(chars);
    }

    public record GeneratedCredential(String username, String password) {
    }
}
