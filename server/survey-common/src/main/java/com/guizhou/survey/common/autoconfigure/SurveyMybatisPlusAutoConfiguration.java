package com.guizhou.survey.common.autoconfigure;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * MyBatis-Plus 插件装配。
 *
 * <p>{@code @ConditionalOnClass} 让网关、report 这类不接数据库的模块自动跳过。
 */
@AutoConfiguration
@ConditionalOnClass(MybatisPlusInterceptor.class)
public class SurveyMybatisPlusAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        // 前端传 size=999999 想一次拉全表？强制压到 500 条
        pagination.setMaxLimit(500L);

        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
