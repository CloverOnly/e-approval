package com.company.approval.approval;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/ApprovalMapper.xml에 있다. */
@Mapper
public interface ApprovalMapper {

    Approval findLatest(@Param("documentId") Long documentId);

    void insert(Approval approval);
}
