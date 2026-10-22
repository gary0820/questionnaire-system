package com.guizhou.survey.auth.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * auth 服务的 MyBatis-Plus 扩展配置。
 *
 * <p>目前只有分页插件：MP 不注册它，selectPage 会静默退化成"查全部再截断"，
 * 小数据量看着像生效了，名单涨到几万行才发现内存炸了。
 *
 * <p>放服务本地而不是 common：common 是共享模块，加 Bean 会影响所有依赖方；
 * 别的服务将来要分页，在自己 config 包里照抄一份即可。
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor());
        return interceptor;
    }
}
