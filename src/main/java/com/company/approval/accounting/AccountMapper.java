package com.company.approval.accounting;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/AccountMapper.xml에 있다. */
@Mapper
public interface AccountMapper {

    List<Account> findAll(@Param("kind") AccountKind kind);

    void insert(@Param("kind") AccountKind kind, @Param("name") String name);

    /** 고친 행 수. 그 사이 지워졌으면 0이다. */
    int update(@Param("kind") AccountKind kind, @Param("id") Long id, @Param("name") String name);

    void delete(@Param("kind") AccountKind kind, @Param("id") Long id);
}
