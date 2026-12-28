package com.company.approval.signature;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SignatureMapper {

    String findStoredName(@Param("userId") Long userId);

    void save(@Param("userId") Long userId, @Param("storedName") String storedName);
}
