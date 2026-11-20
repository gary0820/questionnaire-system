package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.model.ExamineeOrgRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 答卷者。
 *
 * <p>单表增删改查走 BaseMapper；SQL 里一旦出现第二张表，就写在
 * {@code resources/mapper/ExamUserMapper.xml} —— 这是项目规矩。
 *
 * <p><b>分页不用 MP 的 {@code PaginationInnerInterceptor}：</b>
 * 名单这条是多表关联，分页 SQL（含 {@code LIMIT} 与 {@code COUNT}）全部手写在 XML 里。
 * 因此本接口的两个分页方法<b>都不接收 {@code IPage}</b> —— 分页插件只拦带着 IPage 参数的方法，
 * 不传它，插件就完全不介入，XML 里写什么就执行什么，SQL 完全可控。
 *
 */
@Mapper
public interface ExamUserMapper extends BaseMapper<ExamUser> {

    /**
     * 名单导入：单条 SQL 批量新增。
     *
     * @param users 已校验、批内去重后的新账号
     * @return 实际插入行数
     */
    int batchInsert(@Param("users") List<ExamUser> users);

    /**
     * 名单导入：单条 SQL 批量新增或覆盖。
     *
     * <p>冲突键是 {@code uk_username}。重复账号只覆盖姓名、学校、地区、年级和角色，
     * 不覆盖密码与启停状态；空字段保持数据库原值。
     *
     * @param users 已校验、批内去重后的导入行
     * @return MySQL 受影响行数
     */
    int batchUpsert(@Param("users") List<ExamUser> users);

    /**
     * 查询指定学校 ID 在库里已有的学校身份，供名单导入前置校验。
     *
     * <p>按二进制值分组，避免数据库默认排序规则把全角/半角或尾随空格差异合并，
     * 导致导入校验漏掉真正的多学校身份。
     *
     * @param schoolIds 本批涉及的学校 ID，调用方需控制在 1000 个以内
     * @return 每个 school_id 的市州、区县、学校名称组合
     */
    List<ExamineeOrgRow> listSchoolIdentities(@Param("schoolIds") Collection<String> schoolIds);

    /**
     * 名单分页第一阶段：只取当前页主键。
     *
     * <p>为什么是 LEFT JOIN 而不是 INNER JOIN：{@code exam_user.role_id} 没有物理外键，
     * 角色被删、或导入时写错 id 的行必须仍然出现在名单里 ——
     * 否则管理员根本看不到这个人，也就没法修。这类行的 roleCode / roleName 为 null，
     * 前端按既定逻辑降级显示 roleId。
     *
     * @param dto           全部可选筛选条件
     * @param offset        跳过行数，由 Service 用锚点缩到单个块内
     * @param limit         本页最多几行，由 Service 限制过上限
     * @param reverse       无锚点时是否从主键另一端读取
     * @param usernameUpper 账号前缀的精确上界
     * @param anchorUserId  最近分页锚点；不传表示从索引端点开始
     * @return 当前页主键，按主键倒序；reverse=true 时为正序
     */
    List<Long> selectPageIdsWithRole(@Param("dto") ExamUserPageDTO dto,
                                     @Param("offset") long offset,
                                     @Param("limit") int limit,
                                     @Param("reverse") boolean reverse,
                                     @Param("usernameUpper") String usernameUpper,
                                     @Param("anchorUserId") Long anchorUserId);

    /** 数据范围受限时的名单分页，只返回授权学校下的答卷者主键。 */
    List<Long> selectPageIdsWithRoleScoped(@Param("dto") ExamUserPageDTO dto,
                                            @Param("offset") long offset,
                                            @Param("limit") int limit,
                                            @Param("reverse") boolean reverse,
                                            @Param("usernameUpper") String usernameUpper,
                                            @Param("anchorUserId") Long anchorUserId,
                                            @Param("schoolScopes") List<SchoolScopeVO> schoolScopes);

    /** 名单分页第二阶段：只按当页主键回表并关联角色字典。 */
    List<ExamUserPageVO.Item> selectPageByIdsWithRole(@Param("ids") List<Long> ids);

