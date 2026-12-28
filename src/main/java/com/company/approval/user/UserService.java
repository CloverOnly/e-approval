package com.company.approval.user;

import com.company.approval.common.BusinessException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final Set<String> ROLES = Set.of("STAFF", "CEO", "ADMIN", "RECEIVER", "ACCOUNTANT");
    private static final BigDecimal MAX_DAYS = new BigDecimal("366");

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean hasAnyUser() {
        return userMapper.countUsers() > 0;
    }

    public User getByLoginId(String loginId) {
        User user = userMapper.findByLoginId(loginId);
        if (user == null) {
            throw new UsernameNotFoundException("사용자를 찾을 수 없습니다.");
        }
        user.setRoles(userMapper.findRoles(user.getId()));
        return user;
    }

    public User getById(Long id) {
        User user = userMapper.findById(id);
        if (user == null) {
            throw new BusinessException("사용자를 찾을 수 없습니다.");
        }
        return user;
    }

    public List<User> findAll() {
        List<User> users = userMapper.findAll(LocalDate.now().getYear());
        users.forEach(user -> user.setRoles(userMapper.findRoles(user.getId())));
        return users;
    }

    /** 사용자와 권한을 함께 저장한다. 하나라도 실패하면 둘 다 취소된다. */
    @Transactional
    public void createInitialAdmin(String loginId, String rawPassword) {
        insert(loginId, rawPassword, "관리자", null, List.of("ADMIN", "STAFF", "RECEIVER"));
    }

    @Transactional
    public void create(UserForm form) {
        // 로그인 아이디로 사번을 쓴다. 앞자리 0도 사번의 일부라서 숫자가 아닌 문자열로 다룬다
        if (form.getLoginId() == null || !form.getLoginId().matches("[0-9]{8}")) {
            throw new BusinessException("사번은 숫자 8자리로 입력해주세요. 예: 00000001");
        }
        if (userMapper.findByLoginId(form.getLoginId()) != null) {
            throw new BusinessException("이미 있는 사번입니다. 다른 사번을 입력해주세요.");
        }
        checkCommon(form);
        checkPassword(form.getPassword());
        User user = insert(form.getLoginId(), form.getPassword(), form.getName().strip(),
                form.getPositionName(), form.getRoles());
        saveGrantedDays(user.getId(), form.getGrantedDays());
    }

    @Transactional
    public void update(String adminLoginId, Long id, UserForm form) {
        User user = getById(id);
        checkCommon(form);
        // 관리자가 한 명도 남지 않으면 아무도 계정을 고칠 수 없게 된다
        if (user.getLoginId().equals(adminLoginId) && (!form.isEnabled() || !form.getRoles().contains("ADMIN"))) {
            throw new BusinessException("내 계정의 관리 권한이나 사용은 스스로 끌 수 없습니다.");
        }
        user.setName(form.getName().strip());
        user.setPositionName(form.getPositionName());
        user.setEnabled(form.isEnabled());
        userMapper.updateUser(user);
        userMapper.deleteRoles(id);
        form.getRoles().stream().distinct().forEach(role -> userMapper.insertRole(id, role));
        saveGrantedDays(id, form.getGrantedDays());
        if (form.getPassword() != null && !form.getPassword().isBlank()) {
            checkPassword(form.getPassword());
            userMapper.updatePassword(id, passwordEncoder.encode(form.getPassword()), true);
        }
    }

    @Transactional
    public void changePassword(String loginId, String current, String next, String nextAgain) {
        User user = getByLoginId(loginId);
        if (!passwordEncoder.matches(current, user.getPasswordHash())) {
            throw new BusinessException("지금 비밀번호가 맞지 않습니다.");
        }
        if (!next.equals(nextAgain)) {
            throw new BusinessException("새 비밀번호 두 칸이 서로 다릅니다.");
        }
        if (next.equals(current)) {
            throw new BusinessException("지금과 다른 비밀번호를 입력해주세요.");
        }
        checkPassword(next);
        userMapper.updatePassword(user.getId(), passwordEncoder.encode(next), false);
    }

    private User insert(String loginId, String rawPassword, String name, String position, List<String> roles) {
        User user = new User();
        user.setLoginId(loginId);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setName(name);
        user.setPositionName(position);
        user.setMustChangePassword(true);
        userMapper.insertUser(user);
        roles.stream().distinct().forEach(role -> userMapper.insertRole(user.getId(), role));
        return user;
    }

    private void saveGrantedDays(Long userId, BigDecimal days) {
        if (days != null) {
            userMapper.saveGrantedDays(userId, LocalDate.now().getYear(), days);
        }
    }

    private void checkCommon(UserForm form) {
        if (form.getName() == null || form.getName().isBlank() || form.getName().length() > 50) {
            throw new BusinessException("이름을 50자 안으로 입력해주세요.");
        }
        if (form.getPositionName() != null && form.getPositionName().length() > 50) {
            throw new BusinessException("직위를 50자 안으로 입력해주세요.");
        }
        if (form.getRoles() == null || form.getRoles().isEmpty() || !ROLES.containsAll(form.getRoles())) {
            throw new BusinessException("권한을 하나 이상 골라주세요.");
        }
        BigDecimal days = form.getGrantedDays();
        if (days != null && (days.signum() < 0 || days.compareTo(MAX_DAYS) > 0)) {
            throw new BusinessException("연차는 0일부터 366일 사이로 입력해주세요.");
        }
    }

    private void checkPassword(String password) {
        // BCrypt는 72바이트까지만 처리한다
        if (password == null || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException("비밀번호는 8자 이상, 영문 기준 72자 이하로 입력해주세요.");
        }
    }
}
