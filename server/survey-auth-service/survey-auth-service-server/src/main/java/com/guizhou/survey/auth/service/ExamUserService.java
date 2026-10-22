package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;

import java.util.List;

/**
 * 答卷者名单管理。
 * <p>只管名单域（exam_user）的读写。角色字典、角色×问卷映射是另外的聚合，
 * 将来拆成独立的 {@code ExamRoleService}，不混在一个类里。
 */
public interface ExamUserService {

    /**
     * 分页查询名单。
     * <p>五个筛选全是可选的：传了才拼，没传不限。
     * @param dto 分页参数 + 筛选条件
     * @return 总条数 + 当前页（含角色中文名，⛔ 不含密码）
     */
    ExamUserPageVO page(ExamUserPageDTO dto);

    /**
     * 新增一个答卷者。
     * @param dto 档案 + 角色 + 初始密码（可空，空则默认 123456）
     * @return 新建记录的主键 id
     */
    Long create(ExamUserSaveDTO dto);

    /**
     * 按 id 批量取档案摘要 —— 给 report 把 answer 行补成人名/学校用。
     * <p>只出六个字段（见 {@link UserBriefVO}），连 SQL 都不查 password 列。
     * <p>空集合 / 含 null / 重复 id 都由本方法消化，调用方不用洗数据；
     * 查不到的 id 直接不出现在结果里。
     * @param ids 答卷者 id 集合，允许为 null
     * @return 命中的档案摘要，按 id 升序（可能比入参少，不会多）
     */
    List<UserBriefVO> listBriefByIds(List<Long> ids);

}

