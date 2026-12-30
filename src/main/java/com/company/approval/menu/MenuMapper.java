package com.company.approval.menu;

import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/MenuMapper.xml에 있다. */
@Mapper
public interface MenuMapper {

    /** 모든 화면에서 읽으므로, 코드에서 없앤 메뉴 이름이 남아 있어도 오류가 나지 않게 글자로 읽는다. */
    Set<String> findHidden();

    void hide(@Param("item") MenuItem item);

    void show(@Param("item") MenuItem item);
}
