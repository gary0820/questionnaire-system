package com.guizhou.survey.exam.service.impl;

import com.guizhou.survey.exam.api.dto.AnswerSpoolQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolPageVO;
import com.guizhou.survey.exam.mq.AnswerSubmitSpool;
import com.guizhou.survey.exam.service.AdminAnswerSpoolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * ZSET 读写、补投、退避重排等机制全部内聚在 {@link AnswerSubmitSpool}（ZSET 无法按字段查，
 * 列表/定位只能全量读出过滤，必须与暂存逻辑同处一处）；本实现是管理端用例的入口，
 * Controller 不直接依赖 MQ 基础设施。
 */
@Service
@RequiredArgsConstructor
public class AdminAnswerSpoolServiceImpl implements AdminAnswerSpoolService {

    private final AnswerSubmitSpool spool;

    @Override
    public AnswerSpoolPageVO list(AnswerSpoolQueryDTO query) {
        return spool.list(query);
    }

    @Override
    public boolean redeliver(String spoolId) {
        return spool.redeliver(spoolId);
    }

    @Override
    public boolean moveToDead(String spoolId) {
        return spool.moveToDead(spoolId);
    }
}