    /**
     * 名单总数 —— 与 {@link #selectPageIdsWithRole} 用<b>同一段 where</b>（XML 里抽成了 sql 片段），
     * 两处条件不会跑偏。
     *
     * <p>为什么不 JOIN exam_role：这里的筛选条件全部落在 {@code u} 上，
     * 关联一张字典表只为数行数没有意义。若将来加了「按角色名搜索」的条件，
     * 这个方法必须同步补 JOIN，否则 count 与 list 会对不上。
     */
    long countWithRole(@Param("dto") ExamUserPageDTO dto,
                       @Param("usernameUpper") String usernameUpper);

    /** 数据范围受限时的名单总数，过滤条件与分页查询完全一致。 */
    long countWithRoleScoped(@Param("dto") ExamUserPageDTO dto,
                             @Param("usernameUpper") String usernameUpper,
                             @Param("schoolScopes") List<SchoolScopeVO> schoolScopes);

    /** 按角色聚合当前数据范围内的名单人数；schoolScopes 为 null 表示不限学校。 */
    List<RoleUserCountVO> countByRole(@Param("schoolScopes") List<SchoolScopeVO> schoolScopes);

    /**
     * 按问卷筛「应签名单」的答卷者 id —— 只出主键，给 report 算未提交名单用。
     *
     * <p>为什么手写 XML：要关联 {@code exam_role_questionnaire}（按问卷反查角色），
     * 并根据是否有资料条件切换到不同执行计划。<b>只在传了 questionnaireId 时调用</b>；
     * 不带问卷的纯单表筛选走 Service 里的 MyBatis-Plus 分支
     * —— 项目规约：单表走 MP，出 JOIN 才写 XML。
     *
     * <p>大批量调用使用 afterId + limit 做键集分页；不传 limit 时保持旧的全量返回行为。
     *
     * @param dto 必须带 questionnaireId（由 Service 保证），其余条件可选
     * @return id 列表，按 id 升序；未传 afterId 时从 0 开始走索引范围扫描
     */
    List<Long> selectIdsByQuestionnaire(@Param("dto") ExamUserIdQueryDTO dto);

    /**
     * 按市/州统计某套卷的应签人数 —— report 做「各市州提交进度」的分母。
     *
     * <p>为什么不能拿 {@link #selectIdsByQuestionnaire} 的结果在 Java 里分组：
     * 那样要先把几万个 id 拉回来，再逐个人去查地区（N 次查询或一次超大 IN），
     * 等于把本该由数据库做的分组搬到服务里做。这条聚合在 SQL 里一次算完。
     *
     * <p>uk_role_questionnaire 保证每个角色对同一套问卷只有一条映射，
     * 因此 JOIN 不会放大用户行数，可直接使用 COUNT(*)。
     *
     * <p>city 为 null 的分组照实返回（导入时地区列可留空）—— 过滤掉会让
     * 「各市州人数之和」小于应签总数，报表分母对不上更难查。
     *
     * @param questionnaireId 问卷 id
     * @return 每个市/州一行，按 city 升序；该卷没有任何应签人时返回空列表
     */
    List<CityUserCountVO> countByCity(@Param("questionnaireId") Integer questionnaireId);

    /**
     * 按市/州 + 区县统计某套卷的应签人数 —— report「市州明细」下拉看各区县时用的分母。
     *
     * <p>口径与 {@link #countByCity} 完全一致（status=1 且角色挂到这套卷），
     * 只是多分一层组：所以同一个市州的区县之和 = 该市州的汇总值。
     *
     * <p>一次查全省（88 个区县，几百行），不做「按市分批」：
     * 调用方拿到后本地按 city 分组，展开任意市州都不再发请求。
     */
    List<CityCountyCountVO> countByCounty(@Param("questionnaireId") Integer questionnaireId);

    /** 按用户 id 集合聚合市州、区县人数，供答卷报表使用。 */
    List<UserRegionCountVO> countRegionsByIds(@Param("ids") List<Long> ids);
}
