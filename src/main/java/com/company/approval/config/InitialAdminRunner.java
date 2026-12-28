package com.company.approval.config;

import com.company.approval.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 회원가입 화면이 없으므로, 사용자가 한 명도 없을 때만 관리자 계정을 만든다. */
@Component
public class InitialAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminRunner.class);

    private final UserService userService;
    private final String loginId;
    private final String password;

    public InitialAdminRunner(UserService userService,
                              @Value("${app.admin.login-id}") String loginId,
                              @Value("${app.admin.password}") String password) {
        this.userService = userService;
        this.loginId = loginId;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userService.hasAnyUser()) {
            return;
        }
        if (loginId.isBlank() || password.isBlank()) {
            log.warn(".env에 ADMIN_LOGIN_ID와 ADMIN_PASSWORD가 없어 관리자 계정을 만들지 않았습니다.");
            return;
        }
        userService.createInitialAdmin(loginId, password);
        log.info("최초 관리자 계정을 만들었습니다.");
    }
}
