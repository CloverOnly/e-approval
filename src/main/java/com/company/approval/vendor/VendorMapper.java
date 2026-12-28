package com.company.approval.vendor;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/VendorMapper.xml에 있다. */
@Mapper
public interface VendorMapper {

    /** q가 null이면 모두 찾는다. */
    List<Vendor> search(@Param("q") String q);

    List<String> findNames();

    Vendor findById(@Param("id") Long id);

    void insert(Vendor vendor);

    /** 고친 행 수. 그 사이 지워졌으면 0이다. */
    int update(Vendor vendor);

    void delete(@Param("id") Long id);
}
