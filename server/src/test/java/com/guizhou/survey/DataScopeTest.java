package com.guizhou.survey;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.DataScopeHelper;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.entity.Roster;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 阶段 1.4 验收：数据范围过滤。
 *
 * <p>这个测试不启动 Spring、不连数据库 —— 因为 DataScopeHelper 只依赖
 * UserContext 这个 ThreadLocal，它做的事就是"往 wrapper 上挂条件"。
 * 纯单元测试跑得快、也不受环境干扰，这类纯逻辑没必要拖一个 Spring 上下文。
 *
 * <p>断言方式：直接看 wrapper 生成的 SQL 片段和参数值。
 */
class DataScopeTest {

    /**
     * LambdaQueryWrapper 的列名是"从方法引用反推实体字段"得来的，
     * 正常要等 MyBatis-Plus 在 Spring 启动时注册 Mapper 才有这份缓存（TableInfo）。
     * 纯单元测试没有 Spring 上下文，所以要手动初始化一次 ——
     * 否则会报 can not find lambda cache for this entity。
     */
    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Roster.class);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private static void login(String role, String scopeType, String scopeValue) {
        UserContext.set(LoginUser.builder()
                .userId(1L).username("tester").realName("测试员")
                .role(role).scopeType(scopeType).scopeValue(scopeValue)
                .build());
    }

    private static LambdaQueryWrapper<Roster> wrap() {
        LambdaQueryWrapper<Roster> w = new LambdaQueryWrapper<>();
        DataScopeHelper.apply(w, Roster::getCity, Roster::getCounty, Roster::getSchoolCode);
        return w;
    }

    @Test
    @DisplayName("管理员（role=admin）→ 不追加任何条件")
    void adminSeesAll() {
        login("admin", "province", "");
        assertThat(wrap().getSqlSegment()).isEmpty();
    }

    @Test
    @DisplayName("省级账号 → 不追加任何条件")
    void provinceSeesAll() {
        login("viewer", "province", "");
        assertThat(wrap().getSqlSegment()).isEmpty();
    }

    @Test
    @DisplayName("市级账号 → 只追加 city 条件，且值来自会话")
    void cityIsLocked() {
        login("viewer", "city", "贵阳市");
        LambdaQueryWrapper<Roster> w = wrap();
        assertThat(w.getSqlSegment()).contains("city");
        assertThat(w.getParamNameValuePairs()).containsValue("贵阳市");
    }

    @Test
    @DisplayName("区县账号 → 只追加 county 条件")
    void countyIsLocked() {
        login("viewer", "county", "云岩区");
        LambdaQueryWrapper<Roster> w = wrap();
        assertThat(w.getSqlSegment()).contains("county");
        assertThat(w.getParamNameValuePairs()).containsValue("云岩区");
    }

    @Test
    @DisplayName("学校账号 → 追加 school_code 条件")
    void schoolIsLocked() {
        login("viewer", "school", "GY001");
        LambdaQueryWrapper<Roster> w = wrap();
        assertThat(w.getSqlSegment()).contains("school_code");
        assertThat(w.getParamNameValuePairs()).containsValue("GY001");
    }

    @Test
    @DisplayName("scope_type 是脏数据 → 直接报错，绝不退化成看全省")
    void unknownScopeFailsClosed() {
        login("viewer", "galaxy", "");
        assertThatThrownBy(DataScopeTest::wrap)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("数据范围配置非法");
    }

    @Test
    @DisplayName("非省级账号但 scope_value 为空 → 报错，绝不放行")
    void emptyScopeValueFailsClosed() {
        login("viewer", "county", "  ");
        assertThatThrownBy(DataScopeTest::wrap)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未配置管辖范围");
    }

    @Test
    @DisplayName("没登录就调 → 401，不会静默返回空条件")
    void noSessionFailsClosed() {
        assertThatThrownBy(DataScopeTest::wrap)
                .isInstanceOf(BizException.class)
                .hasMessageContaining("未登录");
    }

    @Test
    @DisplayName("isUnrestricted：只有管理员与省级为 true")
    void unrestrictedFlag() {
        login("admin", "province", "");
        assertThat(DataScopeHelper.isUnrestricted()).isTrue();

        login("viewer", "province", "");
        assertThat(DataScopeHelper.isUnrestricted()).isTrue();

        login("viewer", "city", "贵阳市");
        assertThat(DataScopeHelper.isUnrestricted()).isFalse();
    }
}
