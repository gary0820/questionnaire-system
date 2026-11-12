package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerSpoolQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolPageVO;

/**
 * 交卷补投管理端业务：Redis 暂存队列的监控与人工干预。
 *
 * <p>正常时队列恒为空，这里仅运维兜底；手动补投/转死信按 {@code spoolId} 定位 ZSET 成员。
 */
public interface AdminAnswerSpoolService {

    /**
     * 交卷补投列表：合并待补投、处理中与死信三个 ZSET，按 nextRetryAt 升序（死信排最后），内存分页。
     *
     * @param query 状态筛选与分页参数
     * @return 分页结果，无数据时返回空列表
     */
    AnswerSpoolPageVO list(AnswerSpoolQueryDTO query);

    /**
     * 手动重新投递：原子认领到 processing 后同步等 confirm；失败时按普通补投规则重新排队。
     *
     * @param spoolId 条目 ID
     * @return true=补投成功；false=条目不存在、正在处理或 MQ 仍不可达（已重新排队）
     */
    boolean redeliver(String spoolId);

    /**
     * 手动转死信：只对「待补投」队列生效；processing 由租约自动恢复。
     *
     * @param spoolId 条目 ID
     * @return true=已转死信；false=条目不存在或已在死信中
     */
    boolean moveToDead(String spoolId);
}
