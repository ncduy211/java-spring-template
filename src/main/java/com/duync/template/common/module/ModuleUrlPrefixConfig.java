package com.duync.template.common.module;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Gắn tiền tố URL cho controller của từng phân hệ theo gói của nó (/identity, /catalog…): ứng dụng không có
// context-path mà URL /<phân hệ>/api/... vẫn tách riêng từng phân hệ. Một chỗ cho mọi phân hệ, không lặp ở từng gói.
@Configuration
public class ModuleUrlPrefixConfig implements WebMvcConfigurer {

    // Mỗi phân hệ trong AppModule một tiền tố, áp cho mọi controller nằm trong gói của phân hệ đó.
    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        for (AppModule module : AppModule.values()) {
            configurer.addPathPrefix(module.getUrlPrefix(),
                    HandlerTypePredicate.forBasePackage(module.getBasePackage()));
        }
    }
}
