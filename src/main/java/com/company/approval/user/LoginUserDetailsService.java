package com.company.approval.user;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** 로그인할 때 Spring Security가 호출한다. 비밀번호 비교는 Spring Security가 한다. */
@Service
public class LoginUserDetailsService implements UserDetailsService {

    private final UserMapper userMapper;

    public LoginUserDetailsService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDetails loadUserByUsername(String loginId) {
        User user = userMapper.findByLoginId(loginId);
        if (user == null) {
            throw new UsernameNotFoundException("사용자를 찾을 수 없습니다.");
        }
        String[] roles = userMapper.findRoles(user.getId()).toArray(String[]::new);
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getLoginId())
                .password(user.getPasswordHash())
                .roles(roles)
                .disabled(!user.isEnabled())
                .build();
    }
}
