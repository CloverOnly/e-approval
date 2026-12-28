package com.company.approval.audit;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 추가와 조회만 한다. 고치거나 지우는 것은 DB 트리거도 막는다. */
@Mapper
public interface AccountingAuditMapper {

    void insert(@Param("entityType") String entityType, @Param("entityId") Long entityId, @Param("userId") Long userId,
                @Param("action") String action, @Param("before") String before, @Param("after") String after,
                @Param("reason") String reason, @Param("ip") String ip);

    List<AccountingAuditLog> search(@Param("entityType") String entityType, @Param("entityId") Long entityId,
                                    @Param("limit") int limit, @Param("offset") int offset);
}