package com.company.approval.audit;

import java.time.OffsetDateTime;

/** 회계 자료의 처리 기록 한 건. before와 after는 바뀐 값의 JSON이다. */
public record AccountingAuditLog(Long id, String entityType, Long entityId, String userName, String action,
                                 String beforeData, String afterData, String reason, OffsetDateTime createdAt) {
}