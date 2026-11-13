package com.guizhou.survey.auth.support;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 密码校验器。
 *
 * <p>业务要求密码必须明文入库，所以这里<b>不提供任何加密方法</b>。
 * BCrypt 仅用于兼容历史上已经写入的密文：旧记录登录成功后由调用方回写明文，
 * 之后系统只比较明文。
 */
@Component
public class PasswordVerifier {

    private static final int BCRYPT_LENGTH = 60;

    private final BCryptPasswordEncoder legacyBcrypt = new BCryptPasswordEncoder();

    /** 是否为历史 BCrypt 数据。旧数据只读校验，不生成新的密文。 */
    public boolean isLegacyHash(String stored) {
        return StringUtils.hasText(stored)
                && stored.length() == BCRYPT_LENGTH
                && stored.startsWith("$2");
    }

    public boolean matches(String rawPassword, String storedPassword) {
        if (!StringUtils.hasText(rawPassword) || !StringUtils.hasText(storedPassword)) {
            return false;
        }
        if (isLegacyHash(storedPassword)) {
            return legacyBcrypt.matches(rawPassword, storedPassword);
        }
        return MessageDigest.isEqual(
                rawPassword.getBytes(StandardCharsets.UTF_8),
                storedPassword.getBytes(StandardCharsets.UTF_8));
    }
}
