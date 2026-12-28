package com.company.approval.config;

import com.company.approval.user.UserService;
import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserService userService) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/css/**", "/js/**").permitAll()
                // 승인은 사장님만 할 수 있다. 화면에서 버튼을 숨기는 것과 별개로 서버에서 막는다.
                .requestMatchers("/approvals/**").access(currentRole(userService, "CEO"))
                // 계정과목과 거래처는 회계 담당자도 관리한다
                .requestMatchers("/admin/accounts/**", "/admin/counter-accounts/**", "/admin/vendors/**")
                    .access(currentRole(userService, "ADMIN", "ACCOUNTANT"))
                .requestMatchers("/admin/**").access(currentRole(userService, "ADMIN"))
                // 공지사항은 누구나 읽고, 쓰고 고치고 지우는 것은 관리자와 사장님만 한다
                .requestMatchers("/notices/new", "/notices/*/edit").access(currentRole(userService, "ADMIN", "CEO"))
                .requestMatchers(HttpMethod.POST, "/notices/**").access(currentRole(userService, "ADMIN", "CEO"))
                // 본인 카드 내역은 누구나 들어오고, 누구의 것인지는 서비스에서 확인한다
                .requestMatchers("/accounting/my/**").authenticated()
                .requestMatchers("/accounting/cards/**", "/accounting/audit/**").access(currentRole(userService, "ADMIN"))
                .requestMatchers("/accounting/**").access(currentRole(userService, "ACCOUNTANT"))
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true))
            .logout(logout -> logout
                .logoutSuccessUrl("/login?logout"));
        return http.build();
    }

    /**
     * 로그인할 때 세션에 담긴 권한 대신 DB의 지금 권한을 본다.
     * hasRole을 쓰면 로그인한 뒤에 권한이 바뀐 사람은 메뉴가 보여도 다시 로그인할 때까지 403이 난다.
     */
    private static AuthorizationManager<RequestAuthorizationContext> currentRole(UserService userService,
                                                                                    String... roles) {
        return (authentication, context) -> {
            Authentication login = authentication.get();
            boolean loggedIn = login != null && login.isAuthenticated()
                    && !(login instanceof AnonymousAuthenticationToken);
            return new AuthorizationDecision(
                    loggedIn && userService.getByLoginId(login.getName()).getRoles().stream()
                            .anyMatch(Set.of(roles)::contains));
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
