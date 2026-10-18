package com.guizhou.survey.config;

import com.guizhou.survey.interceptor.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 装配：把拦截器挂到 URL 上。
 *
 * 拦截器加 @Component 只是"创建了对象"，没有这一步它一次都不会执行 ——
 * 这是新手最常见的"我明明写了拦截器为什么不生效"。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",   // 后台登录本身当然不能要求先登录
                        "/api/exam/login",   // 答卷端登录同理：这时候还没 token
                        // 问卷选项列表也得豁免：登录页要先渲染级联选择器，学生才点得到登录按钮。
                        // 里面只有问卷编号和名称，不含任何学生数据，公开无风险。
                        "/api/exam/questionnaires",
                        // 登出也必须豁免：它要做的事就是「让这个 token 失效」。
                        // 如果要求「先登录才能登出」，token 一旦过期，再点退出就是 401，
                        // 前端会误以为又出了别的问题 —— 而这时最该做的就是安静地清干净。
                        "/api/auth/logout",
                        "/api/exam/logout",
                        "/api/ping",         // 健康探针，给运维/负载均衡用
                        "/error"             // 异常转发路径，拦了会把真实错误盖成 401
                )
                .order(1);
    }
}
