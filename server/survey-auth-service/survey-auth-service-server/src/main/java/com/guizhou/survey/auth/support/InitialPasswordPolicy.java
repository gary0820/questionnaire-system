package com.guizhou.survey.auth.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 首次改密暂不启用；保留开关，旧数据的待改密标记不需要批量清除。 */
@Component
public class InitialPasswordPolicy {
    @Value("${survey.admin-password.require-initial-change:false}")
    private boolean enabled;

    public boolean requiresChange(Integer flag) {
        return enabled && Integer.valueOf(1).equals(flag);
    }

    public int initialFlag() {
        return enabled ? 1 : 0;
    }
}
