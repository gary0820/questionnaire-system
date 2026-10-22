package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 答卷者名单的实现。
 *
 * <p><b>多表查询一律写 XML</b> —— 项目规矩是「单表走 MP，JOIN 手写 XML」。
 * 而且名单这条的<b>分页 SQL 也是手写的</b>（{@code LIMIT} + {@code COUNT} 都在 XML 里），
 * 不走 MP 的 {@code PaginationInnerInterceptor}：
 * 分页一旦掺进多表关联，SQL 交给插件去拼就不受控了，出问题只能猜它生成了什么。
 *
 * <p>代价是分页参数的安全边界要自己兜住（{@link #MAX_PAGE_SIZE}），
 * 见 {@link #page} 第 1 步。
 *
 * <ul>
 *   <li><b>JOIN 之后角色中文名由库直接给出</b>，不用先全量捞角色字典建 Map
 *       再在 Java 里逐个 get —— 那样每个请求多一次查库 + 一遍 Stream。</li>
 *   <li><b>必须是 LEFT JOIN</b>：分库后没有物理外键，role_id 指向的角色可能被删
 *       或导入时写错。这些人必须仍出现在名单里（否则管理员看不到、也没法修），
 *       其 roleCode / roleName 为 null，前端按既定逻辑降级显示 roleId。</li>
 * </ul>
 *
 * <p>单表操作仍用 LambdaQueryWrapper：条件是 boolean 重载，false 时不拼 ——
 * "没传就不限"靠它实现。
 */
@Service
@RequiredArgsConstructor
public class ExamUserServiceImpl implements ExamUserService {
    /** 新增时的默认初始密码。明文入库，首次登录成功后由登录逻辑升级为 BCrypt */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 批量回显档案时单次 IN 的上限。几万 id 一次拼进去 SQL 文本过长、执行计划膨胀 */
    private static final int BRIEF_BATCH_SIZE = 1000;

    /**
     * 名单页每页条数上限。
     *
     * <p>分页改成手写 SQL 之后，MP 那个 {@code pagination.setMaxLimit(500)} 就管不到这里了，
     * 这是唯一的闸：不封顶的话，传 {@code size=999999} 就能把整张表拉进内存。
     * 前端 ProTable 的可选项是 10/20/50/100，200 留了一倍余量。
     */
    private static final int MAX_PAGE_SIZE = 200;

    /** 没传 / 传了非法值时的默认每页条数，与前端 ProTable 的默认值一致 */
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;

    @Override
    public ExamUserPageVO page(ExamUserPageDTO dto) {
        // 1. 分页参数收口。分页插件已经不用了，page < 1、size 越界都不会有人替你纠正 ——
        //    尤其是 size，不封顶的话前端传个 999999 就能把整张表拉进内存。
        int pageNo = (dto.getPage() == null || dto.getPage() < 1) ? 1 : dto.getPage();
        int pageSize = (dto.getSize() == null || dto.getSize() < 1)
                ? DEFAULT_PAGE_SIZE
                : Math.min(dto.getSize(), MAX_PAGE_SIZE);
        long offset = (long) (pageNo - 1) * pageSize;

        // 2. 先数总数。总数为 0 就直接返回空页，省掉一次注定查不到数据的查询
        long total = examUserMapper.countWithRole(dto);
        List<ExamUserPageVO.Item> rows = total == 0
                ? List.of()
                : examUserMapper.selectPageWithRole(dto, offset, pageSize);

        ExamUserPageVO vo = new ExamUserPageVO();
        vo.setTotal(total);
        vo.setList(rows);
        return vo;
    }
    @Override
    public Long create(ExamUserSaveDTO dto) {
        // 1. 账号查重：exam_user 上没有唯一索引（8 张表只留主键），只能应用层挡
        Long same = examUserMapper.selectCount(new LambdaQueryWrapper<ExamUser>()
                .eq(ExamUser::getUsername, dto.getUsername()));
        if (same != null && same > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号已存在：" + dto.getUsername());
        }

        // 2. 角色必须存在：role_id 没有物理外键，写错也能插，但登录时会"该账号没有角色"
        if (examRoleMapper.selectById(dto.getRoleId()) == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选角色不存在，请刷新页面重试");
        }

        // 3. 落库。密码存明文（懒加密会处理），status 固定 1
        ExamUser user = new ExamUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(StringUtils.hasText(dto.getPassword()) ? dto.getPassword() : DEFAULT_PASSWORD);
        user.setRealName(dto.getRealName());
        user.setSchoolName(dto.getSchoolName());
        user.setCity(dto.getCity());
        user.setCounty(dto.getCounty());
        user.setGrade(dto.getGrade());
        user.setRoleId(dto.getRoleId());
        user.setStatus(1);
        examUserMapper.insert(user);   // MP 会把自增 id 回填到 user.id
        return user.getId();
    }

    @Override
    public List<UserBriefVO> listBriefByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        // 去重去空：一份问卷里同一个人可能交过多次（每次提交一行），
        // 直接 IN 会让列表白白膨胀几倍
        List<Long> distinctIds = ids.stream().filter(Objects::nonNull).distinct().toList();
        if (distinctIds.isEmpty()) {
            return List.of();
        }

        List<UserBriefVO> result = new ArrayList<>(distinctIds.size());
        // 分批查：单批 1000 条时 SQL 文本只有几十 KB，MySQL 解析和主键定位都还很快；
        // 一次塞几万个会顶到 max_allowed_packet 边缘，且执行计划退化
        for (int from = 0; from < distinctIds.size(); from += BRIEF_BATCH_SIZE) {
            List<Long> batch = distinctIds.subList(
                    from, Math.min(from + BRIEF_BATCH_SIZE, distinctIds.size()));

            // 只 select 用到的 6 列 —— password 连查都不查，比"查了不放进 VO"更彻底
            examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                            .select(ExamUser::getId, ExamUser::getUsername, ExamUser::getRealName,
                                    ExamUser::getSchoolName, ExamUser::getCity, ExamUser::getCounty)
                            .in(ExamUser::getId, batch)
                            .orderByAsc(ExamUser::getId))
                    .forEach(u -> result.add(new UserBriefVO(
                            u.getId(), u.getUsername(), u.getRealName(),
                            u.getSchoolName(), u.getCity(), u.getCounty())));
        }

        // 入参顺序不可控、又是分批查的，排一次让返回结果可复现
        result.sort(Comparator.comparing(UserBriefVO::getId));
        return result;
    }
}
