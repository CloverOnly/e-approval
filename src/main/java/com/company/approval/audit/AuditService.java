package com.company.approval.audit;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditMapper auditMapper;
    private final HttpServletRequest request;   // Spring이 지금 처리 중인 요청으로 연결해 준다

    public AuditService(AuditMapper auditMapper, HttpServletRequest request) {
        this.auditMapper = auditMapper;
        this.request = request;
    }

    public void record(Long documentId, Long userId, String action) {
        auditMapper.insert(documentId, userId, action, clientIp());
    }

    public List<AuditLog> history(Long documentId) {
        return auditMapper.findByDocument(documentId);
    }

    public String clientIp() {
        return request.getRemoteAddr();
    }
}
