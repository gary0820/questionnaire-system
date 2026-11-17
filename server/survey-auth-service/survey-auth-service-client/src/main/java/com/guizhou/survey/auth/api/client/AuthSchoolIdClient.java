package com.guizhou.survey.auth.api.client;

import com.guizhou.survey.auth.api.vo.UserSchoolIdVO;
import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/** 已答卷导出按批获取原始学校编码。 */
@FeignClient(name = "survey-auth-service-server", contextId = "authSchoolIdClient",
        configuration = AuthSchoolIdClientConfiguration.class, fallbackFactory = AuthSchoolIdClientFallbackFactory.class)
public interface AuthSchoolIdClient {
    @PostMapping("/inner/user/school-ids")
    Result<List<UserSchoolIdVO>> schoolIds(@RequestBody List<Long> userIds);
}
