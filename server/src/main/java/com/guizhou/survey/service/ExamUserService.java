package com.guizhou.survey.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.vo.ExamUserVO;

/**
 * 答卷者（名单）查询。
 *
 * <p>接口和实现只做一件事：分页查名单。
 * 名单管理的增删改、批量导入在阶段 4 再补。
 */
public interface ExamUserService {

    /**
     * 分页查询答卷者名单。
     *
     * @param pageNo 页码，从 1 开始
     * @param size   每页条数
     * @param city   筛选条件（纯筛选，不是权限）
     * @param county 同上
     * @param roleId 按角色筛选，如只看「小学教师」。2026-10-20 新增：
     *               exam_user 删掉了 audience，按身份筛只能改走 role_id
     * @return 分页结果，出参为 VO（实体不对外暴露，且名单表含密码列）
     */
    Page<ExamUserVO> page(long pageNo, long size, String city, String county, Integer roleId);
}
