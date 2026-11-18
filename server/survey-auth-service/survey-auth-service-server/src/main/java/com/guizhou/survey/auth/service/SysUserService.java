package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.AreaAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserCreateResultVO;
import com.guizhou.survey.auth.api.vo.SysUserPageVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;

import java.util.List;

/**
 * 后台账号（{@code sys_user}）维护。
 *
 * <p>与 {@link ExamUserService} 是两件事，别看错表：
 * 这张表是<b>能进管理端的人</b>（教育局 / 督导室，admin 或 viewer），
 * 那张表是<b>登录答卷端答题的人</b>（学生 / 教师 / 校长 / 学校）。
 *
 * <p>和登录（{@code /api/auth/**}）分开：登录是"认证入口"，这里是"账号维护"。
 * 认证前缀是全站共用、免登录可访问的，把管理接口塞进同一个前缀会破坏它的语义，
 * 也会让网关的白名单规则变得难写。
 */
public interface SysUserService {

    /**
     * 全部后台账号，按 id 升序。
     *
     * <p>为什么不分页：这张表是"谁能进管理端"，正常就几个人到几十个人。
     * 分页只会让前端多写一套分页状态，收益为零。
     *
     * @return 账号列表（不含密码），空表时返回空列表
     */
    List<SysUserVO> list();

    /** 后台账号服务端分页，支持机构子树和关键字筛选。 */
    SysUserPageVO page(SysUserPageRequestDTO dto);

    /** 提交后台账号登录快照全量同步任务，立即返回任务信息。 */
    LoginSyncTaskVO startLoginSnapshotSync();

    /** 查询后台账号登录快照同步任务进度。 */
    LoginSyncTaskVO getLoginSnapshotSyncTask(String taskId);

    /**
     * 新增后台账号。密码明文入库。
     *
     * <p>登录名唯一性只能应用层挡 —— 库里的 {@code uk_username} 是规划，实际只有主键。
     *
     * @param dto 姓名 / 角色 / 机构；登录名和初始密码由服务端生成
     * @return 新账号及一次性初始登录信息
     */
    SysUserCreateResultVO create(SysUserCreateRequestDTO dto);

    /**
     * 编辑后台账号：只改姓名与角色。角色变化时会吊销旧会话，强制按新权限重新登录。
     *
     * @param id  账号 id
     * @param dto 姓名 / 角色
     */
    void update(Long id, SysUserUpdateRequestDTO dto);

    /**
     * 启用 / 停用。
     *
     * <p>停用会<b>顺带吊销该账号的所有 Redis 会话</b> —— 网关只认 Redis 里的会话、
     * 不查库，不删会话的话旧 token 在过期前照样能用，"停用"等于没停。
     *
     * <p>不允许停用自己：管理员一失手就把自己锁在门外，只能进库改回来。
     *
     * @param id     账号 id
     * @param status 1 启用 / 0 停用
     */
    void updateStatus(Long id, Integer status);

    /**
     * 重置密码。sys_user 的密码列保持明文，并吊销旧会话。
     *
     * @param id          账号 id
     * @param rawPassword 新密码明文（长度由 DTO 的 Bean Validation 卡住）
     */
    void resetPassword(Long id, String rawPassword);

    /**
     * 批量删除后台账号。
     * <p>超级管理员、默认普通管理员和当前登录账号不可删除。
     *
     * @param ids 待删除账号 ID
     * @return 实际删除数量
     */
    int batchDelete(List<Long> ids);

    /**
     * 学校账号导出数据，不包含任何超级管理员账号。
     *
     * @return 学校后台账号列表
     */
    List<SchoolAccountExportRowVO> listSchoolAccountsForExport();

    /** 市州机构后台账号导出数据，不包含超级管理员。 */
    List<AreaAccountExportRowVO> listCityAccountsForExport();

    /** 区县机构后台账号导出数据，不包含超级管理员。 */
    List<AreaAccountExportRowVO> listCountyAccountsForExport();
}
