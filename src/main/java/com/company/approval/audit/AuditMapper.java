package com.company.approval.audit;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 감사 기록은 추가와 조회만 한다. 수정과 삭제 메서드는 만들지 않는다. */
@Mapper
public interface AuditMapper {

    void insert(@Param("documentId") Long documentId, @Param("userId") Long userId,
                @Param("action") String action, @Param("ip") String ip);

    List<AuditLog> findByDocument(@Param("documentId") Long documentId);
}
