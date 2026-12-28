package com.company.approval.line;

import com.company.approval.document.DocumentType;
import com.company.approval.user.User;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/LineMapper.xml에 있다. */
@Mapper
public interface LineMapper {

    List<DocumentType> findTypes();

    /** 정하지 않았거나, 정한 사람이 더는 승인할 수 없으면 null이다. */
    User findApprover(@Param("type") DocumentType type);

    /** "사장님 승인 없음"으로 정했는지. */
    boolean isWithoutApproval(@Param("type") DocumentType type);

    void delete(@Param("type") DocumentType type);

    /** userId가 null이면 승인 없음으로 저장한다. */
    void insert(@Param("type") DocumentType type, @Param("userId") Long userId);
}
