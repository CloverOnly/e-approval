package com.company.approval.audit;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/** 카드, 증빙, 마감처럼 문서가 아닌 회계 자료의 처리 기록. */
@Service
public class AccountingAuditService {

    public static final int PAGE_SIZE = 50;

    private final AccountingAuditMapper mapper;
    private final AuditService auditService;
    private final JsonMapper json;

    public AccountingAuditService(AccountingAuditMapper mapper, AuditService auditService, JsonMapper json) {
        this.mapper = mapper;
        this.auditService = auditService;
        this.json = json;
    }

    /** 업무와 같은 트랜잭션에서 부른다. 기록을 남기지 못하면 업무도 취소된다. */
    public void record(String entityType, Long entityId, Long userId, String action,
                       Map<String, ?> before, Map<String, ?> after, String reason) {
        mapper.insert(entityType, entityId, userId, action, write(before), write(after), reason, auditService.clientIp());
    }

    public List<AccountingAuditLog> history(String entityType, Long entityId) {
        return mapper.search(entityType, entityId, 200, 0);
    }

    /** 다음 쪽이 있는지 알 수 있게 한 건 더 읽는다. */
    public List<AccountingAuditLog> page(String entityType, int page) {
        return mapper.search(entityType, null, PAGE_SIZE + 1, page * PAGE_SIZE);
    }

    private String write(Map<String, ?> values) {
        return values == null ? null : json.writeValueAsString(values);
    }
}