package com.company.approval.audit;

import java.time.OffsetDateTime;

public class AuditLog {

    private String userName;
    private String action;
    private OffsetDateTime createdAt;

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
