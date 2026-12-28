package com.company.approval.corpcard;

import com.company.approval.user.User;
import com.company.approval.user.UserService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** 주소 권한(SecurityConfig)과 별개로 서비스에서도 권한을 확인한다. */
@Component
public class AccountingAccess {

    private final UserService userService;

    public AccountingAccess(UserService userService) {
        this.userService = userService;
    }

    public User anyone(String loginId) {
        return userService.getByLoginId(loginId);
    }

    public User accountant(String loginId) {
        User user = userService.getByLoginId(loginId);
        if (!user.isAccountant()) {
            throw new AccessDeniedException("회계 담당자만 할 수 있습니다.");
        }
        return user;
    }

    public User admin(String loginId) {
        User user = userService.getByLoginId(loginId);
        if (!user.isAdmin()) {
            throw new AccessDeniedException("관리자만 할 수 있습니다.");
        }
        return user;
    }
}