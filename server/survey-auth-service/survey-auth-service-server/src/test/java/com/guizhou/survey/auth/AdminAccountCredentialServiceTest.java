package com.guizhou.survey.auth;

import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.support.AdminAccountCredentialService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAccountCredentialServiceTest {
    @Test
    void generatesTenCharacterAccountAndFixedDefaultPassword() {
        SysUserMapper userMapper = mock(SysUserMapper.class);
        when(userMapper.selectCount(any())).thenReturn(0L);
        AdminAccountCredentialService service = new AdminAccountCredentialService(userMapper);

        AdminAccountCredentialService.GeneratedCredential credential = service.generateUnique();

        assertThat(credential.username()).hasSize(10).matches("^[a-z][a-z0-9]{9}$");
        assertThat(credential.password()).isEqualTo("Aa123456");
    }
}
