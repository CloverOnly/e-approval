package com.company.approval.notice;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/NoticeMapper.xml에 있다. */
@Mapper
public interface NoticeMapper {

    /** 최근에 쓴 공지부터 찾는다. */
    List<Notice> findLatest(@Param("limit") int limit, @Param("offset") long offset);

    Notice findById(@Param("id") Long id);

    void insert(Notice notice);

    /** 고친 행 수. 그 사이 지워졌으면 0이다. */
    int update(Notice notice);

    void delete(@Param("id") Long id);
}
