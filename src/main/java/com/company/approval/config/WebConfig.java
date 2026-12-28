package com.company.approval.config;

import com.company.approval.accounting.AccountKind;
import com.company.approval.common.CurrentUserInterceptor;
import com.company.approval.document.DocumentType;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CurrentUserInterceptor currentUserInterceptor;

    public WebConfig(CurrentUserInterceptor currentUserInterceptor) {
        this.currentUserInterceptor = currentUserInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(currentUserInterceptor)
                .excludePathPatterns("/login", "/css/**", "/js/**", "/error");
    }

    /** 주소의 trip을 DocumentType.TRIP으로, accounts를 AccountKind.ACCOUNT로 바꾼다. */
    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, DocumentType.class, DocumentType::fromPath);
        registry.addConverter(String.class, AccountKind.class, AccountKind::fromPath);
    }
}
