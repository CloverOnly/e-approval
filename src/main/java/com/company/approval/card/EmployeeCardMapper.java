package com.company.approval.card;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/EmployeeCardMapper.xml에 있다. */
@Mapper
public interface EmployeeCardMapper {

    EmployeeCard findCard(@Param("userId") Long userId);

    List<CardHistory> findHistories(@Param("userId") Long userId, @Param("kind") String kind);

    void saveCard(@Param("userId") Long userId, @Param("card") EmployeeCard card);

    void deleteHistories(@Param("userId") Long userId);

    void insertHistory(@Param("userId") Long userId, @Param("kind") String kind, @Param("lineNo") int lineNo,
                       @Param("line") CardHistory line);

    String findPhotoName(@Param("userId") Long userId);

    void updatePhotoName(@Param("userId") Long userId, @Param("photoName") String photoName);
}
