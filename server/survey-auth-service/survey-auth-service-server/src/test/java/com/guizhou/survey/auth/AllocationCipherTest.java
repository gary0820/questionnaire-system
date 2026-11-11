package com.guizhou.survey.auth;

import com.guizhou.survey.auth.support.AllocationCipher;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.util.CsvUtils;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

/** 初始凭据机密性、批次绑定与公式注入。@author survey @since 2026-11-10 */
class AllocationCipherTest {
    @Test void encryptedPayloadRequiresCorrectKeyAndBatch() {
        AllocationCipher cipher = new AllocationCipher(Base64.getEncoder().encodeToString(new byte[32]));
        byte[] bytes = "test-password-only".getBytes(StandardCharsets.UTF_8);
        String encrypted = cipher.encrypt(1L, bytes);
        assertFalse(encrypted.contains("test-password-only"));
        assertArrayEquals(bytes, cipher.decrypt(1L, encrypted));
        assertThrows(BizException.class, () -> cipher.decrypt(2L, encrypted));
        assertThrows(BizException.class, () -> cipher.decrypt(1L, encrypted.substring(1)));
    }
    @Test void missingKeyCannotCreateUndownloadableAccounts() {
        assertThrows(BizException.class, () -> new AllocationCipher("").requireConfigured());
    }
    @Test void csvEscapesFormulasAndQuotes() {
        assertEquals("\"'=SUM(1,2)\"", CsvUtils.cell("=SUM(1,2)"));
        assertEquals("\"'  @test\"", CsvUtils.cell("  @test"));
        assertEquals("\"a\"\"b\"", CsvUtils.cell("a\"b"));
    }
}
