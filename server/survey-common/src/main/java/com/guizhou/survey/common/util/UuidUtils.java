package com.guizhou.survey.common.util;

import java.util.UUID;

/**
 * UUID 生成工具。
 *
 * <p>纯静态方法，禁止实例化。需要随机 ID 的地方（凭据、批次号等）统一从这里取，
 * 不再各处自己写 {@code UUID.randomUUID()}。
 */
public final class UuidUtils {

    private UuidUtils() {
    }

    /**
     * 带连字符的标准 UUID，如 {@code 4093ad20-6c23-4168-ac9a-61f369397931}。
     */
    public static String randomUuid() {
        return UUID.randomUUID().toString();
    }

    /**
     * 去掉连字符的 32 位 UUID，如 {@code 4093ad206c234168ac9a61f369397931}。
     */
    public static String simpleUuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
