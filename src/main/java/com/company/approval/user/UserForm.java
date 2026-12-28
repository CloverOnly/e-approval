package com.company.approval.user;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 관리자 화면에서 계정을 만들거나 고칠 때 입력한 값. */
public class UserForm {

    private String loginId;
    private String password;
    private String name;
    private String positionName;
    private boolean enabled;
    private BigDecimal grantedDays;
    private List<String> roles = new ArrayList<>();

    public String getLoginId() { return loginId; }
    public void setLoginId(String loginId) { this.loginId = loginId; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPositionName() { return positionName; }
    public void setPositionName(String positionName) { this.positionName = positionName; }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public BigDecimal getGrantedDays() { return grantedDays; }
    public void setGrantedDays(BigDecimal grantedDays) { this.grantedDays = grantedDays; }

    public List<String> getRoles() { return roles; }
    public void setRoles(List<String> roles) { this.roles = roles; }
}
