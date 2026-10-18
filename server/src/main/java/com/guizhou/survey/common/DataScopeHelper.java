package com.guizhou.survey.common;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import org.springframework.util.StringUtils;

/**
 * 数据范围过滤：把"当前账号只能看哪一片"翻译成一段 SQL 条件，追加到查询上。
 *
 * <p>设计上只有一条铁律：范围值永远来自会话（UserContext），永远不来自请求参数。
 * 前端传的 city / county 只可能在"已经授权范围内再收窄"，绝不可能扩大范围。
 * 否则前端把 city 改成别的市，就等于人人都是省长。
 */
public final class DataScopeHelper {

    private DataScopeHelper() {
    }

    /**
     * Lambda 版：类型安全，推荐业务代码用这个。
     *
     * <p>为什么把三列当参数传进来、而不是写死 Roster::getCity：
     * 这个 helper 要给 answer_sheet / answer_item / roster 等所有带冗余维度的表用，
     * 各表字段名不一定相同。传方法引用既能复用到所有表，又保留了编译器检查字段名。
     *
     * @param cityCol   实体里"市/州"那一列
     * @param countyCol 实体里"区县"那一列
     * @param schoolCol 实体里"学校代码"那一列
     */
    public static <T> void apply(LambdaQueryWrapper<T> wrapper,
                                 SFunction<T, ?> cityCol,
                                 SFunction<T, ?> countyCol,
                                 SFunction<T, ?> schoolCol) {
        LoginUser user = UserContext.require();
        ScopeType type = resolve(user);
        if (type == null) {
            return;                       // 管理员 / 省级：不追加条件
        }

        String value = user.getScopeValue();
        switch (type) {
            case PROVINCE -> { }          // 走不到，resolve 已返回 null
            case CITY     -> wrapper.eq(cityCol, value);
            case COUNTY   -> wrapper.eq(countyCol, value);
            case SCHOOL   -> wrapper.eq(schoolCol, value);
        }
    }

    /**
     * 字符串列名版：给自定义 SQL / XML 里的 QueryWrapper 用。
     * 列名必须是代码里写死的常量，绝不能从请求里取。
     */
    public static <T> void apply(QueryWrapper<T> wrapper,
                                 String cityCol, String countyCol, String schoolCol) {
        LoginUser user = UserContext.require();
        ScopeType type = resolve(user);
        if (type == null) {
            return;
        }

        String value = user.getScopeValue();
        switch (type) {
            case PROVINCE -> { }
            case CITY     -> wrapper.eq(cityCol, value);
            case COUNTY   -> wrapper.eq(countyCol, value);
            case SCHOOL   -> wrapper.eq(schoolCol, value);
        }
    }

    /**
     * 当前账号是否"不受范围限制"（管理员或省级）。
     *
     * <p>给 Controller 用：前端传来的筛选参数只有这类账号才允许生效。
     * 市级账号自己传 city 参数？忽略 —— 他的范围已经锁死在本市了。
     */
    public static boolean isUnrestricted() {
        LoginUser user = UserContext.get();
        if (user == null) {
            return false;
        }
        if (isAdmin(user)) {
            return true;
        }
        return ScopeType.PROVINCE == ScopeType.of(user.getScopeType());
    }

    /** 只有管理员与省级账号"看全省"，这两类不加条件。 */
    private static ScopeType resolve(LoginUser user) {
        if (isAdmin(user)) {
            return null;
        }
        ScopeType type = ScopeType.of(user.getScopeType());
        if (type == ScopeType.PROVINCE) {
            return null;
        }
        if (!StringUtils.hasText(user.getScopeValue())) {
            // 配了个"市级账号"却没填哪个市 —— 宁可报错，也不能变成"看全省"
            throw new BizException(ResultCode.FORBIDDEN, "账号未配置管辖范围，请联系管理员");
        }
        return type;
    }

    private static boolean isAdmin(LoginUser user) {
        return Roles.ADMIN.equals(user.getRole());
    }
}
