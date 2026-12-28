package com.company.approval.user;

import java.math.BigDecimal;
import java.util.List;

/** users 테이블 한 행. MyBatis가 값을 넣을 수 있게 일반 클래스로 둔다. */
public class User {

    private Long id;
    private String loginId;
    private String passwordHash;
    private String name;
    private String positionName;
    private boolean enabled = true;
    private boolean mustChangePassword;
    private BigDecimal grantedDays;   // 관리자 화면에서만 채운다
    private List<String> roles = List.of();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getLoginId() { return loginId; }
    public void setLoginId(String loginId) { this.loginId = loginId; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPositionName() { return positionName; }
    public void setPositionName(String positionName) { this.positionName = positionName; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }

    public BigDecimal getGrantedDays() { return grantedDays; }
    public void setGrantedDays(BigDecimal grantedDays) { this.grantedDays = grantedDays; }

    public List<String> getRoles() { return roles; }
    public void setRoles(List<String> roles) { this.roles = roles; }

    public boolean isCeo() { return roles.contains("CEO"); }
    public boolean isReceiver() { return roles.contains("RECEIVER"); }
    public boolean isAdmin() { return roles.contains("ADMIN"); }
    /** 공지사항을 쓰고 고치고 지울 수 있는 사람. SecurityConfig의 권한과 맞춘다. */
    public boolean isNoticeWriter() { return isAdmin() || isCeo(); }
    public boolean isAccountant() { return roles.contains("ACCOUNTANT"); }
}