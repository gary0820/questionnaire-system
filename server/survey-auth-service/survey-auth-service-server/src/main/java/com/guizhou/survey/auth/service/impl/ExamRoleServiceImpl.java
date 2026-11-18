package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.dto.ExamRoleSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamRoleVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamRoleQuestionnaireMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.support.AdminOnly;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.auth.support.LoginSnapshotCache;
import com.guizhou.survey.auth.support.ExamQuestionnaireSelectionCache;
import com.guizhou.survey.auth.service.ExamRoleService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * 角色字典的读写 —— 全是单表操作，走 MyBatis-Plus（项目规约：单表不写 XML）。
 */
@Service
@RequiredArgsConstructor
public class ExamRoleServiceImpl implements ExamRoleService {

    private final ExamRoleMapper examRoleMapper;
    private final ExamRoleQuestionnaireMapper examRoleQuestionnaireMapper;
    private final ExamUserMapper examUserMapper;
    private final LoginSnapshotCache loginSnapshotCache;
    private final ExamQuestionnaireSelectionCache questionnaireSelectionCache;

    @Override
    public List<ExamRoleVO> list() {
        // 角色字典与挂卷页统一按 sortNo、id 升序，避免不同页面出现不同顺序。
        return examRoleMapper.selectList(new LambdaQueryWrapper<ExamRole>()
                        .orderByAsc(ExamRole::getSortNo)
                        .orderByAsc(ExamRole::getId))
                .stream()
                .map(r -> new ExamRoleVO(r.getId(), r.getCode(), r.getName(),
                        r.getSortNo(), r.getStatus()))
                .toList();
    }

    @Override
    public List<ExamRoleVO> enabledOptions() {
        return examRoleMapper.selectList(new LambdaQueryWrapper<ExamRole>()
                        .select(ExamRole::getId, ExamRole::getCode, ExamRole::getName,
                                ExamRole::getSortNo, ExamRole::getStatus)
                        .eq(ExamRole::getStatus, 1)
                        .orderByAsc(ExamRole::getSortNo)
                        .orderByAsc(ExamRole::getId))
                .stream()
                .filter(role -> Integer.valueOf(1).equals(role.getStatus()))
                .map(r -> new ExamRoleVO(r.getId(), r.getCode(), r.getName(),
                        r.getSortNo(), r.getStatus()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer create(ExamRoleSaveDTO dto) {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_ADD);
        String code = dto.getCode().trim();
        // code 唯一性只能在这一层挡：exam_role 的 DDL 只有主键，没有 uk_code
        // （实体注释里写的"uk_code 唯一"是规划，库里并没有建）。
        // 重复 code 会让「按 code 找角色」拿到不确定的一条，登录与年级校验都跟着错
        if (examRoleMapper.selectCount(new LambdaQueryWrapper<ExamRole>()
                .eq(ExamRole::getCode, code)) > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色编码已存在：" + code);
        }

        ExamRole role = new ExamRole();
        role.setCode(code);
        role.setName(dto.getName().trim());
        // code 是唯一键，其余两项给默认值：不传 sortNo 就排最前（0），
        // 不传 status 就启用 —— 新建角色默认可用，停用是显式动作
        role.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        role.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        examRoleMapper.insert(role);
        if (role.getId() == null) throw new IllegalStateException("新建角色未返回 ID");
        questionnaireSelectionCache.evictAfterCommit(role.getId());
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Integer id, ExamRoleSaveDTO dto) {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_EDIT);
        ExamRole exist = examRoleMapper.selectForUpdate(id);
        if (exist == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在，请刷新页面重试");
        }

        // code 创建后不可改：学段靠 code 的后缀判断（student_ 开头 + _primary/_junior 结尾），
        // 改掉会让「小学学生填八年级」这类校验静默失效，而且不报错 —— 比报错危险得多
        if (!exist.getCode().equals(dto.getCode().trim())) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色编码创建后不可修改");
        }

        // 只更新这三个字段；sortNo / status 传 null 时 MP 默认不拼进 SQL，等于"不改"
        ExamRole update = new ExamRole();
        update.setId(id);
        update.setName(dto.getName().trim());
        update.setSortNo(dto.getSortNo());
        update.setStatus(dto.getStatus());
        examRoleMapper.updateById(update);
        // 角色名/启停都进了登录快照，且影响的是挂在该角色下的所有人 ——
        // 按账号删不划算，直接整份丢弃，下次登录重新回填
        questionnaireSelectionCache.evictAfterCommit(id);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { loginSnapshotCache.clear(); }
            });
        } else {
            loginSnapshotCache.clear();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id) {
        PermissionChecker.require(PermissionCodes.ANSWER_ROLE_REMOVE);
        ExamRole exist = examRoleMapper.selectForUpdate(id);
        if (exist == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "角色不存在，请刷新页面重试");
        }
        Long userCount = examUserMapper.selectCount(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getRoleId, id));
        if (userCount != null && userCount > 0) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "该角色下还有 " + userCount + " 名答卷者，请先调整或删除名单后再删除角色");
        }

        examRoleQuestionnaireMapper.delete(new LambdaQueryWrapper<ExamRoleQuestionnaire>()
                .eq(ExamRoleQuestionnaire::getRoleId, id));
        examRoleMapper.deleteById(id);
        questionnaireSelectionCache.evictAfterCommit(id);
    }
}
