package com.guizhou.survey.auth.support;

import com.guizhou.survey.common.api.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/** 密钥仅由环境配置注入；AAD绑定批次，禁止替换别的批次密文。@author survey @since 2026-11-10 */
@Component
public class AllocationCipher {
    private final String configuredKey;
    private final SecureRandom random = new SecureRandom();

    public AllocationCipher(@Value("${survey.account-allocation.key:${SURVEY_ALLOCATION_KEY:}}") String configuredKey) {
        this.configuredKey = configuredKey;
    }

    /** 检查密钥在生成前可用，未配置时不生成无法下载的账号。 */
    public void requireConfigured() { key(); }

    public String encrypt(Long batchId, byte[] plaintext) {
        try {
            byte[] nonce = new byte[12];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(batchId.toString().getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(plaintext);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException("凭据加密失败", exception);
        }
    }

    public byte[] decrypt(Long batchId, String encrypted) {
        try {
            ByteBuffer bytes = ByteBuffer.wrap(Base64.getDecoder().decode(encrypted));
            byte[] nonce = new byte[12];
            bytes.get(nonce);
            byte[] payload = new byte[bytes.remaining()];
            bytes.get(payload);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(batchId.toString().getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(payload);
        } catch (java.security.GeneralSecurityException | IllegalArgumentException | java.nio.BufferUnderflowException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "凭据文件不可用，请检查密钥配置或重新分配凭据");
        }
    }

    private SecretKeySpec key() {
        try {
            byte[] bytes = Base64.getDecoder().decode(configuredKey);
            if (bytes.length != 32) { throw new IllegalArgumentException("AES-256 key required"); }
            return new SecretKeySpec(bytes, "AES");
        } catch (IllegalArgumentException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "尚未配置有效的初始凭据加密密钥");
        }
    }
}
