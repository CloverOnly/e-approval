package com.company.approval.common;

import com.company.approval.user.User;
import com.company.approval.user.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 요청마다 사용자를 DB에서 다시 읽는다.
 * 로그인한 뒤에 계정이 중지되거나 권한이 바뀌어도 바로 반영하기 위해서다.
 */
@Component
public class CurrentUserInterceptor implements HandlerInterceptor {

    static final String ATTRIBUTE = CurrentUserInterceptor.class.getName();

    private final UserService userService;

    public CurrentUserInterceptor(UserService userService) {
        this.userService = userService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Principal principal = request.getUserPrincipal();
        if (principal == null) {
            return true;
        }
        User user = userService.getByLoginId(principal.getName());
        if (!user.isEnabled()) {
            new SecurityContextLogoutHandler().logout(request, response, null);
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        request.setAttribute(ATTRIBUTE, user);
        if (user.isMustChangePassword() && !pathOf(request).startsWith("/profile")) {
            response.sendRedirect(request.getContextPath() + "/profile");
            return false;
        }
        return true;
    }

    static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
