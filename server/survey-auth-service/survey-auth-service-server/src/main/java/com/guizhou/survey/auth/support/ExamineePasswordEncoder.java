package com.guizhou.survey.auth.support;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 考生端专用的 BCrypt 编码器（强度由 {@code AuthConfig} 传入）。
 *
 * <p><b>为什么要单独一个类型</b>：管理端那条 {@code PasswordEncoder} Bean 的实例
 * 也是 {@code BCryptPasswordEncoder}，只是声明类型写的接口。按具体类型注入时
 * Spring 会把两个候选都算上，{@code @Primary} 又把它指回管理端那个 ——
 * 结果考生密码依旧按管理端强度计算，且不报任何错。
 * 换成一个独立子类后类型唯一，注入不可能走错。
 *
 * <p>它本身无状态（父类只持有一个 {@code SecureRandom}），可以被多个线程共用。
 */
public class ExamineePasswordEncoder extends BCryptPasswordEncoder {

    public ExamineePasswordEncoder(int strength) {
        super(strength);
    }
}
