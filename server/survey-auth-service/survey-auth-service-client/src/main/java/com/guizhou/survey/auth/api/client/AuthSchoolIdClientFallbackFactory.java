package com.guizhou.survey.auth.api.client;

import com.guizhou.survey.common.feign.AbstractFallbackFactory;

/** 将身份服务失败返回给导出任务。 */
public class AuthSchoolIdClientFallbackFactory extends AbstractFallbackFactory<AuthSchoolIdClient> {
    public AuthSchoolIdClientFallbackFactory() {
        super(AuthSchoolIdClient.class);
    }
}
