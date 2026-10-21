package com.guizhou.survey.auth.client;

import com.guizhou.survey.auth.client.dto.ExamUserDTO;
import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 认证/名单服务的对外契约。
 *
 * <p>answer.user_id 存的是 exam_user.id，统计要按 city / county 分组时也是查这张表 ——
 * 但这些表的写入口只有 auth 服务，别的服务要数据就调这里。
 */
@FeignClient(name = "survey-auth-service-server", contextId = "authClient")
public interface AuthClient {

    /** 按主键取答卷者档案；不存在时 data 为 null。 */
    @GetMapping("/inner/users/{id}")
    Result<ExamUserDTO> findExamUser(@PathVariable("id") Long id);
}
