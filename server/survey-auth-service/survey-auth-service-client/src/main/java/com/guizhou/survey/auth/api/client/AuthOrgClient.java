package com.guizhou.survey.auth.api.client;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO;
import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** exam 读取原用户授权范围，只传机构、计数与有界ID批次。@author survey @since 2026-11-10 */
@FeignClient(name = "survey-auth-service-server", contextId = "authOrgClient", path = "/inner/org")
public interface AuthOrgClient {
    /** 当前可信后台账号可访问的学校全集，不依赖具体问卷。 */
    @GetMapping("/scopes")
    Result<List<SchoolScopeVO>> scopes();

    /** 与后台首页一致的可导出问卷，按原用户的机构范围筛选。 */
    @GetMapping("/questionnaires")
    Result<List<ScopeQuestionnaireVO>> exportQuestionnaires();

    /** auth 按可信原用户计算范围，不接收客户端范围。 */
    @GetMapping("/schools")
    Result<List<SchoolScopeVO>> schools(@RequestParam("questionnaireId") Integer questionnaireId);

    /** 键集分页，每次最多1000条，每次重新检查该学校属于当前账号。 */
    @GetMapping("/user-ids")
    Result<List<Long>> userIds(@RequestParam("questionnaireId") Integer questionnaireId,
                              @RequestParam("schoolOrgId") Long schoolOrgId,
                              @RequestParam("afterId") Long afterId);
}
