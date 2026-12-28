package com.company.approval.user;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/UserMapper.xml에 있다. */
@Mapper
public interface UserMapper {

    int countUsers();

    User findByLoginId(@Param("loginId") String loginId);

    User findById(@Param("id") Long id);

    List<User> findAll(@Param("year") int year);

    List<String> findRoles(@Param("userId") Long userId);

    void insertUser(User user);

    void updateUser(User user);

    void updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash,
                        @Param("mustChange") boolean mustChange);

    void insertRole(@Param("userId") Long userId, @Param("role") String role);

    void deleteRoles(@Param("userId") Long userId);

    void saveGrantedDays(@Param("userId") Long userId, @Param("year") int year,
                         @Param("days") BigDecimal days);
}
